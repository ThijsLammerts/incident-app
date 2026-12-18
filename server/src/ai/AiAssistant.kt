package incident.server.ai

import incident.shared.incidents.Category
import incident.shared.incidents.IncidentStatistics
import incident.shared.incidents.Priority
import incident.shared.incidents.Status
import kotlinx.datetime.LocalDateTime

/**
 * What the server asks an LLM. The production implementation is [ClaudeAiAssistant]; tests use
 * [FakeAiAssistant] so they never call the Claude API.
 */
interface AiAssistant {
    /**
     * Picks the [candidates] that probably describe the same problem as [incident], most similar
     * first, each with a short [SimilarityMatch.reason] written in [language].
     */
    suspend fun findSimilar(
        incident: IncidentForAi,
        candidates: List<IncidentForAi>,
        language: String
    ): List<SimilarityMatch>

    /** A short analysis of [statistics] for officials, written in [language]. */
    suspend fun analyseStatistics(statistics: IncidentStatistics, language: String): String

    /**
     * An analysis of the [incidents] themselves (descriptions, places, dates), for officials,
     * written in [language]. [totalIncidents] is the number of incidents on the server; it is
     * larger than `incidents.size` when only the most recent ones were sent.
     */
    suspend fun analyseIncidents(incidents: List<IncidentForAnalysis>, totalIncidents: Int, language: String): String
}

/**
 * One incident as it is sent for the incident analysis. Like [IncidentForAi]: no reporter (name,
 * e-mail, id) and no photos (only how many). The place is rounded to about 100 m, enough to see
 * hotspots without pointing at a single front door.
 */
data class IncidentForAnalysis(
    val id: Long,
    val category: Category,
    val priority: Priority,
    val status: Status,
    val description: String,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime,
    val completedAt: LocalDateTime?,
    val overdue: Boolean,
    val latitude: Double,
    val longitude: Double,
    val licensePlate: String?,
    val anonymous: Boolean,
    val photoCount: Int
)

/**
 * The part of an incident that is sent to the LLM. Deliberately no reporter (name, e-mail, id),
 * photos or exact coordinates: only the distance to the incident that is compared.
 */
data class IncidentForAi(
    val id: Long,
    val category: Category,
    val status: Status,
    val description: String,
    val createdAt: LocalDateTime,
    val distanceMeters: Int,
    val licensePlate: String?
)

data class SimilarityMatch(val id: Long, val reason: String)

/** The LLM cannot be used: no credentials configured, the API failed, or the request was declined. */
class AiUnavailableException(message: String, cause: Throwable? = null) : Exception(message, cause)
