package karoo.next.poi.on.route.field

import android.content.Context
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import karoo.next.poi.on.route.data.PoiRow
import karoo.next.poi.on.route.util.formatDistance
import karoo.next.poi.on.route.util.formatEta
import io.hammerhead.karooext.models.ViewConfig

private const val DEFAULT_VISIBLE_ROWS = 4
private val NEXT_POI_PURPLE = Color(0xFF9C27B0)
private val BG_COLOR = Color(0xFF1A1A1A)
private val HEADER_COLOR = Color(0xFFBB86FC)

class PoiListRenderer(
    private val context: Context,
    private val config: ViewConfig,
) {
    // Reuse a single GlanceRemoteViews instance — creating one per render
    // call is wasteful and can cause issues with internal state.
    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private val glance = GlanceRemoteViews()

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    suspend fun render(rows: List<PoiRow>, scrollOffset: Int, isMetric: Boolean): RemoteViews {
        val visibleRows = determineVisibleRows()
        val maxStartIndex = (rows.size - visibleRows).coerceAtLeast(0)
        val startIndex = scrollOffset.coerceIn(0, maxStartIndex)
        val displayedRows = rows.drop(startIndex).take(visibleRows)

        val (_, viewHeightPx) = config.viewSize
        val pxToSp = 0.5f
        val availableHeightPerLine = viewHeightPx / visibleRows
        val rowTextSp = (availableHeightPerLine * pxToSp * 0.8f).coerceIn(8f, 16f)

        val rowSize = rowTextSp.sp

        val result = glance.compose(context, DpSize.Unspecified) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(BG_COLOR))
                    .padding(4.dp),
                horizontalAlignment = config.alignment.glanceHorizontalAlignment(),
            ) {
                if (displayedRows.isEmpty()) {
                    Text(
                        text = "No upcoming POIs",
                        style = TextStyle(
                            color = ColorProvider(Color.LightGray),
                            fontSize = rowSize,
                        ),
                    )
                } else {
                    displayedRows.forEachIndexed { index, row ->
                        val rowBg = if (row.isNext) NEXT_POI_PURPLE else Color.Transparent

                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .background(ColorProvider(rowBg))
                                .padding(vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = row.name,
                                modifier = GlanceModifier.defaultWeight(),
                                style = TextStyle(
                                    color = ColorProvider(Color.White),
                                    fontSize = rowSize,
                                ),
                            )
                            Text(
                                text = formatDistance(row.distanceMeters, isMetric),
                                modifier = GlanceModifier.padding(start = 4.dp),
                                style = TextStyle(
                                    color = ColorProvider(Color.White),
                                    fontSize = rowSize,
                                ),
                            )
                            Text(
                                text = formatEta(row.etaSeconds),
                                modifier = GlanceModifier.padding(start = 8.dp),
                                style = TextStyle(
                                    color = ColorProvider(Color.White),
                                    fontSize = rowSize,
                                ),
                            )
                        }
                    }
                }
            }
        }

        return result.remoteViews
    }

    private fun determineVisibleRows(): Int {
        val (_, rows) = config.gridSize
        return rows.coerceIn(1, DEFAULT_VISIBLE_ROWS)
    }
}

private fun ViewConfig.Alignment.glanceHorizontalAlignment(): Alignment.Horizontal {
    return when (this) {
        ViewConfig.Alignment.LEFT -> Alignment.Start
        ViewConfig.Alignment.CENTER -> Alignment.CenterHorizontally
        ViewConfig.Alignment.RIGHT -> Alignment.End
        else -> Alignment.End
    }
}
