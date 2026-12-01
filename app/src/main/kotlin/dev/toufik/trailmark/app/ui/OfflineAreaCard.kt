package dev.toufik.trailmark.app.ui

import android.content.Context
import android.location.Location
import android.location.LocationManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.toufik.trailmark.app.LocalLang
import dev.toufik.trailmark.app.LocalTexts
import dev.toufik.trailmark.app.Palette
import dev.toufik.trailmark.app.Texts
import dev.toufik.trailmark.app.extraText
import dev.toufik.trailmark.app.maps.ONLINE_STYLE_URL
import dev.toufik.trailmark.app.maps.ONLINE_STYLE_URL_LIGHT
import dev.toufik.trailmark.app.maps.OfflineRegions
import dev.toufik.trailmark.regions.TileMath
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds

private val RADIUS_CHOICES = listOf(2.0, 5.0, 10.0, 25.0, 50.0)
private val MAX_ZOOM_CHOICES = listOf(13, 14, 15)
/** Above this the download is still allowed, but the user confirms the size first. */
private const val TILE_BUDGET = 3_000L
/** Above this a download is refused: too large for a phone and a mobile connection. */
private const val MAX_TILES = 20_000L
private const val AVG_TILE_BYTES = 22_000.0

/** Downloads an area around the current position or a point picked on the map. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflineAreaCard(
    onCompleted: () -> Unit,
    blocked: Boolean = false,
    onBlocked: () -> Unit = {},
    pickedCenter: Pair<Double, Double>? = null,
    onPickOnMap: () -> Unit = {},
    onUseLocation: () -> Unit = {},
) {
    val context = LocalContext.current
    val t = LocalTexts.current
    val lang = LocalLang.current
    val scope = rememberCoroutineScope()
    val regions = remember { OfflineRegions(context) }
    var gpsCenter by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var located by remember { mutableStateOf(false) }
    var radiusKm by remember { mutableStateOf(5.0) }
    var maxZoom by remember { mutableStateOf(14) }
    var progress by remember { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmMb by remember { mutableStateOf<Double?>(null) }

    LaunchedEffect(Unit) {
        gpsCenter = withContext(Dispatchers.IO) { lastKnownCenter(context) }
        located = true
    }

    val c = pickedCenter ?: gpsCenter
    val bbox = c?.let { TileMath.bboxAround(it.first, it.second, radiusKm) }
    val tiles = bbox?.let { TileMath.tileCount(it[0], it[1], it[2], it[3], 11, maxZoom) } ?: 0L
    val sizeMb = tiles * AVG_TILE_BYTES / 1_048_576.0
    val big = tiles > TILE_BUDGET
    val tooBig = tiles > MAX_TILES

    fun startDownload() {
        if (blocked) {
            onBlocked()
            return
        }
        error = null
        progress = 0
        scope.launch {
            try {
                val b = bbox ?: return@launch
                val bounds = LatLngBounds.Builder()
                    .include(LatLng(b[1], b[0]))
                    .include(LatLng(b[3], b[2]))
                    .build()
                val name = "${
                    if (pickedCenter != null) extraText(lang, "areaPicked") else t.aroundYou
                } · ${radiusKm.toInt()} ${t.km}"
                regions.download(
                    name = name,
                    bounds = bounds,
                    minZoom = 11.0,
                    maxZoom = maxZoom.toDouble(),
                    styleUrl = ONLINE_STYLE_URL,
                    extraStyleUrl = ONLINE_STYLE_URL_LIGHT,
                    onProgress = { progress = it },
                )
                onCompleted()
            } catch (e: Throwable) {
                error = e.message ?: t.loadFailed
            } finally {
                progress = null
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(t.offlineArea, color = Palette.text, fontSize = 18.sp)
        when {
            !located && pickedCenter == null -> Text(t.searching, color = Palette.textSecondary, fontSize = 13.sp)
            c == null -> Text(t.needsLocation, color = Palette.textSecondary, fontSize = 13.sp)
            else -> {
                FlowRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = pickedCenter == null,
                        onClick = onUseLocation,
                        label = { Text(extraText(lang, "areaHere")) },
                    )
                    FilterChip(
                        selected = pickedCenter != null,
                        onClick = onPickOnMap,
                        label = { Text(extraText(lang, "areaPick")) },
                    )
                    Text(
                        "${String.format(Locale.US, "%.5f", c.first)}, ${
                            String.format(Locale.US, "%.5f", c.second)
                        }",
                        color = Palette.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                FlowRow(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(t.radius, color = Palette.textSecondary, fontSize = 13.sp)
                    RADIUS_CHOICES.forEach { r ->
                        FilterChip(
                            selected = radiusKm == r,
                            onClick = { radiusKm = r },
                            label = { Text("${r.toInt()} ${t.km}") },
                        )
                    }
                }
                FlowRow(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(t.detail, color = Palette.textSecondary, fontSize = 13.sp)
                    MAX_ZOOM_CHOICES.forEach { z ->
                        FilterChip(
                            selected = maxZoom == z,
                            onClick = { maxZoom = z },
                            label = { Text(detailLabel(t, z)) },
                        )
                    }
                }
                Text(
                    "${t.approx} $tiles ${t.tiles} · ${
                        String.format(Locale.US, "%.1f", sizeMb)
                    } MB",
                    color = if (tooBig) Palette.accent else Palette.textSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
                if (tooBig) {
                    Text(t.tooManyTiles, color = Palette.accent, fontSize = 12.sp)
                } else if (big) {
                    Text(extraText(lang, "bigHint"), color = Palette.textSecondary, fontSize = 12.sp)
                }
                error?.let { Text(it, color = Palette.dangerText, fontSize = 12.sp) }
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val p = progress
                    Button(
                        enabled = !tooBig && p == null,
                        onClick = {
                            if (big && !blocked) confirmMb = sizeMb else startDownload()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Palette.accent,
                            contentColor = Palette.onAccent,
                        ),
                    ) { Text(t.downloadArea) }
                    if (p != null) {
                        Text(
                            "  ${t.installing} $p%",
                            color = Palette.textSecondary,
                            fontSize = 13.sp,
                        )
                    }
                    if (blocked) {
                        Text(
                            "  " + paywallText(LocalLang.current, "onlyPro"),
                            color = Palette.textSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }

    val mb = confirmMb
    if (mb != null) {
        AlertDialog(
            onDismissRequest = { confirmMb = null },
            title = { Text(extraText(lang, "bigDownload")) },
            text = {
                Text(
                    String.format(
                        Locale.US,
                        extraText(lang, "bigDownloadBody"),
                        String.format(Locale.US, "%.0f", mb),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmMb = null
                    startDownload()
                }) { Text(extraText(lang, "areaConfirm")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmMb = null }) { Text(t.cancel) }
            },
        )
    }
}

private fun detailLabel(t: Texts, zoom: Int): String = when (zoom) {
    13 -> t.detailLight
    14 -> t.detailNormal
    else -> t.detailFine
}

/** Last position known to any provider, or null when none was ever recorded. */
fun lastKnownCenter(context: Context): Pair<Double, Double>? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    var best: Location? = null
    for (p in listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )) {
        val loc = try {
            lm.getLastKnownLocation(p)
        } catch (_: SecurityException) {
            null
        } ?: continue
        if (best == null || loc.time > best.time) best = loc
    }
    return best?.let { it.latitude to it.longitude }
}
