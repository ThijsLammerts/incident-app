package incident.server.ai

import incident.server.incidents.Incident
import incident.server.incidents.IncidentService
import incident.server.incidents.toResponse
import incident.server.utils.currentInstant
import incident.server.utils.defaultTimeZone
import incident.server.utils.toDefaultLocalDateTime
import incident.shared.ai.SimilarIncidentResponse
import incident.shared.ai.SimilarIncidentsResponse
import incident.shared.ai.StatisticsAnalysisResponse
import incident.shared.incidents.IncidentStatistics
import kotlinx.datetime.toLocalDateTime
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Finds incidents that are about the same problem as a given incident.
 *
 * The server first selects candidates cheaply: other incidents within [maxDistanceMeters], or with
 * the same license plate, reported within [timeWindow] of the incident, the nearest
 * [maxCandidates]. Only when there are candidates is the [AiAssistant] asked which of them really
 * describe the same problem.
 *
 * The answer is kept per incident and language until the incident or one of its candidates
 * changes, so opening the same incident again costs no new request.
 */
class SimilarIncidentFinder(
    private val incidentService: IncidentService,
    private val ai: AiAssistant,
    private val maxDistanceMeters: Double = 1_000.0,
    private val timeWindow: Duration = 180.days,
    private val maxCandidates: Int = 25
) {
    private class CachedAnswer(val fingerprint: String, val response: SimilarIncidentsResponse)

    private val cache = ConcurrentHashMap<Pair<Long, String>, CachedAnswer>()

    /** Null when there is no incident with [incidentId]. Throws [AiUnavailableException]. */
    suspend fun find(incidentId: Long, language: String): SimilarIncidentsResponse? {
        val incident = incidentService.findById(incidentId) ?: return null

        val candidates = incidentService.findAll()
            .filter { it.id != incident.id }
            .filter { (it.createdAt - incident.createdAt).absoluteValue <= timeWindow }
            .map { it to distanceMeters(incident, it) }
            .filter { (other, distance) -> distance <= maxDistanceMeters || sameLicensePlate(incident, other) }
            .sortedBy { (_, distance) -> distance }
            .take(maxCandidates)
        if (candidates.isEmpty()) return SimilarIncidentsResponse(incidentId, emptyList())

        val fingerprint = buildString {
            append(incident.updatedAt)
            candidates.forEach { (other, _) -> append('|').append(other.id).append(':').append(other.updatedAt) }
        }
        val key = incidentId to language
        cache[key]?.takeIf { it.fingerprint == fingerprint }?.let { return it.response }

        val byId = candidates.associate { (other, distance) -> other.id to (other to distance) }
        val matches = ai.findSimilar(
            incident = incident.forAi(distanceMeters = 0.0),
            candidates = candidates.map { (other, distance) -> other.forAi(distance) },
            language = language
        )
        val response = SimilarIncidentsResponse(
            incidentId = incidentId,
            similar = matches.mapNotNull { match ->
                val (other, distance) = byId[match.id] ?: return@mapNotNull null
                SimilarIncidentResponse(
                    id = other.id,
                    category = other.category,
                    status = other.status,
                    description = other.description,
                    createdAt = other.createdAt.toDefaultLocalDateTime(),
                    distanceMeters = distance.roundToInt(),
                    reason = match.reason
                )
            }
        )
        cache[key] = CachedAnswer(fingerprint, response)
        return response
    }

    private fun sameLicensePlate(a: Incident, b: Incident): Boolean =
        a.licensePlate != null && a.licensePlate == b.licensePlate
}

/**
 * Lets the [AiAssistant] write an analysis of the current incident statistics. The figures are
 * computed with [IncidentStatistics], exactly like the app's statistics screen. As long as the
 * figures stay the same, the previous analysis is returned instead of a new request.
 */
