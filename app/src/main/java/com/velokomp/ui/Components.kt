package com.velokomp.ui

import android.graphics.Color as AColor
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.velokomp.data.TrackPoint
import kotlinx.coroutines.delay
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline
import kotlin.math.cos
import kotlin.math.max

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = LocalVelo.current
    Box(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(c.card)
            .padding(16.dp),
    ) { content() }
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = LocalVelo.current.muted, fontSize = 13.sp)
}

@Composable
fun MonoNumber(text: String, size: TextUnit, color: Color = LocalVelo.current.text, modifier: Modifier = Modifier) {
    Text(
        text, modifier = modifier, color = color, fontSize = size,
        fontWeight = FontWeight.Bold, maxLines = 1, letterSpacing = (-0.5).sp,
        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
    )
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, size: TextUnit = 26.sp) {
    Column(modifier) {
        Label(label)
        MonoNumber(value, size)
    }
}

/** A big pill button, sized for a gloved finger on a moving bike. */
@Composable
fun BigButton(
    text: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    height: Dp = 72.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .height(height)
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .pointerInput(onClick) { detectTapGestures(onTap = { onClick() }) },
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

/** Needs a 1.2 s press so a bump in the road cannot stop the ride. */
@Composable
fun HoldButton(
    text: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    height: Dp = 72.dp,
    onDone: () -> Unit,
) {
    var pressing by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(if (pressing) 1f else 0f, label = "hold",
        animationSpec = androidx.compose.animation.core.tween(if (pressing) 1200 else 150))
    LaunchedEffect(pressing) {
        if (pressing) {
            delay(1200)
            if (pressing) { pressing = false; onDone() }
        }
    }
    Box(
        modifier
            .height(height)
            .clip(RoundedCornerShape(24.dp))
            .background(bg.copy(alpha = 0.35f))
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    pressing = true
                    tryAwaitRelease()
                    pressing = false
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(progress)
                .background(bg),
        )
        Text(text, color = fg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

/** Lightweight route sketch without map tiles, used live during the ride. */
@Composable
fun RouteSketch(points: List<TrackPoint>, modifier: Modifier = Modifier) {
    val c = LocalVelo.current
    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        val k = cos(Math.toRadians(points.first().lat))
        val xs = points.map { it.lon * k }
        val ys = points.map { it.lat }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val span = max(max(maxX - minX, maxY - minY), 1e-6)
        val pad = 16f
        val scale = (minOf(size.width, size.height) - pad * 2) / span
        val offX = (size.width - ((maxX - minX) * scale).toFloat()) / 2
        val offY = (size.height - ((maxY - minY) * scale).toFloat()) / 2
        fun pt(i: Int) = Offset(
            (offX + (xs[i] - minX) * scale).toFloat(),
            (offY + (maxY - ys[i]) * scale).toFloat(),
        )
        val path = Path().apply {
            val p0 = pt(0); moveTo(p0.x, p0.y)
            for (i in 1 until points.size) { val p = pt(i); lineTo(p.x, p.y) }
        }
        drawPath(path, c.accent, style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(c.text, 10f, pt(points.size - 1))
    }
}

/** OpenStreetMap with the ride drawn on top. */
@Composable
fun RouteMap(points: List<TrackPoint>, modifier: Modifier = Modifier) {
    val c = LocalVelo.current
    AndroidView(
        modifier = modifier.clip(RoundedCornerShape(22.dp)),
        factory = { ctx ->
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
                if (c.dark) {
                    overlayManager.tilesOverlay.setColorFilter(org.osmdroid.views.overlay.TilesOverlay.INVERT_COLORS)
                }
                val geo = points.map { GeoPoint(it.lat, it.lon) }
                if (geo.size >= 2) {
                    val line = Polyline(this).apply {
                        setPoints(geo)
                        outlinePaint.color = c.accent.argb()
                        outlinePaint.strokeWidth = 12f
                        outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
                    }
                    overlays.add(line)
                    post {
                        val bb = BoundingBox.fromGeoPoints(geo)
                        zoomToBoundingBox(bb.increaseByScale(1.3f), false)
                    }
                } else if (geo.size == 1) {
                    controller.setZoom(16.0); controller.setCenter(geo[0])
                } else {
                    controller.setZoom(12.0); controller.setCenter(GeoPoint(10.946, 108.287)) // Mui Ne
                }
                overlays.add(org.osmdroid.views.overlay.CopyrightOverlay(ctx))
                setBackgroundColor(AColor.TRANSPARENT)
            }
        },
        onRelease = { it.onDetach() },
    )
}

/** Dot that marks where the rider is now. */
private class RiderDot(private val fill: Int, private val ring: Int) : org.osmdroid.views.overlay.Overlay() {
    var at: GeoPoint? = null
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val pt = android.graphics.Point()
    override fun draw(canvas: android.graphics.Canvas, map: MapView, shadow: Boolean) {
        val g = at ?: return
        if (shadow) return
        map.projection.toPixels(g, pt)
        val d = map.context.resources.displayMetrics.density
        paint.color = ring; canvas.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 11 * d, paint)
        paint.color = fill; canvas.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 7 * d, paint)
    }
}

/**
 * Live map for the ride screen: OSM tiles, the track so far, and the map follows the rider.
 * Tiles seen once stay in the on-device cache, so the usual road works without internet.
 */
@Composable
fun LiveMap(points: List<TrackPoint>, modifier: Modifier = Modifier) {
    val c = LocalVelo.current
    val track = remember { arrayOfNulls<Polyline>(1) }
    val dot = remember { RiderDot(c.accent.argb(), c.text.argb()) }
    val shown = remember { intArrayOf(-1) }
    AndroidView(
        modifier = modifier.clip(RoundedCornerShape(22.dp)),
        factory = { ctx ->
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                isTilesScaledToDpi = true
                zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
                if (c.dark) {
                    overlayManager.tilesOverlay.setColorFilter(org.osmdroid.views.overlay.TilesOverlay.INVERT_COLORS)
                }
                val line = Polyline(this).apply {
                    outlinePaint.color = c.accent.argb()
                    outlinePaint.strokeWidth = 14f
                    outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
                    outlinePaint.strokeJoin = android.graphics.Paint.Join.ROUND
                }
                track[0] = line
                overlays.add(line)
                overlays.add(dot)
                overlays.add(org.osmdroid.views.overlay.CopyrightOverlay(ctx))
                controller.setZoom(13.0)
                controller.setCenter(GeoPoint(10.946, 108.287)) // Mui Ne until the first fix
                setBackgroundColor(AColor.TRANSPARENT)
            }
        },
        update = { map ->
            if (points.size != shown[0]) {
                val first = shown[0] <= 0
                shown[0] = points.size
                track[0]?.setPoints(points.map { GeoPoint(it.lat, it.lon) })
                val last = points.lastOrNull()
                if (last != null) {
                    val g = GeoPoint(last.lat, last.lon)
                    dot.at = g
                    if (first) map.controller.setZoom(16.5)
                    map.controller.setCenter(g)
                }
                map.invalidate()
            }
        },
        onRelease = { it.onDetach() },
    )
}
