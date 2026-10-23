package incident.server.incidents

import io.ktor.server.application.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/**
 * Periodically removes the license plates of incidents that were resolved longer than [retention]
 * ago, see [IncidentService.removeExpiredLicensePlates]. Runs at start-up and then every [interval],
 * until the application stops.
 */
fun Application.scheduleLicensePlateRemoval(
    incidentService: IncidentService,
    retention: Duration,
    interval: Duration = 1.hours
) {
    launch {
        while (isActive) {
            val removed = incidentService.removeExpiredLicensePlates(retention)
            if (removed > 0) {
                log.info("Removed the license plates of $removed incidents resolved more than $retention ago")
            }
            delay(interval)
        }
    }
}
