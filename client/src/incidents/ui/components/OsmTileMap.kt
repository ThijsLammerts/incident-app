package incident.client.incidents.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tan

/** A circle drawn on [OsmTileMap] at a geographic position. */
data class MapMarker(
    val latitude: Double,
    val longitude: Double,
    val color: Color,
    /** Radius of the coloured outer circle; a white dot of 40% of it is drawn on top. */
    val radiusDp: Float = 10f,
    /** Passed back to `onMarkerClick`; null markers are not clickable. */
    val key: Any? = null
)

private const val TILE_SIZE_DP = 256
private const val MIN_ZOOM = 2
private const val MAX_ZOOM = 19
private const val TILE_URL = "https://tile.openstreetmap.org/%z/%x/%y.png"

/**
 * Minimal "slippy map" that renders OpenStreetMap raster tiles with Coil, entirely in common Compose
 * code. Used on desktop and web, where MapLibre is not available.
 *
 * Interaction: drag to pan, mouse wheel / double tap / the +/- buttons to zoom, tap to select.
 * A tap on (or near) a clickable marker calls [onMarkerClick]; any other tap calls [onMapClick]
 * with the tapped latitude and longitude. Zoom levels are whole numbers.
 *
 * @param camera initial camera; a new instance (compared by identity of [cameraRequest]) moves the map.
 * @param cameraRequest change this value to move the map to [camera] again (e.g. after fitting incidents).
 * @param onTouch `true` while a pointer is pressed on the map, `false` when released.
 */
