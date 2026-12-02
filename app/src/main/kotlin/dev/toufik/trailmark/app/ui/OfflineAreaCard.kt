package dev.toufik.trailmark.app.ui

import android.content.Context
import android.location.Location
import android.location.LocationManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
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

/**
 * The OpenFreeMap vector tiles stop at zoom 14, so this is the whole usable
 * detail range: z15 would return empty tiles and only inflate the estimate.
 */
private val MAX_ZOOM_CHOICES = listOf(12, 13, 14)

/** Above this the download is still allowed, but the user confirms the size first. */
private const val TILE_BUDGET = 3_000L

/** Above this a download is refused: too large for a phone and a mobile connection. */
private const val MAX_TILES = 20_000L

/**
 * Measured on the real tile source: a zoom-14 tile costs about 3.5 KB, a
 * zoom-12 one about 9 KB. 4 KB across the pyramid errs on the safe side.
 */
private const val AVG_TILE_BYTES = 4_000.0

/**
 * Style JSON, sprites and glyphs stored with every area on top of the tiles.
 * The glyph ranges alone are several megabytes, so small areas are dominated
 * by this: a measured 2 km / 5 km area stores about 5.5 MB of them.
 */
private const val STYLE_OVERHEAD_MB = 5.0

private val CardShape = RoundedCornerShape(20.dp)
private val PillShape = RoundedCornerShape(12.dp)

/** Downloads an area around the current position or a point picked on the map. */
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
    val sizeMb = if (tiles > 0) {
        tiles * AVG_TILE_BYTES / 1_048_576.0 + STYLE_OVERHEAD_MB
    } else {
        0.0
    }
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Palette.surface)
            .padding(16.dp),
    ) {
        Text(
            t.offlineArea,
            color = Palette.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            extraText(lang, "areaSub"),
            color = Palette.textSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 2.dp),
        )

        when {
            !located && pickedCenter == null -> Text(
                t.searching,
                color = Palette.textSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 14.dp),
            )
            c == null -> Text(
                t.needsLocation,
                color = Palette.textSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 14.dp),
            )
            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Pill(
                        selected = pickedCenter == null,
                        onClick = onUseLocation,
                        modifier = Modifier.weight(1f),
                    ) { Text(extraText(lang, "areaHere"), fontSize = 13.sp) }
                    Pill(
                        selected = pickedCenter != null,
                        onClick = onPickOnMap,
                        modifier = Modifier.weight(1f),
                    ) { Text(extraText(lang, "areaPick"), fontSize = 13.sp) }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        "${formatCoord(c.first)}, ${formatCoord(c.second)}",
                        color = Palette.textSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }

                Divider(modifier = Modifier.padding(top = 16.dp, bottom = 2.dp))

                SectionLabel(t.radius)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RADIUS_CHOICES.forEach { r ->
                        Pill(
                            selected = radiusKm == r,
                            onClick = { radiusKm = r },
                            modifier = Modifier.weight(1f),
                        ) { Text("${r.toInt()} ${t.km}", fontSize = 12.sp) }
                    }
                }

                SectionLabel(t.detail)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MAX_ZOOM_CHOICES.forEach { z ->
                        Pill(
                            selected = maxZoom == z,
                            onClick = { maxZoom = z },
                            modifier = Modifier.weight(1f),
                        ) { Text(detailLabel(t, z), fontSize = 12.sp) }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .clip(PillShape)
                        .background(Palette.bg)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${t.approx} $tiles ${t.tiles}",
                            color = Palette.textSecondary,
                            fontSize = 12.sp,
                        )
                        if (big) {
                            Text(
                                if (tooBig) t.tooManyTiles else extraText(lang, "bigHint"),
                                color = if (tooBig) Palette.dangerText else Palette.accent,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            String.format(Locale.US, "%.1f", sizeMb) + " MB",
                            color = if (tooBig) Palette.dangerText else Palette.text,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }

                error?.let {
                    Text(
                        it,
                        color = Palette.dangerText,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }

                val p = progress
                Button(
                    enabled = !tooBig && p == null,
                    onClick = {
                        if (big && !blocked) confirmMb = sizeMb else startDownload()
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(50.dp),
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Palette.accent,
                        contentColor = Palette.onAccent,
                        disabledContainerColor = Palette.accent.copy(alpha = 0.18f),
                        disabledContentColor = Palette.textSecondary,
                    ),
                ) {
                    Text(
                        if (p == null) t.downloadArea else "${t.installing} $p%",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (p != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Palette.bg),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(p / 100f)
                                .background(Palette.accent),
                        )
                    }
                }
                if (blocked) {
                    Text(
                        paywallText(lang, "onlyPro"),
                        color = Palette.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }

    val mb = confirmMb
    if (mb != null) {
        AlertDialog(
            onDismissRequest = { confirmMb = null },
            // The tap that opens this dialog is still "outside" the dialog
            // window when it is released, which would dismiss it on the spot.
            properties = DialogProperties(dismissOnClickOutside = false),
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

/** One rounded choice inside a row of mutually exclusive pills. */
@Composable
private fun Pill(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(PillShape)
            .background(if (selected) Palette.accent else Palette.bg)
            .then(
                if (selected) Modifier
                else Modifier.border(1.dp, Palette.textSecondary.copy(alpha = 0.22f), PillShape),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (selected) Palette.onAccent else Palette.text,
        ) { content() }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = Palette.textSecondary,
        fontSize = 12.sp,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun Divider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Palette.textSecondary.copy(alpha = 0.12f)),
    )
}

private fun formatCoord(v: Double): String = String.format(Locale.US, "%.5f", v)

private fun detailLabel(t: Texts, zoom: Int): String = when (zoom) {
    12 -> t.detailLight
    13 -> t.detailNormal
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
