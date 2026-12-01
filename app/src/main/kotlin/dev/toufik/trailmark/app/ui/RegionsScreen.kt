package dev.toufik.trailmark.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.toufik.trailmark.app.FREE_OFFLINE_AREAS
import dev.toufik.trailmark.app.LocalPremium
import dev.toufik.trailmark.app.LocalTexts
import dev.toufik.trailmark.app.Palette
import dev.toufik.trailmark.app.maps.HttpBytesFetcher
import dev.toufik.trailmark.app.maps.MANIFEST_URL
import dev.toufik.trailmark.app.maps.MapPacks
import dev.toufik.trailmark.app.maps.OfflineRegions
import dev.toufik.trailmark.app.maps.ROUTING_MANIFEST_URL
import dev.toufik.trailmark.app.maps.SavedRegion
import dev.toufik.trailmark.app.trialClock
import dev.toufik.trailmark.app.plan.GhRouter
import dev.toufik.trailmark.regions.RegionManifest
import dev.toufik.trailmark.regions.RegionPack
import dev.toufik.trailmark.regions.parseManifest
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val RowShape = RoundedCornerShape(14.dp)

@Composable
fun RegionsScreen(
    onBack: () -> Unit,
    onPaywall: () -> Unit,
    onPickMode: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val t = LocalTexts.current
    val scope = rememberCoroutineScope()
    val premium = LocalPremium.current
    val pro = premium?.isPro(trialClock(context)) == true
    var manifest by remember { mutableStateOf<RegionManifest?>(null) }
    var routingManifest by remember { mutableStateOf<RegionManifest?>(null) }
    var routingFailed by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var installing by remember { mutableStateOf<String?>(null) }
    var installed by remember { mutableStateOf(setOf<String>()) }
    var routingInstalled by remember { mutableStateOf(setOf<String>()) }
    var savedAreas by remember { mutableStateOf(listOf<SavedRegion>()) }
    var picked by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var picking by remember { mutableStateOf(false) }
    val manager = remember { MapPacks.manager(context) }
    val routingManager = remember { MapPacks.routingManager(context) }
    val regions = remember { OfflineRegions(context) }
    val packBlocked =
        !pro && savedAreas.size + installed.size + routingInstalled.size >= FREE_OFFLINE_AREAS

    // The picker is full screen: hide the tab bar while it is open and let Back close it.
    val pickModeCallback = rememberUpdatedState(onPickMode)
    LaunchedEffect(picking) { pickModeCallback.value(picking) }
    DisposableEffect(Unit) {
        onDispose { pickModeCallback.value(false) }
    }
    BackHandler(enabled = picking) { picking = false }

    fun refreshInstalled(packs: List<RegionPack>) {
        installed = packs.filter { manager.isInstalled(it) }.map { it.id }.toSet()
    }

    fun refreshRoutingInstalled(packs: List<RegionPack>) {
        routingInstalled = packs.filter { routingManager.isInstalled(it) }.map { it.id }.toSet()
    }

    LaunchedEffect(Unit) {
        savedAreas = regions.list()
        try {
            val text = withContext(Dispatchers.IO) {
                HttpBytesFetcher.fetch(MANIFEST_URL).decodeToString()
            }
            val m = parseManifest(text)
            manifest = m
            refreshInstalled(m.packs)
        } catch (_: Throwable) {
            error = t.loadFailed
        }
        try {
            val text = withContext(Dispatchers.IO) {
                HttpBytesFetcher.fetch(ROUTING_MANIFEST_URL).decodeToString()
            }
            val m = parseManifest(text)
            routingManifest = m
            refreshRoutingInstalled(m.packs)
        } catch (_: Throwable) {
            routingFailed = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Surface(color = Palette.bg, modifier = Modifier.fillMaxSize()) {
            // A plain scrolling column, not a LazyColumn: the download card keeps its
            // state (radius, detail, progress) and keeps downloading while the user
            // scrolls down to the saved areas.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onBack) { Text(t.back, color = Palette.accent) }
                    Text(
                        t.mapRegions,
                        color = Palette.text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                OfflineAreaCard(
                    blocked = !pro && savedAreas.size >= FREE_OFFLINE_AREAS,
                    onBlocked = onPaywall,
                    pickedCenter = picked,
                    onPickOnMap = { picking = true },
                    onUseLocation = { picked = null },
                    onCompleted = {
                        scope.launch { savedAreas = regions.list() }
                    },
                )

                SectionTitle(t.downloadedAreas, top = 24.dp)
                if (savedAreas.isEmpty()) {
                    Text(
                        t.noAreas,
                        color = Palette.textSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                } else {
                    savedAreas.forEach { r ->
                        key(r.id) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RowShape)
                                    .background(Palette.surface)
                                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        r.name,
                                        color = Palette.text,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    CompositionLocalProvider(
                                        LocalLayoutDirection provides LayoutDirection.Ltr,
                                    ) {
                                        Text(
                                            "${String.format(Locale.US, "%.1f", r.bytes / 1_048_576.0)} MB · ${r.tiles} ${t.tiles}",
                                            color = Palette.textSecondary,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(top = 2.dp),
                                        )
                                    }
                                }
                                TextButton(onClick = {
                                    scope.launch {
                                        runCatching { regions.delete(r.id) }
                                        savedAreas = regions.list()
                                    }
                                }) { Text(t.delete, color = Palette.dangerText, fontSize = 13.sp) }
                            }
                        }
                    }
                }

                SectionTitle(t.offlineRouting, subtitle = t.routingHint, top = 24.dp)
                val rm = routingManifest
                when {
                    rm == null && routingFailed -> Text(
                        t.loadFailed,
                        color = Palette.textSecondary,
                        fontSize = 13.sp,
                    )
                    rm == null -> Text(
                        t.searching,
                        color = Palette.textSecondary,
                        fontSize = 13.sp,
                    )
                    rm.packs.isEmpty() -> Text(
                        t.noAreas,
                        color = Palette.textSecondary,
                        fontSize = 13.sp,
                    )
                    else -> rm.packs.forEach { pack ->
                        key("r-${pack.id}") {
                            PackRow(
                                name = pack.name,
                                meta = "foot, bike · ${String.format(Locale.US, "%.1f", pack.sizeBytes / 1_048_576.0)} MB",
                                installed = pack.id in routingInstalled,
                                installing = installing == pack.id,
                                busy = installing != null,
                                installedLabel = t.installed,
                                downloadLabel = t.download,
                                installingLabel = t.installing,
                                deleteLabel = t.delete,
                                onInstall = {
                                    if (packBlocked) {
                                        onPaywall()
                                    } else {
                                        scope.launch {
                                            installing = pack.id
                                            try {
                                                withContext(Dispatchers.IO) {
                                                    routingManager.install(pack)
                                                    GhRouter.unpackInstalled(context)
                                                }
                                                refreshRoutingInstalled(rm.packs)
                                            } catch (_: Throwable) {
                                                error = t.loadFailed
                                            } finally {
                                                installing = null
                                            }
                                        }
                                    }
                                },
                                onDelete = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            routingManager.remove(pack)
                                            GhRouter.removeGraph(context, pack.id)
                                        }
                                        refreshRoutingInstalled(rm.packs)
                                    }
                                },
                            )
                        }
                    }
                }

                SectionTitle(t.prebuiltPacks, top = 24.dp)
                val m = manifest
                when {
                    error != null -> Text(
                        error!!,
                        color = Palette.textSecondary,
                        fontSize = 13.sp,
                    )
                    m == null -> Text(
                        t.searching,
                        color = Palette.textSecondary,
                        fontSize = 13.sp,
                    )
                    else -> m.packs.forEach { pack ->
                        key(pack.id) {
                            PackRow(
                                name = pack.name,
                                meta = "${pack.kind} · ${String.format(Locale.US, "%.1f", pack.sizeBytes / 1_048_576.0)} MB",
                                installed = pack.id in installed,
                                installing = installing == pack.id,
                                busy = installing != null,
                                installedLabel = t.installed,
                                downloadLabel = t.download,
                                installingLabel = t.installing,
                                deleteLabel = t.delete,
                                onInstall = {
                                    if (packBlocked) {
                                        onPaywall()
                                    } else {
                                        scope.launch {
                                            installing = pack.id
                                            try {
                                                withContext(Dispatchers.IO) { manager.install(pack) }
                                                refreshInstalled(m.packs)
                                            } catch (_: Throwable) {
                                                error = t.loadFailed
                                            } finally {
                                                installing = null
                                            }
                                        }
                                    }
                                },
                                onDelete = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { manager.remove(pack) }
                                        refreshInstalled(m.packs)
                                    }
                                },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
        if (picking) {
            OfflinePickScreen(
                initial = picked,
                onCancel = { picking = false },
                onConfirm = {
                    picked = it
                    picking = false
                },
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String? = null, top: Dp = 20.dp) {
    Column(modifier = Modifier.padding(top = top, bottom = 8.dp)) {
        Text(
            title,
            color = Palette.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (subtitle != null) {
            Text(
                subtitle,
                color = Palette.textSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** One downloadable regional pack: routing graph or prebuilt map. */
@Composable
private fun PackRow(
    name: String,
    meta: String,
    installed: Boolean,
    installing: Boolean,
    busy: Boolean,
    installedLabel: String,
    downloadLabel: String,
    installingLabel: String,
    deleteLabel: String,
    onInstall: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RowShape)
            .background(Palette.surface)
            .padding(14.dp),
    ) {
        Text(name, color = Palette.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                meta,
                color = Palette.textSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (installed) {
                Text(installedLabel, color = Palette.accent, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDelete) {
                    Text(deleteLabel, color = Palette.dangerText, fontSize = 13.sp)
                }
            } else {
                Button(
                    enabled = !busy,
                    onClick = onInstall,
                    modifier = Modifier.height(38.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Palette.accent,
                        contentColor = Palette.onAccent,
                        disabledContainerColor = Palette.accent.copy(alpha = 0.18f),
                        disabledContentColor = Palette.textSecondary,
                    ),
                ) {
                    Text(
                        if (installing) installingLabel else downloadLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
