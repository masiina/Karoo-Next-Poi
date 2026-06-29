package karoo.next.poi.on.route.field

import android.content.Context
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.extension.DataTypeImpl
import io.hammerhead.karooext.internal.ViewEmitter
import io.hammerhead.karooext.models.UpdateGraphicConfig
import io.hammerhead.karooext.models.ViewConfig
import karoo.next.poi.on.route.data.PoiListData
import karoo.next.poi.on.route.data.PoiRepository
import karoo.next.poi.on.route.data.PoiRow
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

class PoiListDataType(
    private val karooSystem: KarooSystemService,
    extension: String,
    private val scrollOffset: StateFlow<Int>,
) : DataTypeImpl(extension, "poi-list") {

    override fun startView(context: Context, config: ViewConfig, emitter: ViewEmitter) {
        emitter.onNext(UpdateGraphicConfig(showHeader = true, formatDataTypeId = null))

        val repository = PoiRepository(karooSystem)
        val renderer = PoiListRenderer(context, config)

        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scope.launch {
            val dataFlow: Flow<Pair<PoiListData, Int>> = if (config.preview) {
                previewFlow()
            } else {
                combine(
                    repository.poiListData(),
                    scrollOffset,
                ) { poiData, offset ->
                    val visibleRows = 4
                    val maxOffset = (poiData.rows.size - visibleRows).coerceAtLeast(0)
                    val clampedOffset = offset.coerceIn(0, maxOffset)
                    poiData to clampedOffset
                }
            }

            // distinctUntilChanged() skips identical renders when stationary
            // (same location, speed, distance). conflate() ensures we only process
            // the latest combined value if render is slow. ViewEmitter.updateView()
            // also rate-limits to ~1Hz internally.
            dataFlow
                .distinctUntilChanged()
                .conflate()
                .collect { (poiData, offset) ->
                    try {
                        val remoteViews = renderer.render(poiData.rows, offset, poiData.isMetric)
                        emitter.updateView(remoteViews)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w("PoiListDataType", "Render failed, will retry", e)
                    }
                }
        }

        emitter.setCancellable {
            scope.cancel()
        }
    }

    private fun previewFlow(): Flow<Pair<PoiListData, Int>> = flow {
        val sampleRows = listOf(
            PoiRow(
                id = "preview-1",
                name = "Coffee Stop",
                type = "coffee",
                distanceMeters = 2500.0,
                etaSeconds = 420,
                isNext = true,
            ),
            PoiRow(
                id = "preview-2",
                name = "Water Fountain",
                type = "water",
                distanceMeters = 7200.0,
                etaSeconds = 1260,
                isNext = false,
            ),
            PoiRow(
                id = "preview-3",
                name = "Scenic Viewpoint",
                type = "viewpoint",
                distanceMeters = 15400.0,
                etaSeconds = 3000,
                isNext = false,
            ),
        )
        emit(PoiListData(sampleRows, isMetric = true) to 0)
    }
}