class StatisticsAnalyst(
    private val incidentService: IncidentService,
    private val ai: AiAssistant,
    private val now: () -> Instant = ::currentInstant
) {
    private class CachedAnalysis(val statistics: IncidentStatistics, val response: StatisticsAnalysisResponse)

    private val cache = ConcurrentHashMap<String, CachedAnalysis>()

    /** Throws [AiUnavailableException]. */
    suspend fun analyse(language: String): StatisticsAnalysisResponse {
        val currentTime = now()
        val statistics = IncidentStatistics.from(
            incidentService.findAll().map { it.toResponse() },
            currentTime.toLocalDateTime(defaultTimeZone())
        )
        cache[language]?.takeIf { it.statistics == statistics }?.let { return it.response }

        val response = StatisticsAnalysisResponse(
            analysis = ai.analyseStatistics(statistics, language),
            generatedAt = currentTime.toDefaultLocalDateTime()
        )
        cache[language] = CachedAnalysis(statistics, response)
        return response
    }
}

/**
 * Lets the [AiAssistant] analyse the incidents themselves: not only the figures, but what the
 * reports are about, where they cluster and how they are handled. Every incident is sent, up to
 * the [maxIncidents] most recent ones (a guard for the size of one request). As long as nothing
 * changes, the previous analysis is returned instead of a new request.
 */
class IncidentAnalyst(
    private val incidentService: IncidentService,
    private val ai: AiAssistant,
    private val maxIncidents: Int = 5_000,
    private val now: () -> Instant = ::currentInstant
) {
    private class CachedAnalysis(val incidents: List<IncidentForAnalysis>, val response: StatisticsAnalysisResponse)

    private val cache = ConcurrentHashMap<String, CachedAnalysis>()

    /** Throws [AiUnavailableException]. */
    suspend fun analyse(language: String): StatisticsAnalysisResponse {
        val currentTime = now()
        val all = incidentService.findAll()
        val incidents = all
            .sortedByDescending { it.createdAt }
            .take(maxIncidents)
            .map { it.forAnalysis(currentTime) }
        cache[language]?.takeIf { it.incidents == incidents }?.let { return it.response }

        val response = StatisticsAnalysisResponse(
            analysis = ai.analyseIncidents(incidents, totalIncidents = all.size, language = language),
            generatedAt = currentTime.toDefaultLocalDateTime()
        )
        cache[language] = CachedAnalysis(incidents, response)
        return response
    }
}

private fun Incident.forAnalysis(now: Instant) = IncidentForAnalysis(
    id = id,
    category = category,
    priority = priority,
    status = status,
    description = description,
    createdAt = createdAt.toDefaultLocalDateTime(),
    updatedAt = updatedAt.toDefaultLocalDateTime(),
    completedAt = completedAt?.toDefaultLocalDateTime(),
    overdue = !isResolved && now >= dueAt,
    // 3 decimals: about 110 m north-south, 70 m east-west in the Netherlands
    latitude = kotlin.math.round(latitude * 1_000) / 1_000,
    longitude = kotlin.math.round(longitude * 1_000) / 1_000,
    licensePlate = licensePlate,
    anonymous = isAnonymous,
    photoCount = images.size
)

private fun Incident.forAi(distanceMeters: Double) = IncidentForAi(
    id = id,
    category = category,
    status = status,
    description = description,
    createdAt = createdAt.toDefaultLocalDateTime(),
    distanceMeters = distanceMeters.roundToInt(),
    licensePlate = licensePlate
)

// Great-circle distance (haversine) between two incidents, in meters
internal fun distanceMeters(a: Incident, b: Incident): Double {
    val earthRadius = 6_371_000.0
    val lat1 = Math.toRadians(a.latitude)
    val lat2 = Math.toRadians(b.latitude)
    val dLat = lat2 - lat1
    val dLon = Math.toRadians(b.longitude - a.longitude)
    val h = sin(dLat / 2) * sin(dLat / 2) + cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * earthRadius * asin(sqrt(h.coerceIn(0.0, 1.0)))
}
