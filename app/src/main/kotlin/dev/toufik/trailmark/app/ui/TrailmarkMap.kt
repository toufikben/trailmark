package dev.toufik.trailmark.app.ui

import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.PointF
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Looper
import android.view.Gravity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import dev.toufik.trailmark.app.LocalLang
import dev.toufik.trailmark.app.LocalPremium
import dev.toufik.trailmark.app.LocalTexts
import dev.toufik.trailmark.app.Palette
import dev.toufik.trailmark.app.maps.GlyphStore
import dev.toufik.trailmark.app.maps.MAP_STYLE_DARK
import dev.toufik.trailmark.app.maps.MAP_STYLE_RICH
import dev.toufik.trailmark.app.maps.ONLINE_STYLE_URL
import dev.toufik.trailmark.app.maps.ONLINE_STYLE_URL_LIGHT
import dev.toufik.trailmark.app.maps.mapStyleDark
import dev.toufik.trailmark.app.maps.mapStyleOf
import dev.toufik.trailmark.app.maps.mapStyleRich
import dev.toufik.trailmark.core.geo.ElevPoint
import dev.toufik.trailmark.core.geo.RouteChunk
import dev.toufik.trailmark.core.geo.douglasPeucker
import dev.toufik.trailmark.core.geo.gradeChunks
import dev.toufik.trailmark.core.geo.splitRuns
import dev.toufik.trailmark.core.geo.haversineMeters
import dev.toufik.trailmark.core.model.StoredPoint
import dev.toufik.trailmark.core.model.WaypointType
import dev.toufik.trailmark.core.model.displayablePoints
import dev.toufik.trailmark.engine.Sport
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillExtrusionBase
import org.maplibre.android.style.layers.PropertyFactory.fillExtrusionColor
import org.maplibre.android.style.layers.PropertyFactory.fillExtrusionHeight
import org.maplibre.android.style.layers.PropertyFactory.fillExtrusionOpacity
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconOpacity
import org.maplibre.android.style.layers.PropertyFactory.iconRotate
import org.maplibre.android.style.layers.PropertyFactory.iconRotationAlignment
import org.maplibre.android.style.layers.PropertyFactory.iconSize
import org.maplibre.android.style.layers.PropertyFactory.lineBlur
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineGradient
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.layers.PropertyFactory.textIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.textMaxWidth
import org.maplibre.android.style.layers.PropertyFactory.textOffset
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.PropertyFactory.visibility
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private fun isOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val net = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(net) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/** Tracks the default network so the map can switch between online and offline styles live. */
@Composable
private fun rememberOnline(): Boolean {
    val context = LocalContext.current
    var online by remember { mutableStateOf(isOnline(context)) }
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                online = true
            }

            override fun onLost(network: Network) {
                online = isOnline(context)
            }
        }
        runCatching { cm?.registerDefaultNetworkCallback(cb) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(cb) } }
    }
    return online
}

/** `["coalesce",["get","name:xx"],["get","name"]]` — labels follow the app language. */
private fun nameField(lang: String): String =
    """["coalesce",["get","name:$lang"],["get","name"]]"""

/** One decimal place, locale-independent — MapLibre reads the dot as a decimal separator. */
private fun px(v: Double): String = "${(v * 10).roundToInt() / 10.0}"

/** Zoom-driven line width. `extra` widens the casing layer around its road. */
private fun roadWidth(base: Double, extra: Double = 0.0): String =
    "[\"interpolate\",[\"linear\"],[\"zoom\"]," +
        listOf(8 to 0.35, 10 to 0.7, 12 to 1.3, 14 to 2.4, 16 to 4.2, 18 to 7.5).joinToString(",") { (z, f) ->
            "$z,${px(base * f + extra)}"
        } + "]"

/** Road classes, drawn small to large so the important roads sit on top. */
private val ROAD_CLASSES: List<Pair<String, List<String>>> = listOf(
    "path" to listOf("path", "footway", "cycleway", "pedestrian", "steps"),
    "service" to listOf("service", "track"),
    "minor" to listOf("minor", "residential", "living_street"),
    "tertiary" to listOf("tertiary"),
    "secondary" to listOf("secondary"),
    "primary" to listOf("primary"),
    "trunk" to listOf("trunk"),
    "motorway" to listOf("motorway", "motorway_link", "trunk_link"),
)
private val ROAD_BASE = mapOf(
    "path" to 1.0, "service" to 1.3, "minor" to 2.1, "tertiary" to 2.7,
    "secondary" to 3.4, "primary" to 4.2, "trunk" to 4.8, "motorway" to 5.4,
)

/**
 * A detailed OpenMapTiles style with SDF labels localized to [lang]. Every road
 * class gets a darker casing underneath it — the same treatment hosted styles
 * use to make roads read as crisp, separated ribbon instead of flat lines.
 * [rich] brings street names in two zooms earlier and adds settlement labels.
 */
internal fun vectorStyle(
    packPath: String,
    glyphsBase: String,
    dark: Boolean,
    lang: String,
    rich: Boolean = false,
): String {
    val bg = if (dark) "#0E1113" else "#F5F6F4"
    val landcover = if (dark) "#141A16" else "#EDEFE9"
    val landuse = if (dark) "#161C17" else "#EEF0EA"
    val park = if (dark) "#16241A" else "#DCE7D6"
    val water = if (dark) "#12232E" else "#C8DCEC"
    val building = if (dark) "#1E2429" else "#E1E4E0"
    val casing = if (dark) "#090C0E" else "#E4E0D6"
    val roadMinor = if (dark) "#333E48" else "#FFFFFF"
    val roadMajor = if (dark) "#4A5560" else "#FFE2A0"
    val roadFast = if (dark) "#586572" else "#F5C86A"
    val rail = if (dark) "#2A3138" else "#D5D8D4"
    val boundary = if (dark) "#3A444E" else "#C6CAC5"
    val waterName = if (dark) "#8FA3B0" else "#5A7887"
    val label = if (dark) "#E8EEEA" else "#1F2429"
    val halo = if (dark) "#0E1113" else "#FFFFFF"

    val roads = buildString {
        ROAD_CLASSES.forEach { (id, classes) ->
            val base = ROAD_BASE.getValue(id)
            val filter = classes.joinToString(",") { "\"$it\"" }
            val match = "[\"match\",[\"get\",\"class\"],[$filter],true,false]"
            val fill = when (id) {
                "motorway", "trunk" -> roadFast
                "primary", "secondary" -> roadMajor
                else -> roadMinor
            }
            append("""{"id":"road-$id-casing","type":"line","source":"openmaptiles","source-layer":"transportation",""")
            append(""""filter":$match,"paint":{"line-color":"$casing","line-width":${roadWidth(base, 2.2)},"line-opacity":0.9}},""")
            append("""{"id":"road-$id","type":"line","source":"openmaptiles","source-layer":"transportation",""")
            append(""""filter":$match,"paint":{"line-color":"$fill","line-width":${roadWidth(base)},"line-cap":"round","line-join":"round"}},""")
        }
    }
    val placeClasses = if (rich) "\"city\",\"town\",\"village\",\"suburb\",\"neighbourhood\""
        else "\"city\",\"town\""
    return """
    {"version":8,"name":"trailmark-omt",
     "glyphs":"file://$glyphsBase/{fontstack}/{range}.pbf",
     "sources":{"openmaptiles":{"type":"vector","url":"pmtiles://file://$packPath"}},
     "layers":[
       {"id":"background","type":"background","paint":{"background-color":"${bg}"}},
       {"id":"landcover","type":"fill","source":"openmaptiles","source-layer":"landcover",
        "paint":{"fill-color":"${landcover}"}},
       {"id":"landuse","type":"fill","source":"openmaptiles","source-layer":"landuse",
        "paint":{"fill-color":"${landuse}"}},
       {"id":"park","type":"fill","source":"openmaptiles","source-layer":"park",
        "paint":{"fill-color":"${park}"}},
       {"id":"water","type":"fill","source":"openmaptiles","source-layer":"water",
        "paint":{"fill-color":"${water}"}},
       {"id":"waterway","type":"line","source":"openmaptiles","source-layer":"waterway",
        "paint":{"line-color":"${water}","line-width":1.0}},
       {"id":"building","type":"fill-extrusion","source":"openmaptiles","source-layer":"building","minzoom":14,
        "paint":{"fill-extrusion-color":"${building}",
         "fill-extrusion-height":["coalesce",["get","render_height"],8],
         "fill-extrusion-base":["coalesce",["get","render_min_height"],0],
         "fill-extrusion-opacity":0.85}},
       $roads
       {"id":"rail","type":"line","source":"openmaptiles","source-layer":"transportation",
        "filter":["==","class","rail"],
        "paint":{"line-color":"${rail}","line-width":1.0}},
       {"id":"boundary","type":"line","source":"openmaptiles","source-layer":"boundary",
        "paint":{"line-color":"${boundary}","line-width":1.0}},
       {"id":"water-name","type":"symbol","source":"openmaptiles","source-layer":"water_name",
        "layout":{"text-field":${nameField(lang)},
          "text-font":["TrailmarkSans"],"text-size":12,"text-max-width":8},
        "paint":{"text-color":"${waterName}","text-halo-color":"${halo}","text-halo-width":1.0}},
       {"id":"place-name","type":"symbol","source":"openmaptiles","source-layer":"place",
        "filter":["match",["get","class"],[$placeClasses],true,false],
        "layout":{"text-field":${nameField(lang)},
          "text-font":["TrailmarkSans"],
          "text-size":["interpolate",["linear"],["zoom"],6,11,12,15],"text-max-width":8},
        "paint":{"text-color":"${label}","text-halo-color":"${halo}","text-halo-width":1.4}},
       {"id":"road-name","type":"symbol","source":"openmaptiles","source-layer":"transportation_name",
        "minzoom":${if (rich) 11 else 12},
        "layout":{"text-field":${nameField(lang)},
         "text-font":["TrailmarkSans"],"text-size":${if (rich) 11 else 10},
         "symbol-placement":"line","text-rotation-alignment":"map","text-max-width":9,
         "symbol-sort-key":["coalesce",["to-number",["get","scalerank"]],0]},
        "paint":{"text-color":"${label}","text-halo-color":"${halo}","text-halo-width":1.2}}
     ]}
    """.trimIndent()
}

