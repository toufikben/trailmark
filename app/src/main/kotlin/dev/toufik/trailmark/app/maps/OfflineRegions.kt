package dev.toufik.trailmark.app.maps

import android.content.Context
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** A downloaded offline area on disk. */
data class SavedRegion(val id: Long, val name: String, val tiles: Long, val bytes: Long)

/**
 * On-device offline areas for the global basemap: the user downloads any place
 * on Earth from the same tile source the online map uses, so nothing needs to
 * be pre-built per country.
 *
 * The light and dark hosted styles share one tile source, so an area is stored
 * once per style but its tiles are cached once. That keeps offline areas usable
 * whichever map theme the user picked.
 */
class OfflineRegions(private val context: Context) {

    private val manager: OfflineManager
        get() = OfflineManager.getInstance(context).also {
            it.setOfflineMapboxTileCountLimit(2_000_000)
        }

    suspend fun list(): List<SavedRegion> = suspendCancellableCoroutine { cont ->
        manager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(regions: Array<OfflineRegion>?) {
                val visible = regions?.filterNot { hidden(it) } ?: emptyList()
                if (visible.isEmpty()) {
                    if (cont.isActive) cont.resume(emptyList())
                    return
                }
                val out = ArrayList<SavedRegion>(visible.size)
                var remaining = visible.size
                visible.forEach { region ->
                    try {
                        region.getStatus(object : OfflineRegion.OfflineRegionStatusCallback {
                            override fun onStatus(status: OfflineRegionStatus?) {
                                out.add(
                                    SavedRegion(
                                        region.id,
                                        nameOf(region),
                                        status?.completedResourceCount ?: 0L,
                                        status?.completedResourceSize ?: 0L,
                                    ),
                                )
                                remaining -= 1
                                if (remaining == 0 && cont.isActive) cont.resume(out)
                            }

                            override fun onError(error: String?) {
                                out.add(SavedRegion(region.id, nameOf(region), 0, 0))
                                remaining -= 1
                                if (remaining == 0 && cont.isActive) cont.resume(out)
                            }
                        })
                    } catch (_: Throwable) {
                        out.add(SavedRegion(region.id, nameOf(region), 0, 0))
                        remaining -= 1
                        if (remaining == 0 && cont.isActive) cont.resume(out)
                    }
                }
            }

            override fun onError(error: String) {
                if (cont.isActive) cont.resume(emptyList())
            }
        })
    }

    /**
     * Downloads [bounds] for [styleUrl]. When [extraStyleUrl] is given the same
     * bounds are registered for the second hosted style too; both styles point
     * at the same tiles, so only the style document is duplicated.
     */
    suspend fun download(
        name: String,
        bounds: LatLngBounds,
        minZoom: Double,
        maxZoom: Double,
        styleUrl: String,
        extraStyleUrl: String? = null,
        onProgress: (Int) -> Unit,
    ) {
        create(name, bounds, minZoom, maxZoom, styleUrl, hidden = false, onProgress = onProgress)
        if (extraStyleUrl != null) {
            try {
                create(name, bounds, minZoom, maxZoom, extraStyleUrl, hidden = true) { }
            } catch (_: Exception) {
                // The area is already downloaded for the primary style; failing
                // to add the second theme must not fail the whole download.
            }
            onProgress(100)
        }
    }

    private suspend fun create(
        name: String,
        bounds: LatLngBounds,
        minZoom: Double,
        maxZoom: Double,
        styleUrl: String,
        hidden: Boolean,
        onProgress: (Int) -> Unit,
    ): Unit = suspendCancellableCoroutine { cont ->
        val definition = OfflineTilePyramidRegionDefinition(
            styleUrl,
            bounds,
            minZoom,
            maxZoom,
            context.resources.displayMetrics.density,
        )
        val metadata = JSONObject()
            .put("name", name)
            .put("hidden", hidden)
            .toString()
            .toByteArray()
        manager.createOfflineRegion(
            definition,
            metadata,
            object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(region: OfflineRegion) {
                    cont.invokeOnCancellation {
                        runCatching {
                            region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                            region.setObserver(null)
                        }
                    }
                    region.setObserver(object : OfflineRegion.OfflineRegionObserver {
                        override fun onStatusChanged(status: OfflineRegionStatus) {
                            val pct = if (status.requiredResourceCount > 0) {
                                (100L * status.completedResourceCount / status.requiredResourceCount).toInt()
                            } else {
                                0
                            }
                            onProgress(pct)
                            if (status.isComplete && cont.isActive) {
                                runCatching { region.setObserver(null) }
                                cont.resume(Unit)
                            }
                        }

                        override fun onError(error: OfflineRegionError) {
                            if (cont.isActive) {
                                runCatching { region.setDownloadState(OfflineRegion.STATE_INACTIVE) }
                                cont.resumeWithException(IllegalStateException(error.message))
                            }
                        }

                        override fun mapboxTileCountLimitExceeded(limit: Long) {
                            if (cont.isActive) {
                                runCatching { region.setDownloadState(OfflineRegion.STATE_INACTIVE) }
                                cont.resumeWithException(
                                    IllegalStateException("tile limit exceeded: $limit"),
                                )
                            }
                        }
                    })
                    region.setDownloadState(OfflineRegion.STATE_ACTIVE)
                }

                override fun onError(error: String) {
                    if (cont.isActive) cont.resumeWithException(IllegalStateException(error))
                }
            },
        )
    }

    /** Deletes the area and the extra theme stored for it under the same name. */
    suspend fun delete(id: Long): Unit = suspendCancellableCoroutine { cont ->
        manager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(regions: Array<OfflineRegion>?) {
                val all = regions ?: emptyArray()
                val target = all.firstOrNull { it.id == id }
                if (target == null) {
                    cont.resume(Unit)
                    return
                }
                val name = nameOf(target)
                // The extra theme is stored under the same name, right after its
                // visible twin, and is hidden. Prefer the next hidden region with
                // that name so areas that share a label keep their own twin.
                val twins = all.filter {
                    it.id != id && nameOf(it) == name && hidden(it)
                }
                val twin = twins.filter { it.id > target.id }.minByOrNull { it.id }
                    ?: twins.minByOrNull { it.id }
                val group = listOfNotNull(target, twin)
                var remaining = group.size
                val done = {
                    remaining -= 1
                    if (remaining == 0 && cont.isActive) cont.resume(Unit)
                }
                group.forEach { region ->
                    try {
                        region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                            override fun onDelete() = done()

                            override fun onError(error: String) = done()
                        })
                    } catch (_: Throwable) {
                        done()
                    }
                }
            }

            override fun onError(error: String) {
                if (cont.isActive) cont.resumeWithException(IllegalStateException(error))
            }
        })
    }

    private fun hidden(region: OfflineRegion): Boolean = runCatching {
        JSONObject(region.metadata.decodeToString()).optBoolean("hidden", false)
    }.getOrDefault(false)

    private fun nameOf(region: OfflineRegion): String = runCatching {
        JSONObject(region.metadata.decodeToString()).optString("name", "?")
    }.getOrDefault("?")
}
