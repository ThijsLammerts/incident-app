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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import incident.client.core.platform.LocationManager
import incident.client.core.platform.rememberPermissionLauncher
import incident.client.core.util.UiText
import incident.client.incidents.ui.IncidentDisplayHelper
import incident.client.incidents.ui.IncidentDisplayHelper.formatDateForDisplay
import incident.client.resources.*
import incident.shared.incidents.IncidentResponse
import incident.shared.incidents.Priority
import incident.shared.incidents.Status
import kotlin.math.max
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.catch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.jetbrains.compose.resources.stringResource
import org.maplibre.compose.camera.CameraAnimation
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.Feature.Companion.getStringProperty
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.Point
import org.maplibre.spatialk.geojson.Position

/** Android implementation of [IncidentMap]: MapLibre with GPS location (fused location provider). */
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
    val context = LocalContext.current

    var hasLocationPermission by remember { mutableStateOf(false) }
    var userLocation by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var selectedLocation by remember { mutableStateOf<Pair<Double, Double>?>(null) } // Keep this here

    val permissionLauncher = rememberPermissionLauncher { isGranted ->
        hasLocationPermission = isGranted
        onLocationPermissionHandled()

        if (!isGranted) {
            onLocationError(UiText.of(Res.string.error_location_permission_denied))
            // the request for the current location ends here
            onCurrentLocationUsed()
        }
    }

    // Initialize permission state
    LaunchedEffect(Unit) {
        hasLocationPermission = LocationManager.hasLocationPermission(context)
    }

    // Handle location permission request trigger
    LaunchedEffect(shouldRequestLocationPermission) {
        if (shouldRequestLocationPermission) {
            if (!hasLocationPermission) {
                permissionLauncher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
    }

    // Follow the user's location for the green "you are here" dot while the map is shown
    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            LocationManager.observeLocationUpdates(context)
                // e.g. location turned off: the dot is then simply not shown
                .catch { }
                .collect { location -> userLocation = location.latitude to location.longitude }
        }
    }

    var selectedIncident by remember { mutableStateOf<IncidentResponse?>(null) }

    // Incidents' source - recompute when incidents change
    val incidentsGeoJson = remember(
        incidents,
        incidents.map { it.id to it.latitude to it.longitude }
    ) {
        createIncidentsGeoJson(incidents).takeIf { it.features.isNotEmpty() }
            ?: FeatureCollection(features = listOf(
                Feature(
                    geometry = Point(Position(0.0, 0.0)),
                    properties = buildJsonObject { }
                )
            ))
    }

    val mapState = rememberMapState(
        baseStyle = BaseStyle.Uri("https://tiles.openfreemap.org/styles/liberty"),
        initialCameraPosition = calculateInitialCamera(incidents, userLocation).toCameraPosition()
    ) {
        val incidentsSource = rememberGeoJsonSource(
            GeoJsonData.Features(incidentsGeoJson)
        )

        // Selected location source
        val selectedLocationSource = selectedLocation?.let { location ->
            val feature = Feature(
                geometry = Point(Position(location.second, location.first)),
                properties = buildJsonObject {}
            )
            val featureCollection = FeatureCollection(features = listOf(feature))
            rememberGeoJsonSource(GeoJsonData.Features(featureCollection))
        }

        // User location source
        val userLocationSource = userLocation?.let { location ->
            val feature = Feature(
                geometry = Point(Position(location.second, location.first)),
                properties = buildJsonObject { put("type", "user-location") }
            )
            val featureCollection = FeatureCollection(features = listOf(feature))
            rememberGeoJsonSource(GeoJsonData.Features(featureCollection))
        }

        // Incidents layers
        CircleLayer(
            id = "incidents-outer",
            source = incidentsSource,
            radius = const(10.dp),
            color = const(Color.Red),
            onClick = { features ->
                val feature = features.firstOrNull()
                val idString = feature?.getStringProperty("id")
                val id = idString?.toLongOrNull()

                if (id != null) {
                    incidents.find { it.id == id }?.let { incident ->
                        selectedIncident = incident
                    }
                }
                ClickResult.Consume
            }
        )

        CircleLayer(
            id = "incidents-inner",
            source = incidentsSource,
            radius = const(4.dp),
            color = const(Color.White)
        )

        // Selected location layers
        selectedLocationSource?.let { source ->
            CircleLayer(
                id = "selected-location-outer",
                source = source,
                radius = const(12.dp),
                color = const(Color(0xFF2196F3))
            )
            CircleLayer(
                id = "selected-location-inner",
                source = source,
                radius = const(6.dp),
                color = const(Color.White)
            )
        }

        // User location layers
        userLocationSource?.let { source ->
            CircleLayer(
                id = "user-location-outer",
                source = source,
                radius = const(10.dp),
                color = const(Color(0xFF4CAF50)),
                onClick = { _ ->
                    userLocation?.let { location ->
                        if (isLocationSelectionEnabled) {
                            selectedLocation = location
                            onLocationSelected(location.first, location.second)
                        }
                    }
                    ClickResult.Consume
                }
            )
            CircleLayer(
                id = "user-location-inner",
                source = source,
                radius = const(4.dp),
                color = const(Color.White)
            )
        }
    }

    // Center the map when the incidents change and once when the user's location becomes known;
    // not on every location update, so the user can move the map around freely
    val hasUserLocation = userLocation != null
    LaunchedEffect(hasUserLocation, incidents) {
        val newCamera = calculateInitialCamera(incidents, userLocation).toCameraPosition()
        mapState.animateCamera(
            CameraUpdate(
                target = newCamera.target,
                zoom = newCamera.zoom,
                bearing = newCamera.bearing,
                tilt = newCamera.tilt
            ),
            CameraAnimation.Ease(duration = 0.5.seconds)
        )
    }

    // "Use current location": ask for a fresh fix (once the permission is granted, if it was asked for)
    LaunchedEffect(shouldUseCurrentLocation, hasLocationPermission) {
        if (shouldUseCurrentLocation && hasLocationPermission) {
            LocationManager.getCurrentLocation(context)
                .onSuccess { (lat, long) ->
                    userLocation = lat to long
                    selectedLocation = lat to long
                    onLocationSelected(lat, long)
                    mapState.animateCamera(
                        CameraUpdate(target = Position(latitude = lat, longitude = long), zoom = 15.0),
                        CameraAnimation.Ease(duration = 0.8.seconds)
                    )
                }
                .onFailure { onLocationError(UiText.of(Res.string.error_location_unavailable)) }
            onCurrentLocationUsed()
        }
    }

    val mapInteractions = remember(isLocationSelectionEnabled) {
        MapInteractions {
            callbacks {
                click {
                    onUnhandled { clickEvent ->
                        val position = clickEvent.position
                        if (position != null && isLocationSelectionEnabled) {
                            selectedLocation = position.latitude to position.longitude
                            onLocationSelected(position.latitude, position.longitude)
                            ClickResult.Consume
                        } else {
                            selectedIncident = null
                            ClickResult.Pass
                        }
                    }
                }
            }
        }
    }

    Box(modifier = modifier) {
        if (hasLocationPermission) {
            MaplibreMap(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                when {
                                    event.changes.any { it.pressed } -> onMapTouch(true)
                                    event.changes.all { !it.pressed } -> onMapTouch(false)
                                }
                            }
                        }
                    },
                state = mapState,
                interactions = mapInteractions
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(Res.string.location_permission_is_required_to_show_the_map),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                Button(
                    onClick = {
                        permissionLauncher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION)
                    },
                    modifier = Modifier.height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0D47A1)
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp
                    )
                ) {
                    Text(
                        text = stringResource(Res.string.grant_permission),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }
        }

        selectedIncident?.let { incident ->
            IncidentInfoCard(
                incident = incident,
                allowDetailNavigation = allowDetailNavigation,
                onClose = {
                    selectedIncident = null
                },
                onNavigateToDetails = {
                    onIncidentClick(incident)
                    selectedIncident = null
                }
            )
        }
    }
}


/** Converts the platform-neutral [MapCamera] to MapLibre's camera position. */
private fun MapCamera.toCameraPosition() =
    CameraPosition(target = Position(latitude = latitude, longitude = longitude), zoom = zoom)

// ---------------------- UTILITY FUNCTIONS ----------------------

private fun createIncidentsGeoJson(incidents: List<IncidentResponse>): FeatureCollection<Point, JsonObject?> {
    val features = incidents.mapNotNull { incident ->
        try {
            Feature(
                geometry = Point(Position(incident.longitude, incident.latitude)),
                properties = buildJsonObject {
                    put("id", incident.id.toString())
                    put("category", incident.category.name)
                    put("priority", incident.priority.name)
                    put("status", incident.status.name)
                    put("dueAt", incident.dueAt.toString())
                },
                id = JsonPrimitive(incident.id.toString())
            )
        } catch (_: Exception) {
            null
        }
    }
    return FeatureCollection(features = features)
}

