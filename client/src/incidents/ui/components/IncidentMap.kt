package incident.client.incidents.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import incident.client.core.designsystem.icons.CloseIcon
import incident.client.core.util.UiText
import incident.client.incidents.ui.IncidentDisplayHelper
import incident.client.incidents.ui.IncidentDisplayHelper.formatDateForDisplay
import incident.client.management.ui.PriorityChip
import incident.client.resources.*
import incident.shared.incidents.IncidentResponse
import incident.shared.incidents.Priority
import incident.shared.incidents.Status
import kotlin.math.max
import org.jetbrains.compose.resources.stringResource

/**
 * Map used both to show incidents and to pick a location. Android uses MapLibre with GPS;
 * desktop and web use a lightweight OpenStreetMap raster-tile map ([OsmTileMap]) without GPS.
 */
@Composable
expect fun IncidentMap(
    modifier: Modifier = Modifier,
    incidents: List<IncidentResponse>,
    isLocationSelectionEnabled: Boolean = false,
    allowDetailNavigation: Boolean = false,
    onIncidentClick: (IncidentResponse) -> Unit = {},
    onLocationSelected: (Double, Double) -> Unit = { _, _ -> },
    onMapTouch: (Boolean) -> Unit = {},
    shouldRequestLocationPermission: Boolean = false,
    shouldUseCurrentLocation: Boolean = false,
    onLocationPermissionHandled: () -> Unit = {},
    onCurrentLocationUsed: () -> Unit = {},
    onLocationError: (UiText) -> Unit = {}
)

// ---------------------- INCIDENT CARD & CHIP HELPERS ----------------------

@Composable
fun IncidentInfoCard(
    incident: IncidentResponse,
    allowDetailNavigation: Boolean,
    onClose: () -> Unit,
    onNavigateToDetails: () -> Unit = {}
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Card(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = IncidentDisplayHelper.formatCategoryText(incident.category),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusChip(status = incident.status)
                            PriorityChip(priority = incident.priority)
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = CloseIcon,
                            contentDescription = stringResource(Res.string.cd_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                incident.description.takeIf { it.isNotBlank() }?.let { description ->
                    Text(
                        text = description.take(120) + if (description.length > 120) "..." else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Due date",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatDateForDisplay(incident.dueAt),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (allowDetailNavigation) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(Res.string.go_to_details),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .align(Alignment.End)
                            .clickable { onNavigateToDetails() }
                    )
                }
            }
        }
    }
}

@Composable
fun StatusChip(status: Status) {
    val (backgroundColor, textColor) = when (status) {
        Status.REPORTED -> Color(0xFFE3F2FD) to Color(0xFF1976D2)
        Status.ASSIGNED -> Color(0xFFFFF3E0) to Color(0xFFF57C00)
        Status.RESOLVED -> Color(0xFFE8F5E9) to Color(0xFF388E3C)
    }

    Surface(shape = RoundedCornerShape(16.dp), color = backgroundColor) {
        Text(
            text = IncidentDisplayHelper.formatStatusText(status).uppercase(),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun PriorityChip(priority: Priority) {
    val (backgroundColor, textColor) = when (priority) {
        Priority.LOW -> Color(0xFFE8F5E9) to Color(0xFF388E3C)
        Priority.NORMAL -> Color(0xFFE3F2FD) to Color(0xFF1976D2)
        Priority.HIGH -> Color(0xFFFFF3E0) to Color(0xFFF57C00)
        Priority.CRITICAL -> Color(0xFFFFEBEE) to Color(0xFFC62828)
    }

    Surface(shape = RoundedCornerShape(16.dp), color = backgroundColor) {
        Text(
            text = IncidentDisplayHelper.formatPriorityText(priority).uppercase(),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}



// ---------------------- CAMERA HELPERS ----------------------

/** Platform-neutral camera position: centre and zoom level (0 = whole world, ~15 = street level). */
data class MapCamera(val latitude: Double, val longitude: Double, val zoom: Double)

internal fun calculateInitialCamera(
    incidents: List<IncidentResponse>,
    userLocation: Pair<Double, Double>?
): MapCamera {
    if (incidents.isEmpty()) {
        return if (userLocation != null) {
            MapCamera(latitude = userLocation.first, longitude = userLocation.second, zoom = 15.0)
        } else {
            MapCamera(latitude = 52.0, longitude = 5.0, zoom = 7.0)
        }
    }

    val latitudes = incidents.map { it.latitude }
    val longitudes = incidents.map { it.longitude }

    var minLat = latitudes.minOrNull() ?: 52.0
    var maxLat = latitudes.maxOrNull() ?: 52.0
    var minLon = longitudes.minOrNull() ?: 5.0
    var maxLon = longitudes.maxOrNull() ?: 5.0

    val latSpan = maxLat - minLat
    val lonSpan = maxLon - minLon
    val padding = 0.1

    minLat -= latSpan * padding
    maxLat += latSpan * padding
    minLon -= lonSpan * padding
    maxLon += lonSpan * padding

    val centerLat = (minLat + maxLat) / 2
    val centerLon = (minLon + maxLon) / 2

    val zoom = calculateZoomLevel(minLat, maxLat, minLon, maxLon)

    return MapCamera(latitude = centerLat, longitude = centerLon, zoom = zoom)
}

private fun calculateZoomLevel(minLat: Double, maxLat: Double, minLon: Double, maxLon: Double): Double {
    val latDiff = maxLat - minLat
    val lonDiff = maxLon - minLon
    val maxDiff = max(latDiff, lonDiff)

    return when {
        maxDiff > 180.0 -> 1.0
        maxDiff > 90.0 -> 2.0
        maxDiff > 45.0 -> 3.0
        maxDiff > 22.0 -> 4.0
        maxDiff > 11.0 -> 5.0
        maxDiff > 5.0 -> 6.0
        maxDiff > 2.5 -> 7.0
        maxDiff > 1.2 -> 8.0
        maxDiff > 0.6 -> 9.0
        maxDiff > 0.3 -> 10.0
        maxDiff > 0.15 -> 11.0
        maxDiff > 0.07 -> 12.0
        maxDiff > 0.035 -> 13.0
        maxDiff > 0.017 -> 14.0
        else -> 15.0
    }
}
