package incident.client.incidents.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import incident.client.core.util.UiText
import incident.client.resources.*
import incident.shared.incidents.IncidentResponse

/**
 * Desktop/web implementation of [IncidentMap] on top of [OsmTileMap]. There is no GPS here, so the
 * "use current location" trigger reports [Res.string.error_location_unavailable] and the user picks
 * the location by clicking the map.
 */
@Composable
actual fun IncidentMap(
    modifier: Modifier,
    incidents: List<IncidentResponse>,
    isLocationSelectionEnabled: Boolean,
    allowDetailNavigation: Boolean,
    onIncidentClick: (IncidentResponse) -> Unit,
    onLocationSelected: (Double, Double) -> Unit,
    onMapTouch: (Boolean) -> Unit,
    shouldRequestLocationPermission: Boolean,
    shouldUseCurrentLocation: Boolean,
    onLocationPermissionHandled: () -> Unit,
    onCurrentLocationUsed: () -> Unit,
    onLocationError: (UiText) -> Unit
) {
    var selectedLocation by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var selectedIncident by remember { mutableStateOf<IncidentResponse?>(null) }

    // Camera: centred once on the incidents (as soon as there are any), otherwise on the Netherlands.
    var camera by remember { mutableStateOf(calculateInitialCamera(incidents, null)) }
    var cameraRequest by remember { mutableStateOf(Any()) }
    var hasFittedIncidents by remember { mutableStateOf(incidents.isNotEmpty()) }
    LaunchedEffect(incidents.isNotEmpty()) {
        if (incidents.isNotEmpty() && !hasFittedIncidents) {
            hasFittedIncidents = true
            camera = calculateInitialCamera(incidents, null)
            cameraRequest = Any()
        }
    }

    // No location services: acknowledge the one-shot triggers and explain why nothing happens.
    LaunchedEffect(shouldRequestLocationPermission) {
        if (shouldRequestLocationPermission) onLocationPermissionHandled()
    }
    LaunchedEffect(shouldUseCurrentLocation) {
        if (shouldUseCurrentLocation) {
            onLocationError(UiText.of(Res.string.error_location_unavailable))
            onCurrentLocationUsed()
        }
    }

    val markers = remember(incidents, selectedLocation) {
        incidents.map { MapMarker(it.latitude, it.longitude, Color.Red, key = it.id) } +
                listOfNotNull(selectedLocation?.let { (lat, lon) ->
                    MapMarker(lat, lon, Color(0xFF2196F3), radiusDp = 12f)
                })
    }

    Box(modifier = modifier) {
        OsmTileMap(
            camera = camera,
            cameraRequest = cameraRequest,
            markers = markers,
            onMarkerClick = { key -> selectedIncident = incidents.find { it.id == key } },
            onMapClick = { lat, lon ->
                if (isLocationSelectionEnabled) {
                    selectedLocation = lat to lon
                    onLocationSelected(lat, lon)
                } else {
                    selectedIncident = null
                }
            },
            onTouch = onMapTouch,
            modifier = Modifier.fillMaxSize()
        )

        selectedIncident?.let { incident ->
            IncidentInfoCard(
                incident = incident,
                allowDetailNavigation = allowDetailNavigation,
                onClose = { selectedIncident = null },
                onNavigateToDetails = {
                    onIncidentClick(incident)
                    selectedIncident = null
                }
            )
        }
    }
}