private val EMPTY: FeatureCollection = FeatureCollection.fromFeatures(emptyArray())

private fun Location.toStoredPoint(): StoredPoint = StoredPoint(
    lat = latitude,
    lon = longitude,
    timeNanos = elapsedRealtimeNanos,
    accuracyM = if (hasAccuracy()) accuracy.toDouble() else 5.0,
    type = WaypointType.NORMAL,
    bearingDeg = if (hasBearing()) bearing.toDouble() else null,
)

private fun accuracyPolygon(lat: Double, lon: Double, meters: Double): Feature {
    val pts = (0 until 32).map { i ->
        val a = Math.toRadians(i * 360.0 / 32.0)
        val dLat = meters * cos(a) / 111320.0
        val dLon = meters * sin(a) / (111320.0 * maxOf(0.2, cos(Math.toRadians(lat))))
        Point.fromLngLat(lon + dLon, lat + dLat)
    }
    return Feature.fromGeometry(Polygon.fromLngLats(listOf(pts + pts.first())))
}

/** `["step",["get","frame"],"me-RUN-0",1,"me-RUN-1",…]` — picks the cycle frame image. */
private fun frameIconExpr(sport: Sport, style: PuckStyle): Expression {
    val sb = StringBuilder()
    sb.append("""["step",["get","frame"],"${spriteImageId(sport, 0, style)}"""")
    for (f in 1 until SPRITE_FRAMES) sb.append(""",$f,"${spriteImageId(sport, f, style)}"""")
    sb.append("]")
    return Expression.raw(sb.toString())
}

/** Metres of route that become the comet's tail behind the live marker. */
private const val COMET_TAIL_M = 260.0

/**
 * How far each tailed shape walks its ribbon on the live map. The comet is the
 * reference; the phoenix sits at three quarters of it and the three streaks run
 * longer, matching what the exporter already does so the two views agree.
 */
private fun mapTailMeters(style: PuckStyle): Double = when (style) {
    PuckStyle.PHOENIX -> COMET_TAIL_M * 0.85
    PuckStyle.SHOOTING_STAR, PuckStyle.SPARK, PuckStyle.INK -> COMET_TAIL_M * 1.75
    else -> COMET_TAIL_M
}

/**
 * One ribbon band: colour at the head, peak width in px, and the blur that
 * turns the flat stroke into a glow. Five bands stacked read as one tail.
 */
private data class TailBand(val head: Int, val width: Float, val blur: Float)

/**
 * The ribbon colours per shape. The comet's five bands are frozen; each other
 * shape gets a palette taken from its own sprite, so a gold bird does not drag
 * a blue ribbon behind it.
 */
private fun tailBands(style: PuckStyle): List<TailBand> = when (style) {
    PuckStyle.PHOENIX -> listOf(
        TailBand(0x2EEFDFA8.toInt(), 26f, 10f),
        TailBand(0x1FB3120A.toInt(), 64f, 11f),
        TailBand(0x3DCE3412.toInt(), 44f, 8f),
        TailBand(0x7AFFC93C.toInt(), 22f, 4f),
        TailBand(0xD9FFF6CC.toInt(), 8f, 1.5f),
    )
    PuckStyle.SHOOTING_STAR -> listOf(
        TailBand(0x2EBFE6FF.toInt(), 26f, 10f),
        TailBand(0x1F2340C8.toInt(), 64f, 11f),
        TailBand(0x3D4F8CFF.toInt(), 44f, 8f),
        TailBand(0x7A9FC4FF.toInt(), 22f, 4f),
        TailBand(0xD9F2FAFF.toInt(), 8f, 1.5f),
    )
    PuckStyle.SPARK -> listOf(
        TailBand(0x2EFFF0B0.toInt(), 26f, 10f),
        TailBand(0x1F8A5A00.toInt(), 64f, 11f),
        TailBand(0x3DFFC12A.toInt(), 44f, 8f),
        TailBand(0x7AFFE04A.toInt(), 22f, 4f),
        TailBand(0xD9FFFDF0.toInt(), 8f, 1.5f),
    )
    PuckStyle.INK -> listOf(
        TailBand(0x2ED6C6FF.toInt(), 26f, 10f),
        TailBand(0x1F2A1B6B.toInt(), 64f, 11f),
        TailBand(0x3D8068E0.toInt(), 44f, 8f),
        TailBand(0x7AAC90FF.toInt(), 22f, 4f),
        TailBand(0xD9EDE6FF.toInt(), 8f, 1.5f),
    )
    else -> listOf(
        TailBand(0x2E7FE9FF, 26f, 10f),
        TailBand(0x1FFF6A28, 64f, 11f),
        TailBand(0x3DFF8A3C, 44f, 8f),
        TailBand(0x7AFFC93C, 22f, 4f),
        TailBand(0xD9FFF0C8.toInt(), 8f, 1.5f),
    )
}

/**
 * How much wider than the comet each ribbon is drawn. Taken from the widths the
 * exporter uses, so a streaking shape does not look stubbed next to the comet.
 */
private fun tailWidthScale(style: PuckStyle): Float = when (style) {
    PuckStyle.PHOENIX -> 0.72f
    PuckStyle.SHOOTING_STAR -> 1.04f
    PuckStyle.SPARK -> 0.88f
    PuckStyle.INK -> 1.00f
    else -> 1f
}

private val TAIL_LAYER_IDS = listOf(
    "-ion", "-dust", "-warm", "-gold", "-core",
)

/** The comet sprite is rendered larger so its glow is not clipped; scale it back. */
private val cometIconScale = 1f / COMET_SPRITE_SCALE

/**
 * A line gradient that is invisible at the tail tip and reaches [head] at the
 * puck, so the ribbon grows out of the route instead of starting as a stroke.
 */
private fun cometGradient(head: Int): Expression = Expression.interpolate(
    Expression.linear(),
    Expression.lineProgress(),
    Expression.stop(0f, Expression.color(head and 0x00FFFFFF)),
    Expression.stop(0.45f, Expression.color(withAlpha(head, 0.40f))),
    Expression.stop(1f, Expression.color(head)),
)

private fun withAlpha(color: Int, fraction: Float): Int {
    val a = ((color ushr 24) * fraction).roundToInt().coerceIn(0, 255)
    return (a shl 24) or (color and 0x00FFFFFF)
}

/** A width that stays a similar number of metres as the camera zooms. */
private fun cometWidth(base: Float): Expression = Expression.interpolate(
    Expression.exponential(2f),
    Expression.zoom(),
    Expression.stop(12f, base / 16f),
    Expression.stop(14f, base / 4f),
    Expression.stop(16f, base),
    Expression.stop(18f, base * 4f),
)

private fun addCometLayer(s: Style, id: String, band: TailBand) {
    s.addLayer(
        LineLayer(id, "comet-tail-source").withProperties(
            lineGradient(cometGradient(band.head)),
            lineWidth(cometWidth(band.width)),
            lineBlur(band.blur),
            lineCap(Property.LINE_CAP_ROUND),
            lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
}

/** The ribbon and the shortened route, split around the live marker. */
private data class CometSplit(val tail: List<StoredPoint>, val runs: List<List<StoredPoint>>)

/**
 * Walks back from the point nearest [focus] for [meters] and hands that stretch
 * to the comet. The flat route is cut there, so the athlete does not drag a
 * green thread inside the glow; the part of the route ahead of a scrubbed
 * cursor stays visible.
 *
 * The walk never crosses a pause: a car trip between two running legs is not
 * the comet's tail.
 */
private fun cometSplit(
    runs: List<List<StoredPoint>>,
    focus: StoredPoint,
    meters: Double,
    attachFocus: Boolean = true,
): CometSplit {
    if (runs.isEmpty()) return CometSplit(emptyList(), runs)

    var bestRun = -1
    var bestIdx = -1
    var bestDist = Double.MAX_VALUE
    runs.forEachIndexed { ri, run ->
        run.forEachIndexed { pi, p ->
            val d = haversineMeters(p.lat, p.lon, focus.lat, focus.lon)
            if (d < bestDist) {
                bestDist = d
                bestRun = ri
                bestIdx = pi
            }
        }
    }
    if (bestRun < 0) return CometSplit(emptyList(), runs)

    val run = runs[bestRun]
    val tail = ArrayList<StoredPoint>()
    var acc = 0.0
    var lat = run[bestIdx].lat
    var lon = run[bestIdx].lon
    var i = bestIdx
    // The comet keeps its live fix as the first point. The newer tails only take
    // it when the fix still sits on the route: an off-route fix (a GPS wobble, or
    // the marker already past the last stored point) used to be appended as the
    // head of the tail, which drew a fork that ran ahead of the puck or off to
    // one side for a moment.
    if (attachFocus || bestDist <= 30.0) {
        tail.add(focus)
        lat = focus.lat
        lon = focus.lon
    }
    while (i >= 0) {
        val p = run[i]
        acc += haversineMeters(lat, lon, p.lat, p.lon)
        tail.add(p)
        lat = p.lat
        lon = p.lon
        i--
        if (acc >= meters) break
    }
    if (tail.size < 2) return CometSplit(emptyList(), runs)
    tail.reverse()

    val kept = ArrayList<List<StoredPoint>>(runs.size + 1)
    kept.addAll(runs.subList(0, bestRun))
    // i is the last point before the cut; anything shorter than a line is dropped.
    val front = run.subList(0, i + 1)
    if (front.size >= 2) kept.add(front)
    val back = run.subList(bestIdx, run.size)
    if (back.size >= 2) kept.add(back)
    kept.addAll(runs.subList(bestRun + 1, runs.size))

    return CometSplit(tail, kept)
}

/** A media capture pinned to the map; idx points back into the caller's media list. */
data class MediaMark(val idx: Int, val lat: Double?, val lon: Double?, val kind: String)

/**
 * The recorded route tinted by steepness, chunk by chunk, using the same
 * palette the planner paints its own route with. Returns the plain coordinate
 * runs when the track carries no usable elevation, so a flat indoor run and a
 * track recorded without a barometer still draw exactly as before.
 */
private fun gradeRuns(
    runs: List<List<StoredPoint>>,
    maxChunkM: Double = 120.0,
): List<Pair<List<StoredPoint>, String>> {
    val out = ArrayList<Pair<List<StoredPoint>, String>>()
    for (run in runs) {
        if (run.size < 2) continue
        val withEle = run.count { it.altitudeM != null }
        if (withEle * 2 < run.size) {
            // Less than half the track has an altitude: colouring it would paint
            // long flat grey stretches that say nothing about the ground.
            out.add(run to ROUTE_PLAIN_COLOR)
            continue
        }
        // A fix without an altitude is not at sea level. Carrying the last known
        // one forward keeps a gap flat instead of inventing a cliff down to zero
        // and colouring the repair red.
        var last = run.firstNotNullOfOrNull { it.altitudeM } ?: 0.0
        val elev = run.map {
            val h = it.altitudeM ?: last
            last = h
            ElevPoint(it.lat, it.lon, h)
        }
        val chunks = gradeChunks(elev, maxChunkM)
        if (chunks.isEmpty()) {
            out.add(run to ROUTE_PLAIN_COLOR)
            continue
        }
        for (c in chunks) {
            val pts = c.points.map { StoredPoint(it.lat, it.lon, 0L, 0.0, WaypointType.NORMAL) }
            out.add(pts to gradeColorHex(c.gradePercent))
        }
    }
    return out
}

private const val ROUTE_PLAIN_COLOR = "#C6FF3D"

@Composable
fun TrailmarkMap(
    points: List<StoredPoint>,
    modifier: Modifier = Modifier,
    packPath: String? = null,
    current: StoredPoint? = null,
    attributionBottom: Int = 0,
    controlsBottomInset: Dp = 0.dp,
    sport: Sport = Sport.RUN,
    ghostRoute: List<StoredPoint> = emptyList(),
    ghostCurrent: StoredPoint? = null,
    speedMps: Double? = null,
    planChunks: List<RouteChunk> = emptyList(),
    fitPlan: Boolean = false,
    planDest: Pair<Double, Double>? = null,
    planStops: List<Pair<Double, Double>> = emptyList(),
    mediaMarks: List<MediaMark> = emptyList(),
    onMediaTap: ((Int) -> Unit)? = null,
    onMapClick: ((Double, Double) -> Unit)? = null,
    onUserFix: ((StoredPoint) -> Unit)? = null,
    onNeedPermission: () -> Unit = {},
    dark: Boolean = true,
    flyover: Boolean = false,
) {
    val context = LocalContext.current
    val t = LocalTexts.current
    val lang = LocalLang.current
    val prefs = remember { context.getSharedPreferences("trailmark", Context.MODE_PRIVATE) }
    val mapStyle = remember(prefs) { mapStyleOf(prefs) }
    val richMap = mapStyleRich(mapStyle)
    var pois by remember { mutableStateOf(prefs.getBoolean("map_pois", false)) }
    var routeColor by remember { mutableStateOf(prefs.getBoolean("route_color", false)) }
    val route = remember(points) { points.filter { it.type != WaypointType.REJECTED } }
    val ghost = remember(ghostRoute) { ghostRoute.filter { it.type != WaypointType.REJECTED } }
    val glyphsBase = remember { GlyphStore.ensure(context).absolutePath }
    val online = rememberOnline()
    var style by remember { mutableStateOf<Style?>(null) }
    var fitted by remember { mutableStateOf(false) }
    var fitting by remember { mutableStateOf(false) }
    var worldShown by remember { mutableStateOf(false) }
    var fixCentered by remember { mutableStateOf(false) }
    var following by remember { mutableStateOf(true) }
    var lastBearing by remember { mutableStateOf(0f) }
    var smoothBearing by remember { mutableStateOf(0f) }
    var tiltDeg by remember { mutableStateOf(0.0) }
    var userFix by remember { mutableStateOf<StoredPoint?>(null) }
    var pendingLocate by remember { mutableStateOf(false) }
    var frameIndex by remember { mutableStateOf(0) }
    // Re-read when the entitlement changes: a paid shape held while the trial
    // lapses must fall back to the arrow without waiting for a recomposition,
    // and a purchase made in settings must take effect on the next visit.
    val premium = LocalPremium.current
    var puckStyle by remember { mutableStateOf(PuckStyle.current(context)) }
    LaunchedEffect(premium, premium?.purchasedProduct) {
        while (true) {
            val next = PuckStyle.current(context)
            if (next != puckStyle) puckStyle = next
            delay(15_000L)
        }
    }
    val onMapClickRef = rememberUpdatedState(onMapClick)
    val onUserFixRef = rememberUpdatedState(onUserFix)
    val onMediaTapRef = rememberUpdatedState(onMediaTap)
    val lm = remember { context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager }
    fun locationGranted(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
            onStart()
            onResume()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    val density = LocalDensity.current
    val controlStackHeight = 44.dp * 5 + 8.dp * 4
    LaunchedEffect(attributionBottom, controlsBottomInset) {
        mapView.getMapAsync { map ->
            val d = context.resources.displayMetrics.density
            val ui = map.uiSettings
            ui.setAttributionMargins(
                (92 * d).toInt(),
                (4 * d).toInt(),
                (92 * d).toInt(),
                attributionBottom + (8 * d).toInt(),
            )
            ui.isCompassEnabled = true
            ui.setCompassGravity(Gravity.BOTTOM or Gravity.END)
            ui.setCompassMargins(
                0,
                0,
                (12 * d).toInt(),
                attributionBottom + (20 * d).toInt() +
                    with(density) { controlsBottomInset.roundToPx() } +
                    with(density) { controlStackHeight.roundToPx() },
            )
        }
    }

    LaunchedEffect(Unit) {
        mapView.getMapAsync { map ->
            map.addOnCameraMoveStartedListener { reason ->
                if (reason == 1) {
                    following = false
                }
            }
            map.addOnMapClickListener { latLng ->
                val pt = map.projection.toScreenLocation(latLng)
                val cluster = map.queryRenderedFeatures(pt, "media-clusters").firstOrNull()
                if (cluster != null) {
                    // A cluster is not a photo: zoom to where it splits instead of
                    // opening whichever shot happened to be its representative.
                    val from = map.cameraPosition.zoom
                    map.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(
                            latLng,
                            (from + 2.0).coerceAtMost(18.0),
                        ),
                        260,
                    )
                    return@addOnMapClickListener true
                }
                val mk = onMediaTapRef.value
                if (mk != null) {
                    val hit = map.queryRenderedFeatures(pt, "media-dots").firstOrNull()
                    val idx = hit?.getNumberProperty("idx")?.toInt()
                    if (idx != null) {
                        mk(idx)
                        return@addOnMapClickListener true
                    }
                }
                val cb = onMapClickRef.value
                if (cb != null) {
                    cb(latLng.latitude, latLng.longitude)
                    true
                } else {
                    false
                }
            }
        }
    }

    LaunchedEffect(current != null, speedMps) {
        if (current == null) {
            frameIndex = 0
            return@LaunchedEffect
        }
        while (true) {
            val kmh = (speedMps ?: 0.0) * 3.6
            val ms = if (kmh < 1.0) 400L else (1100.0 / kmh).toLong().coerceIn(80L, 170L)
            delay(ms)
            if (kmh >= 1.0) frameIndex = (frameIndex + 1) % SPRITE_FRAMES
            val size = 0.96f + (kmh.coerceIn(0.0, 30.0) / 30.0 * 0.10).toFloat()
            val iconScale = if (puckStyle.wideArt) cometIconScale else 1f
            style.live()?.getLayerAs<SymbolLayer>("current-layer")
                ?.setProperties(iconSize(size * iconScale))
        }
    }

    DisposableEffect(Unit) {
        var listener: LocationListener? = null
        if (lm != null && locationGranted()) {
            val last = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
            ).mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
                .maxByOrNull { it.time }
            if (last != null) {
                val sp = last.toStoredPoint()
                userFix = sp
                onUserFixRef.value?.invoke(sp)
            }
            val l = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    val sp = location.toStoredPoint()
                    userFix = sp
                    onUserFixRef.value?.invoke(sp)
                }
            }
            listener = l
            runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 3000L, 5f, l) }
            runCatching { lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 3000L, 5f, l) }
        }
        onDispose {
            val l = listener
            if (l != null && lm != null) runCatching { lm.removeUpdates(l) }
        }
    }

    LaunchedEffect(userFix, pendingLocate) {
        val fix = userFix
        if (pendingLocate && fix != null) {
            pendingLocate = false
            mapView.getMapAsync { map ->
                smoothBearing = (fix.bearingDeg ?: 0.0).toFloat()
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(fix.lat, fix.lon))
                    .zoom(16.0)
                    .bearing(smoothBearing.toDouble())
                    .tilt(tiltDeg)
                    .build()
                fitted = true
            }
        }
    }

    // Rebuilt when the shape changes: the sprite images and the comet layers are
    // registered per style, so a shape that lapses mid-session must rebuild them
    // or the marker would reference an image that was never added.
    LaunchedEffect(packPath, dark, mapStyle, lang.code, online, puckStyle) {
        mapView.getMapAsync { map ->
            val darkMap = mapStyleDark(mapStyle)
            val builder = when {
                packPath != null && !online ->
                    Style.Builder().fromJson(
                        vectorStyle(packPath, glyphsBase, darkMap, lang.code, richMap),
                    )
                else -> Style.Builder().fromUri(
                    if (darkMap) ONLINE_STYLE_URL else ONLINE_STYLE_URL_LIGHT,
                )
            }
            // Effects must not touch the old style once a new one starts loading.
            style = null
            map.setStyle(builder) { s ->
                if (online && richMap && s.getLayer("trailmark-casing-minor") == null) {
                    // OpenFreeMap only casings motorways and major roads. Rich
                    // mode adds a darker edge under every class, sized from the
                    // hosted line widths so it stays visible at each zoom.
                    val casingColor = if (darkMap) "#080A0B" else "#C6C1B7"
                    val casingOpacity = if (darkMap) 0.9f else 0.8f
                    val anchor = s.layers.firstOrNull { it.id == "highway_path" }?.id
                        ?: s.layers.firstOrNull { it is LineLayer }?.id
                    fun casing(id: String, filter: String, width: String, minZoom: Float) {
                        val layer = LineLayer("trailmark-casing-$id", "openmaptiles")
                            .withProperties(
                                lineColor(casingColor),
                                lineWidth(Expression.raw(width)),
                                lineOpacity(casingOpacity),
                            )
                        layer.withSourceLayer("transportation")
                        layer.minZoom = minZoom
                        layer.setFilter(Expression.raw(filter))
                        if (anchor != null) s.addLayerBelow(layer, anchor) else s.addLayer(layer)
                    }
                    casing(
                        "path",
                        """["match",["get","class"],["path","footway","cycleway","pedestrian","steps"],true,false]""",
                        """["+",["interpolate",["exponential",1.2],["zoom"],13,1,20,10],1.2]""",
                        13f,
                    )
                    casing(
                        "minor",
                        """["match",["get","class"],["minor","service","track","residential","living_street"],true,false]""",
                        """["+",["interpolate",["exponential",1.55],["zoom"],13,1.8,20,20],2.0]""",
                        9f,
                    )
                    casing(
                        "major",
                        """["match",["get","class"],["primary","secondary","tertiary","trunk"],true,false]""",
                        """["+",["interpolate",["exponential",1.3],["zoom"],10,2,20,20],2.4]""",
                        10f,
                    )
                    casing(
                        "motorway",
                        """["match",["get","class"],["motorway"],true,false]""",
                        """["+",["interpolate",["exponential",1.4],["zoom"],6,1.3,20,30],3.0]""",
                        6f,
                    )
                    // The hosted minor roads are grey, barely darker than the
                    // basemap. A white fill over them turns the streets into the
                    // crisp ribbons the casing was drawn for.
                    val fill = LineLayer("trailmark-fill-minor", "openmaptiles")
                        .withProperties(
                            lineColor("#FFFFFF"),
                            lineWidth(
                                Expression.raw(
                                    """["interpolate",["exponential",1.55],["zoom"],13,1.8,20,20]""",
                                ),
                            ),
                            lineCap(Property.LINE_CAP_ROUND),
                            lineJoin(Property.LINE_JOIN_ROUND),
                        )
                    fill.withSourceLayer("transportation")
                    fill.minZoom = 9f
                    fill.setFilter(
                        Expression.raw(
                            """["match",["get","class"],["minor","service","track","residential","living_street"],true,false]""",
                        ),
                    )
                    val hostedMinor = s.layers.firstOrNull { it.id == "highway_minor" }?.id
                    if (hostedMinor != null) s.addLayerAbove(fill, hostedMinor) else s.addLayer(fill)
                }
                if (online && s.getLayer("3d-buildings") == null) {
                    val b3d = FillExtrusionLayer("3d-buildings", "openmaptiles")
                        .withProperties(
                            fillExtrusionColor(if (darkMap) "#1E2429" else "#D8DBD6"),
                            fillExtrusionHeight(
                                Expression.coalesce(Expression.get("render_height"), Expression.literal(8f)),
                            ),
                            fillExtrusionBase(
                                Expression.coalesce(Expression.get("render_min_height"), Expression.literal(0f)),
                            ),
                            fillExtrusionOpacity(0.85f),
                        )
                        .apply { minZoom = 14f }
                    b3d.withSourceLayer("building")
                    val below = s.layers.firstOrNull { it is SymbolLayer }?.id
                    if (below != null) s.addLayerBelow(b3d, below) else s.addLayer(b3d)
                }
                val offlineVector = packPath != null && !online
                if (online && richMap && s.getLayer("trailmark-road-name") == null) {
                    // The hosted style names only major roads at low zoom. Rich
                    // mode adds localized street names from zoom 11 on.
                    val names = SymbolLayer("trailmark-road-name", "openmaptiles")
                        .withProperties(
                            textField(
                                Expression.coalesce(
                                    Expression.get("name:" + lang.code),
                                    Expression.get("name"),
                                ),
                            ),
                            textFont(arrayOf("Noto Sans Regular")),
                            textSize(11f),
                            textMaxWidth(9f),
                            textColor(if (darkMap) "#E8EEEA" else "#1F2429"),
                            textHaloColor(if (darkMap) "#0E1113" else "#FFFFFF"),
                            textHaloWidth(1.2f),
                        )
                    names.withSourceLayer("transportation_name")
                    names.setFilter(
                        Expression.raw(
                            """["match",["get","class"],["motorway","trunk","primary","secondary","tertiary","minor","residential","service"],true,false]""",
                        ),
                    )
                    names.minZoom = 11f
                    s.addLayer(names)
                }
                val poiFilter = Expression.raw(
                    """["in","class","shop","restaurant","cafe","fast_food","bakery","bar","bank","pharmacy","hospital","fuel","supermarket","grocery","convenience","marketplace","hotel","station","bus","railway","transit","attraction","museum","theatre","cinema"]""",
                )
                val poiVis = visibility(if (pois) Property.VISIBLE else Property.NONE)
                val poiDot = CircleLayer("poi-dot", "openmaptiles").withProperties(
                    circleColor(if (darkMap) "#AEB6BF" else "#8A929B"),
                    circleRadius(3.5f),
                    circleStrokeColor(if (darkMap) "#0E1113" else "#FFFFFF"),
                    circleStrokeWidth(1.2f),
                    poiVis,
                )
                poiDot.withSourceLayer("poi")
                poiDot.setFilter(poiFilter)
                poiDot.minZoom = 14f
                s.addLayer(poiDot)
                val poiLabel = SymbolLayer("poi-label", "openmaptiles").withProperties(
                    textField(
                        Expression.coalesce(
                            Expression.get("name:" + lang.code),
                            Expression.get("name"),
                        ),
                    ),
                    textFont(arrayOf(if (offlineVector) "TrailmarkSans" else "Noto Sans Regular")),
                    textSize(10f),
                    textMaxWidth(8f),
                    textColor(if (darkMap) "#C9D2CC" else "#3F464E"),
                    textHaloColor(if (darkMap) "#0E1113" else "#FFFFFF"),
                    textHaloWidth(1.0f),
                    poiVis,
                )
                poiLabel.withSourceLayer("poi")
                poiLabel.setFilter(poiFilter)
                poiLabel.minZoom = 14f
                s.addLayer(poiLabel)
                s.addSource(GeoJsonSource("plan-source", EMPTY))
                s.addLayer(
                    LineLayer("plan-casing", "plan-source").withProperties(
                        lineColor(if (darkMap) "#0E1113" else "#FFFFFF"),
                        lineWidth(8f),
                        lineOpacity(0.45f),
                    ),
                )
                s.addLayer(
                    LineLayer("plan-line", "plan-source").withProperties(
                        lineColor(Expression.get("color")),
                        lineWidth(5f),
                    ),
                )
                s.addSource(GeoJsonSource("plan-dest-source", EMPTY))
                s.addLayer(
                    CircleLayer("plan-dest", "plan-dest-source").withProperties(
                        circleColor("#C6FF3D"),
                        circleRadius(9f),
                        circleStrokeColor("#0E1113"),
                        circleStrokeWidth(3f),
                    ),
                )
                s.addLayer(
                    SymbolLayer("plan-stop-num", "plan-dest-source").withProperties(
                        textField(Expression.get("n")),
                        textFont(arrayOf(if (offlineVector) "TrailmarkSans" else "Noto Sans Regular")),
                        textSize(11f),
                        textColor("#0E1113"),
                        textAllowOverlap(true),
                        textIgnorePlacement(true),
                    ),
                )
                s.addSource(GeoJsonSource("route-source", EMPTY))
                // The casing separates the accent line from whatever is under it:
                // a light or busy satellite basemap swallowed a bare 5px stroke.
                s.addLayer(
                    LineLayer("route-casing", "route-source").withProperties(
                        lineColor(if (darkMap) "#0E1113" else "#FFFFFF"),
                        lineWidth(8f),
                        lineOpacity(0.55f),
                        lineCap(Property.LINE_CAP_ROUND),
                        lineJoin(Property.LINE_JOIN_ROUND),
                    ),
                )
                s.addLayer(
                    LineLayer("route-layer", "route-source").withProperties(
                        lineColor(Expression.get("color")),
                        lineWidth(5f),
                        lineCap(Property.LINE_CAP_ROUND),
                        lineJoin(Property.LINE_JOIN_ROUND),
                    ),
                )
                // The exported video pins where the run began and ended; the live
                // map showed a bare line, so the two views disagreed.
                s.addSource(GeoJsonSource("route-ends-source", EMPTY))
                s.addLayer(
                    CircleLayer("route-end-start", "route-ends-source").withProperties(
                        circleColor("#C6FF3D"),
                        circleRadius(7f),
                        circleStrokeColor("#0E1113"),
                        circleStrokeWidth(3f),
                    ),
                )
                s.getLayerAs<CircleLayer>("route-end-start")?.setFilter(
                    Expression.raw("""["==","kind",0]"""),
                )
                s.addLayer(
                    CircleLayer("route-end-finish", "route-ends-source").withProperties(
                        circleColor("#0E1113"),
                        circleRadius(7f),
                        circleStrokeColor("#C6FF3D"),
                        circleStrokeWidth(3f),
                    ),
                )
                s.getLayerAs<CircleLayer>("route-end-finish")?.setFilter(
                    Expression.raw("""["==","kind",1]"""),
                )
                if (puckStyle.hasTrail) {
                    // One line, several translucent ribbons: MapLibre cannot
                    // taper a line, but a wide faint pass that dies early and a
                    // narrow hot pass that runs the whole way read as a tail.
                    s.addSource(
                        GeoJsonSource(
                            "comet-tail-source",
                            EMPTY,
                            GeoJsonOptions().withLineMetrics(true),
                        ),
                    )
                    val widthScale = tailWidthScale(puckStyle)
                    tailBands(puckStyle).forEachIndexed { i, band ->
                        addCometLayer(
                            s,
                            "comet-tail" + TAIL_LAYER_IDS[i],
                            band.copy(width = band.width * widthScale),
                        )
                    }
                }
                Sport.entries.forEach { sp ->
                    for (f in 0 until SPRITE_FRAMES) {
                        s.addImage(spriteImageId(sp, f, puckStyle), spriteBitmap(context, sp, f, puckStyle))
                    }
                    s.addImage("me-ghost-" + sp.name, ghostSpriteBitmapFor(context, sp))
                }
                s.addSource(GeoJsonSource("ghost-source", EMPTY))
                s.addLayer(
                    LineLayer("ghost-casing", "ghost-source").withProperties(
                        lineColor("#0E1113"),
                        lineWidth(6f),
                        lineOpacity(0.30f),
                    ),
                )
                s.addLayer(
                    LineLayer("ghost-line", "ghost-source").withProperties(
                        lineColor("#D7E0F0"),
                        lineWidth(3.2f),
                        lineOpacity(0.82f),
                        lineDasharray(arrayOf(1.3f, 1.6f)),
                    ),
                )
                s.addSource(GeoJsonSource("ghost-current-source", EMPTY))
                s.addLayer(
                    SymbolLayer("ghost-current-layer", "ghost-current-source").withProperties(
                        iconImage("me-ghost-" + sport.name),
                        iconSize(1f),
                        iconOpacity(0.92f),
                        iconRotate(0f),
                        iconRotationAlignment("map"),
                        iconAllowOverlap(true),
                        iconIgnorePlacement(true),
                    ),
                )
                s.addLayer(
                    SymbolLayer("ghost-label", "ghost-current-source").withProperties(
                        textField(t.ghost),
                        textFont(arrayOf(if (offlineVector) "TrailmarkSans" else "Noto Sans Regular")),
                        textSize(10f),
                        textColor("#E8EEEA"),
                        textHaloColor("#0E1113"),
                        textHaloWidth(1.3f),
                        textOffset(arrayOf(0f, 1.9f)),
                        textAllowOverlap(true),
                        textIgnorePlacement(true),
                    ),
                )
                s.addSource(GeoJsonSource("user-accuracy-source", EMPTY))
                s.addLayer(
                    FillLayer("user-accuracy-layer", "user-accuracy-source").withProperties(
                        fillColor("#C6FF3D"),
                        fillOpacity(0.12f),
                    ),
                )
                s.addSource(GeoJsonSource("user-source", EMPTY))
                s.addLayer(
                    CircleLayer("user-layer", "user-source").withProperties(
                        circleColor("#C6FF3D"),
                        circleRadius(8f),
                        circleStrokeColor("#FFFFFF"),
                        circleStrokeWidth(3f),
                    ),
                )
                s.addSource(GeoJsonSource("current-source", EMPTY))
                s.addLayer(
                    SymbolLayer("current-layer", "current-source").withProperties(
                        iconImage(frameIconExpr(sport, puckStyle)),
                        iconSize(0.98f * if (puckStyle.wideArt) cometIconScale else 1f),
                        iconRotate(lastBearing),
                        iconRotationAlignment("map"),
                        iconAllowOverlap(true),
                        iconIgnorePlacement(true),
                    ),
                )
                // Clustered: a run with fifty photos used to pile the pins into one
                // red blob. Points merge into a counted bubble until the camera is
                // close enough for them to stand apart.
                s.addSource(
                    GeoJsonSource(
                        "media-source",
                        EMPTY,
                        GeoJsonOptions()
                            .withCluster(true)
                            .withClusterMaxZoom(14)
                            .withClusterRadius(48),
                    ),
                )
                s.addLayer(
                    CircleLayer("media-clusters", "media-source").withProperties(
                        circleColor("#E5484D"),
                        circleRadius(
                            Expression.step(
                                Expression.get("point_count"),
                                Expression.literal(9f),
                                Expression.stop(5, Expression.literal(12f)),
                                Expression.stop(20, Expression.literal(15f)),
                            ),
                        ),
                        circleStrokeColor("#FFFFFF"),
                        circleStrokeWidth(2.5f),
                    ),
                )
                s.getLayerAs<CircleLayer>("media-clusters")?.setFilter(
                    Expression.raw("""["has","point_count"]"""),
                )
                s.addLayer(
                    SymbolLayer("media-cluster-count", "media-source").withProperties(
                        textField(Expression.get("point_count_abbreviated")),
                        textFont(arrayOf(if (offlineVector) "TrailmarkSans" else "Noto Sans Regular")),
                        textSize(11f),
                        textColor("#FFFFFF"),
                        textAllowOverlap(true),
                        textIgnorePlacement(true),
                    ),
                )
                s.getLayerAs<SymbolLayer>("media-cluster-count")?.setFilter(
                    Expression.raw("""["has","point_count"]"""),
                )
                s.addLayer(
                    CircleLayer("media-dots", "media-source").withProperties(
                        circleColor("#E5484D"),
                        circleRadius(6.5f),
                        circleStrokeColor("#FFFFFF"),
                        circleStrokeWidth(2.5f),
                    ),
                )
                s.getLayerAs<CircleLayer>("media-dots")?.setFilter(
                    Expression.raw("""["!",["has","point_count"]]"""),
                )
                style = s
            }
        }
    }

    LaunchedEffect(pois, style) {
        val s = style.live() ?: return@LaunchedEffect
        val v = visibility(if (pois) Property.VISIBLE else Property.NONE)
        s.getLayerAs<CircleLayer>("poi-dot")?.setProperties(v)
        s.getLayerAs<SymbolLayer>("poi-label")?.setProperties(v)
    }

    LaunchedEffect(sport) {
        val ghostImg = "me-ghost-" + sport.name
        style.live()?.getLayerAs<SymbolLayer>("current-layer")
            ?.setProperties(iconImage(frameIconExpr(sport, puckStyle)))
        style.live()?.getLayerAs<SymbolLayer>("ghost-current-layer")?.setProperties(iconImage(ghostImg))
    }

    LaunchedEffect(planChunks, style) {
        val s = style.live() ?: return@LaunchedEffect
        val features = planChunks.map { chunk ->
            val f = Feature.fromGeometry(
                LineString.fromLngLats(chunk.points.map { Point.fromLngLat(it.lon, it.lat) }),
            )
            f.addStringProperty("color", gradeColorHex(chunk.gradePercent))
            f
        }
        s.getSourceAs<GeoJsonSource>("plan-source")?.setGeoJson(
            if (features.isEmpty()) EMPTY else FeatureCollection.fromFeatures(features.toTypedArray()),
        )
    }

    LaunchedEffect(planChunks, fitPlan) {
        if (!fitPlan) return@LaunchedEffect
        val pts = planChunks.flatMap { it.points }
        if (pts.size < 2) return@LaunchedEffect
        val bounds = LatLngBounds.Builder()
            .apply { pts.forEach { include(LatLng(it.lat, it.lon)) } }
            .build()
        mapView.getMapAsync { map ->
            following = false
            fitted = true
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 140))
        }
    }

    LaunchedEffect(planStops, planDest, style) {
        val s = style.live() ?: return@LaunchedEffect
        val stops = if (planStops.isNotEmpty()) {
            planStops
        } else {
            planDest?.let { listOf(it) } ?: emptyList()
        }
        val features = stops.mapIndexed { i, st ->
            Feature.fromGeometry(Point.fromLngLat(st.second, st.first)).apply {
                addStringProperty("n", (i + 1).toString())
            }
        }
        s.getSourceAs<GeoJsonSource>("plan-dest-source")?.setGeoJson(
            if (features.isEmpty()) EMPTY else FeatureCollection.fromFeatures(features.toTypedArray()),
        )
    }

    LaunchedEffect(mediaMarks, style) {
        val s = style.live() ?: return@LaunchedEffect
        val features = mediaMarks.mapNotNull { m ->
            val la = m.lat
            val lo = m.lon
            if (la == null || lo == null) {
                null
            } else {
                Feature.fromGeometry(Point.fromLngLat(lo, la)).apply {
                    addNumberProperty("idx", m.idx.toDouble())
                }
            }
        }
        s.getSourceAs<GeoJsonSource>("media-source")?.setGeoJson(
            if (features.isEmpty()) EMPTY else FeatureCollection.fromFeatures(features.toTypedArray()),
        )
    }

    val routeRuns = remember(route) {
        // Rejected fixes are kept so the engine can re-anchor, but they are not
        // the path: drawing them is what makes the line jump across buildings.
        splitRuns(displayablePoints(route)) { it.type == WaypointType.IDLE }
            .map { douglasPeucker(it, 4.0, { it.lat }, { it.lon }) }
            .filter { it.size >= 2 }
    }
    val ghostRuns = remember(ghost) {
        splitRuns(displayablePoints(ghost)) { it.type == WaypointType.IDLE }
            .map { douglasPeucker(it, 4.0, { it.lat }, { it.lon }) }
            .filter { it.size >= 2 }
    }
    // With a tailed style selected the last stretch of route becomes the
    // ribbon, so the flat accent line stops where the tail starts.
    val comet = remember(routeRuns, current, puckStyle) {
        if (puckStyle.hasTrail && current != null) {
            cometSplit(
                routeRuns,
                current,
                mapTailMeters(puckStyle),
                attachFocus = puckStyle == PuckStyle.COMET,
            )
        } else {
            null
        }
    }
    val drawnRuns = comet?.runs ?: routeRuns
    // The route carries a per-feature colour so one layer can draw a plain line
    // or a graded one. Grade colouring is a choice: the accent green is the
    // app's own mark and stays the default.
    val routeFeatures = remember(drawnRuns, routeColor) {
        val pieces = if (routeColor) {
            gradeRuns(drawnRuns)
        } else {
            drawnRuns.map { it to ROUTE_PLAIN_COLOR }
        }
        pieces.map { (pts, hex) ->
            Feature.fromGeometry(
                LineString.fromLngLats(pts.map { Point.fromLngLat(it.lon, it.lat) }),
            ).apply { addStringProperty("color", hex) }
        }
    }
    LaunchedEffect(routeFeatures, ghostRuns, style) {
        val s = style.live() ?: return@LaunchedEffect
        val routeFc = if (routeFeatures.isNotEmpty()) {
            FeatureCollection.fromFeatures(routeFeatures.toTypedArray())
        } else {
            EMPTY
        }
        s.getSourceAs<GeoJsonSource>("route-source")?.setGeoJson(routeFc)
        val ghostFc = if (ghostRuns.isNotEmpty()) {
            FeatureCollection.fromFeatures(
                ghostRuns.map { run ->
                    Feature.fromGeometry(
                        LineString.fromLngLats(run.map { Point.fromLngLat(it.lon, it.lat) }),
                    )
                }.toTypedArray(),
            )
        } else {
            EMPTY
        }
        s.getSourceAs<GeoJsonSource>("ghost-source")?.setGeoJson(ghostFc)
        // Start and finish pins, taken from the recorded route rather than the
        // drawn runs: the tail split trims the drawn path near the live marker.
        val ends = if (route.size >= 2) {
            val first = route.first()
            val last = route.last()
            FeatureCollection.fromFeatures(
                arrayOf(
                    Feature.fromGeometry(Point.fromLngLat(first.lon, first.lat)).apply {
                        addNumberProperty("kind", 0.0)
                    },
                    Feature.fromGeometry(Point.fromLngLat(last.lon, last.lat)).apply {
                        addNumberProperty("kind", 1.0)
                    },
                ),
            )
        } else {
            EMPTY
        }
        s.getSourceAs<GeoJsonSource>("route-ends-source")?.setGeoJson(ends)
    }

    val tailSourceId = "comet-tail-source"
    LaunchedEffect(comet?.tail, style, tailSourceId) {
        val s = style.live() ?: return@LaunchedEffect
        val tail = comet?.tail.orEmpty()
        val fc = if (tail.size >= 2) {
            FeatureCollection.fromFeatures(
                arrayOf(
                    Feature.fromGeometry(
                        LineString.fromLngLats(tail.map { Point.fromLngLat(it.lon, it.lat) }),
                    ),
                ),
            )
        } else {
            EMPTY
        }
        s.getSourceAs<GeoJsonSource>(tailSourceId)?.setGeoJson(fc)
    }

    LaunchedEffect(current, ghostCurrent, userFix, style, frameIndex) {
        val s = style.live() ?: return@LaunchedEffect
        val curFc = current?.let {
            val f = Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat))
            f.addNumberProperty("frame", (frameIndex % SPRITE_FRAMES).toDouble())
            FeatureCollection.fromFeatures(arrayOf(f))
        } ?: EMPTY
        s.getSourceAs<GeoJsonSource>("current-source")?.setGeoJson(curFc)
        current?.bearingDeg?.let { b ->
            val target = b.toFloat()
            val delta = ((target - lastBearing + 540f) % 360f) - 180f
            lastBearing = (lastBearing + delta * 0.4f + 360f) % 360f
        }
        s.getLayerAs<SymbolLayer>("current-layer")?.setProperties(iconRotate(lastBearing))
        val ghostCurFc = ghostCurrent?.let {
            FeatureCollection.fromFeatures(
                arrayOf(Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat))),
            )
        } ?: EMPTY
        s.getSourceAs<GeoJsonSource>("ghost-current-source")?.setGeoJson(ghostCurFc)
        s.getLayerAs<SymbolLayer>("ghost-current-layer")?.setProperties(
            iconRotate(ghostCurrent?.bearingDeg?.toFloat() ?: 0f),
        )
        val fix = userFix
        val userFc = if (current == null && fix != null) {
            FeatureCollection.fromFeatures(
                arrayOf(Feature.fromGeometry(Point.fromLngLat(fix.lon, fix.lat))),
            )
        } else {
            EMPTY
        }
        s.getSourceAs<GeoJsonSource>("user-source")?.setGeoJson(userFc)
        val accFc = if (current == null && fix != null) {
            FeatureCollection.fromFeatures(
                arrayOf(accuracyPolygon(fix.lat, fix.lon, fix.accuracyM.coerceIn(5.0, 400.0))),
            )
        } else {
            EMPTY
        }
        s.getSourceAs<GeoJsonSource>("user-accuracy-source")?.setGeoJson(accFc)
    }

    LaunchedEffect(flyover) {
        tiltDeg = if (flyover) 55.0 else 0.0
        if (flyover) following = true
    }

    LaunchedEffect(route.size, current, ghostCurrent, following, userFix, tiltDeg, flyover) {
        mapView.getMapAsync { map ->
            val c = current ?: run {
                val fix = userFix
                when {
                    fix != null && !fixCentered && following -> {
                        map.cameraPosition = CameraPosition.Builder()
                            .target(LatLng(fix.lat, fix.lon))
                            .zoom(14.0)
                            .tilt(tiltDeg)
                            .build()
                        fixCentered = true
                        worldShown = true
                    }
                    fix == null && !worldShown -> {
                        map.cameraPosition = CameraPosition.Builder()
                            .target(LatLng(20.0, 10.0))
                            .zoom(1.6)
                            .build()
                        worldShown = true
                    }
                }
                return@getMapAsync
            }
            if (!fitted && route.size >= 2) {
                val first = route.first()
                val last = route.last()
                if (haversineMeters(first.lat, first.lon, last.lat, last.lon) < 150.0) {
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(first.lat, first.lon))
                        .zoom(16.0)
                        .tilt(tiltDeg)
                        .build()
                } else {
                    val bounds = LatLngBounds.Builder()
                        .include(LatLng(first.lat, first.lon))
                        .include(LatLng(last.lat, last.lon))
                        .build()
                    fitting = true
                    map.animateCamera(
                        CameraUpdateFactory.newLatLngBounds(bounds, 120),
                        object : MapLibreMap.CancelableCallback {
                            override fun onCancel() {
                                fitting = false
                                fitted = true
                            }

                            override fun onFinish() {
                                fitting = false
                                fitted = true
                            }
                        },
                    )
                }
                fitted = true
                return@getMapAsync
            }
            if (following && !fitting) {
                val target = c.bearingDeg?.toFloat() ?: smoothBearing
                val delta = ((target - smoothBearing + 540f) % 360f) - 180f
                smoothBearing = (smoothBearing + delta * 0.3f + 360f) % 360f
                // Keep the ghost on screen: zoom out only as far as the gap requires.
                val ghostGap = ghostCurrent?.let {
                    haversineMeters(c.lat, c.lon, it.lat, it.lon)
                } ?: 0.0
                val followZoom = when {
                    flyover -> 15.5
                    ghostGap > 700.0 -> 12.8
                    ghostGap > 450.0 -> 13.8
                    ghostGap > 250.0 -> 14.8
                    else -> 16.0
                }
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(c.lat, c.lon))
                    .zoom(followZoom)
                    .bearing(smoothBearing.toDouble())
                    .tilt(tiltDeg)
                    .build()
            }
        }
    }

    val bottomPad = with(LocalDensity.current) { attributionBottom.toDp() } + 12.dp
    Box(modifier = modifier) {
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { mapView })
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = bottomPad + controlsBottomInset),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                onClick = {
                    following = true
                    val c = current
                    val fix = userFix
                    when {
                        c != null -> mapView.getMapAsync { map ->
                            smoothBearing = (c.bearingDeg ?: 0.0).toFloat()
                            map.cameraPosition = CameraPosition.Builder()
                                .target(LatLng(c.lat, c.lon))
                                .zoom(16.0)
                                .bearing(smoothBearing.toDouble())
                                .tilt(tiltDeg)
                                .build()
                            fitted = true
                        }
                        !locationGranted() -> onNeedPermission()
                        fix != null -> mapView.getMapAsync { map ->
                            smoothBearing = (fix.bearingDeg ?: 0.0).toFloat()
                            map.cameraPosition = CameraPosition.Builder()
                                .target(LatLng(fix.lat, fix.lon))
                                .zoom(16.0)
                                .bearing(smoothBearing.toDouble())
                                .tilt(tiltDeg)
                                .build()
                            fitted = true
                        }
                        else -> pendingLocate = true
                    }
                },
                color = Palette.surface.copy(alpha = 0.92f),
                shape = CircleShape,
                modifier = Modifier.size(44.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.LocationOn,
                        contentDescription = t.mapRecenter,
                        tint = if (following) Palette.accent else Palette.textSecondary,
                    )
                }
            }
            Surface(
                onClick = { mapView.getMapAsync { map -> map.animateCamera(CameraUpdateFactory.zoomIn()) } },
                color = Palette.surface.copy(alpha = 0.92f),
                shape = CircleShape,
                modifier = Modifier.size(44.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Add, contentDescription = "+", tint = Palette.text)
                }
            }
            Surface(
                onClick = { mapView.getMapAsync { map -> map.animateCamera(CameraUpdateFactory.zoomOut()) } },
                color = Palette.surface.copy(alpha = 0.92f),
                shape = CircleShape,
                modifier = Modifier.size(44.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("-", color = Palette.text, fontSize = 24.sp)
                }
            }
            Surface(
                onClick = {
                    val next = if (tiltDeg > 1.0) 0.0 else 45.0
                    tiltDeg = next
                    mapView.getMapAsync { map ->
                        map.animateCamera(CameraUpdateFactory.tiltTo(next))
                    }
                },
                color = Palette.surface.copy(alpha = 0.92f),
                shape = CircleShape,
                modifier = Modifier.size(44.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (tiltDeg > 1.0) "2D" else "3D",
                        color = if (tiltDeg > 1.0) Palette.text else Palette.accent,
                        fontSize = 13.sp,
                    )
                }
            }
            Surface(
                onClick = {
                    pois = !pois
                    prefs.edit().putBoolean("map_pois", pois).apply()
                },
                color = Palette.surface.copy(alpha = 0.92f),
                shape = CircleShape,
                modifier = Modifier.size(44.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "POI",
                        color = if (pois) Palette.accent else Palette.text,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}


/** The style only while usable: MapLibre throws when a newer style replaced it mid-load. */
private fun Style?.live(): Style? = this?.takeIf { it.isFullyLoaded }
