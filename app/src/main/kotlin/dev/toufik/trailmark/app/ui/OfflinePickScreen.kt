package dev.toufik.trailmark.app.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import dev.toufik.trailmark.app.LocalLang
import dev.toufik.trailmark.app.LocalTexts
import dev.toufik.trailmark.app.Palette
import dev.toufik.trailmark.app.extraText
import dev.toufik.trailmark.app.maps.ONLINE_STYLE_URL
import dev.toufik.trailmark.app.maps.ONLINE_STYLE_URL_LIGHT
import dev.toufik.trailmark.app.maps.mapStyleDark
import dev.toufik.trailmark.app.maps.mapStyleOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import java.util.Locale

/**
 * Full-screen picker for an offline area: the crosshair marks the centre and
 * the camera position is what gets downloaded, so any place on Earth works and
 * not just the current position.
 */
@Composable
fun OfflinePickScreen(
    initial: Pair<Double, Double>?,
    onCancel: () -> Unit,
    onConfirm: (Pair<Double, Double>) -> Unit,
) {
    val context = LocalContext.current
    val t = LocalTexts.current
    val lang = LocalLang.current
    val prefs = remember { context.getSharedPreferences("trailmark", Context.MODE_PRIVATE) }
    val styleUrl = remember(prefs) {
        if (mapStyleDark(mapStyleOf(prefs))) ONLINE_STYLE_URL else ONLINE_STYLE_URL_LIGHT
    }
    var center by remember { mutableStateOf(initial) }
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

    LaunchedEffect(Unit) {
        val start = initial
            ?: withContext(Dispatchers.IO) { lastKnownCenter(context) }
            ?: (36.7538 to 3.0588)
        mapView.getMapAsync { map ->
            val d = context.resources.displayMetrics.density
            map.uiSettings.setLogoMargins((16 * d).toInt(), 0, 0, (212 * d).toInt())
            map.uiSettings.setAttributionMargins(
                (16 * d).toInt(),
                0,
                (16 * d).toInt(),
                (212 * d).toInt(),
            )
            map.uiSettings.isCompassEnabled = false
            map.setStyle(Style.Builder().fromUri(styleUrl)) {
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(start.first, start.second))
                    .zoom(11.0)
                    .build()
                center = start
            }
            map.addOnCameraIdleListener {
                val p = map.cameraPosition?.target ?: return@addOnCameraIdleListener
                center = p.latitude to p.longitude
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Palette.bg)) {
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { mapView })

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .background(Palette.surface.copy(alpha = 0.97f))
                .statusBarsPadding()
                .padding(horizontal = 4.dp)
                .height(52.dp),
        ) {
            Text(
                t.offlineArea,
                color = Palette.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.Center),
            )
            TextButton(
                onClick = onCancel,
                modifier = Modifier.align(Alignment.CenterStart),
            ) { Text(t.back, color = Palette.accent) }
        }

        Canvas(modifier = Modifier.align(Alignment.Center).size(44.dp)) {
            val mid = Offset(size.width / 2f, size.height / 2f)
            val halo = Palette.bg.copy(alpha = 0.55f)
            drawCircle(color = halo, radius = 6.dp.toPx(), center = mid)
            drawCircle(
                color = halo,
                radius = 14.dp.toPx(),
                center = mid,
                style = Stroke(width = 3.5.dp.toPx()),
            )
            drawCircle(color = Palette.accent, radius = 4.dp.toPx(), center = mid)
            drawCircle(
                color = Palette.accent,
                radius = 14.dp.toPx(),
                center = mid,
                style = Stroke(width = 1.5.dp.toPx()),
            )
            val arm = 9.dp.toPx()
            drawLine(
                color = Palette.accent,
                start = Offset(mid.x - arm, mid.y),
                end = Offset(mid.x + arm, mid.y),
                strokeWidth = 1.5.dp.toPx(),
            )
            drawLine(
                color = Palette.accent,
                start = Offset(mid.x, mid.y - arm),
                end = Offset(mid.x, mid.y + arm),
                strokeWidth = 1.5.dp.toPx(),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(Palette.bg)
                .navigationBarsPadding()
                .padding(16.dp),
        ) {
            Text(extraText(lang, "areaHint"), color = Palette.textSecondary, fontSize = 13.sp)
            center?.let { c ->
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        "${String.format(Locale.US, "%.5f", c.first)}, ${
                            String.format(Locale.US, "%.5f", c.second)
                        }",
                        color = Palette.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                }
            }
            Button(
                onClick = { center?.let(onConfirm) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Palette.accent,
                    contentColor = Palette.onAccent,
                ),
            ) {
                Text(
                    extraText(lang, "areaConfirm"),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