@Composable
fun OsmTileMap(
    camera: MapCamera,
    cameraRequest: Any?,
    markers: List<MapMarker>,
    onMarkerClick: (Any) -> Unit,
    onMapClick: (latitude: Double, longitude: Double) -> Unit,
    onTouch: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val tileSizePx = with(density) { TILE_SIZE_DP.dp.toPx() }

    // Camera state: integer zoom and the centre in "world pixels" at that zoom.
    var zoom by remember { mutableIntStateOf(camera.zoom.roundToInt().coerceIn(MIN_ZOOM, MAX_ZOOM)) }
    var centerX by remember { mutableDoubleStateOf(0.0) }
    var centerY by remember { mutableDoubleStateOf(0.0) }

    // (Re)apply the camera whenever a new request comes in.
    remember(cameraRequest) {
        zoom = camera.zoom.roundToInt().coerceIn(MIN_ZOOM, MAX_ZOOM)
        centerX = lonToWorldX(camera.longitude, zoom, tileSizePx)
        centerY = latToWorldY(camera.latitude, zoom, tileSizePx)
        cameraRequest
    }

    val currentMarkers by rememberUpdatedState(markers)
    val currentOnMarkerClick by rememberUpdatedState(onMarkerClick)
    val currentOnMapClick by rememberUpdatedState(onMapClick)
    val currentOnTouch by rememberUpdatedState(onTouch)

    BoxWithConstraints(modifier = modifier.background(Color(0xFFE5E3DF))) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()

        /** Zooms by [delta] levels keeping the world point under [focus] (screen px) in place. */
        fun zoomBy(delta: Int, focus: Offset = Offset(widthPx / 2, heightPx / 2)) {
            val newZoom = (zoom + delta).coerceIn(MIN_ZOOM, MAX_ZOOM)
            if (newZoom == zoom) return
            val scale = 2.0.pow(newZoom - zoom)
            val dx = focus.x - widthPx / 2.0
            val dy = focus.y - heightPx / 2.0
            centerX = (centerX + dx) * scale - dx
            centerY = (centerY + dy) * scale - dy
            zoom = newZoom
        }

        fun screenToWorld(point: Offset) =
            Offset((centerX - widthPx / 2 + point.x).toFloat(), (centerY - heightPx / 2 + point.y).toFloat())

        val left = centerX - widthPx / 2
        val top = centerY - heightPx / 2
        val tilesPerSide = 1 shl zoom

        // Tiles
        val firstTileX = floor(left / tileSizePx).toInt()
        val lastTileX = floor((left + widthPx) / tileSizePx).toInt()
        val firstTileY = floor(top / tileSizePx).toInt().coerceAtLeast(0)
        val lastTileY = floor((top + heightPx) / tileSizePx).toInt().coerceAtMost(tilesPerSide - 1)
        val tileSizeDp = TILE_SIZE_DP.dp
        for (tileY in firstTileY..lastTileY) {
            for (tileX in firstTileX..lastTileX) {
                val wrappedX = ((tileX % tilesPerSide) + tilesPerSide) % tilesPerSide
                val url = TILE_URL.replace("%z", zoom.toString())
                    .replace("%x", wrappedX.toString())
                    .replace("%y", tileY.toString())
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (tileX * tileSizePx - left).roundToInt(),
                                (tileY * tileSizePx - top).roundToInt()
                            )
                        }
                        .size(tileSizeDp)
                )
            }
        }

        // Markers
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (marker in markers) {
                val x = (lonToWorldX(marker.longitude, zoom, tileSizePx) - left).toFloat()
                val y = (latToWorldY(marker.latitude, zoom, tileSizePx) - top).toFloat()
                val radius = marker.radiusDp.dp.toPx()
                drawCircle(Color.White, radius = radius + 1.5.dp.toPx(), center = Offset(x, y))
                drawCircle(marker.color, radius = radius, center = Offset(x, y))
                drawCircle(Color.White, radius = radius * 0.4f, center = Offset(x, y))
            }
        }

        // Gestures: observe presses (for onTouch), pan, tap/double-tap and mouse-wheel zoom.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            when {
                                event.type == PointerEventType.Scroll -> {
                                    val scrollY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                    if (scrollY != 0f) {
                                        zoomBy(if (scrollY < 0) 1 else -1, event.changes.first().position)
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                                event.changes.any { it.pressed } -> currentOnTouch(true)
                                event.changes.all { !it.pressed } -> currentOnTouch(false)
                            }
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        centerX -= dragAmount.x
                        centerY -= dragAmount.y
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { zoomBy(1, it) },
                        onTap = { tap ->
                            val hitRadius = 16.dp.toPx()
                            val hit = currentMarkers
                                .filter { it.key != null }
                                .map { marker ->
                                    val x = lonToWorldX(marker.longitude, zoom, tileSizePx) - (centerX - widthPx / 2)
                                    val y = latToWorldY(marker.latitude, zoom, tileSizePx) - (centerY - heightPx / 2)
                                    marker to sqrt((x - tap.x).pow(2) + (y - tap.y).pow(2))
                                }
                                .filter { (_, distance) -> distance <= hitRadius }
                                .minByOrNull { (_, distance) -> distance }
                                ?.first
                            if (hit != null) {
                                currentOnMarkerClick(hit.key!!)
                            } else {
                                val world = screenToWorld(tap)
                                currentOnMapClick(
                                    worldYToLat(world.y.toDouble(), zoom, tileSizePx),
                                    worldXToLon(world.x.toDouble(), zoom, tileSizePx)
                                )
                            }
                        }
                    )
                }
        )

        // Zoom buttons
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White.copy(alpha = 0.95f),
            shadowElevation = 2.dp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
        ) {
            Column {
                TextButton(onClick = { zoomBy(1) }, modifier = Modifier.size(40.dp)) {
                    Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
                }
                TextButton(onClick = { zoomBy(-1) }, modifier = Modifier.size(40.dp)) {
                    Text("−", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
                }
            }
        }

        // Required attribution of the OpenStreetMap tile usage policy.
        Text(
            text = "© OpenStreetMap contributors",
            fontSize = 10.sp,
            color = Color.DarkGray,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .background(Color.White.copy(alpha = 0.75f))
                .padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}

// Web Mercator projection between WGS84 coordinates and world pixels at an integer zoom level.

private fun worldSize(zoom: Int, tileSizePx: Float) = tileSizePx.toDouble() * (1 shl zoom)

private fun lonToWorldX(lon: Double, zoom: Int, tileSizePx: Float) =
    (lon + 180.0) / 360.0 * worldSize(zoom, tileSizePx)

private fun latToWorldY(lat: Double, zoom: Int, tileSizePx: Float): Double {
    val clamped = lat.coerceIn(-85.05112878, 85.05112878)
    val rad = clamped * PI / 180.0
    return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * worldSize(zoom, tileSizePx)
}

private fun worldXToLon(x: Double, zoom: Int, tileSizePx: Float) =
    x / worldSize(zoom, tileSizePx) * 360.0 - 180.0

private fun worldYToLat(y: Double, zoom: Int, tileSizePx: Float): Double {
    val n = PI - 2.0 * PI * y / worldSize(zoom, tileSizePx)
    return 180.0 / PI * atan(0.5 * (exp(n) - exp(-n)))
}

