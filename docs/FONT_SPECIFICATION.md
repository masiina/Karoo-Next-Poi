# Karoo Custom Field Font Specification

Font sizing and styling for graphical RideView custom fields using Glance RemoteViews (karoo-ext SDK).

## Font Size Calculation

Karoo custom fields have varying pixel sizes depending on the ride page layout. Font size must be computed dynamically from the field's pixel dimensions — **do not use `config.textSize`** (it's for single large numeric values, not lists).

### Formula

```kotlin
val (_, viewHeightPx) = config.viewSize
val pxToSp = 0.5f  // approximate px→sp conversion at xhdpi density
val availableHeightPerLine = viewHeightPx / visibleRows
val rowTextSp = (availableHeightPerLine * pxToSp * 0.8f).coerceIn(8f, 16f)
val rowSize = rowTextSp.sp
```

### Parameters

| Parameter | Value | Description |
|-----------|-------|-------------|
| `viewHeightPx` | from `config.viewSize` | Field cell height in pixels |
| `visibleRows` | `config.gridSize.rows.coerceIn(1, 4)` | Number of rows the field can display |
| `pxToSp` | `0.5` | Approximate px→sp conversion at xhdpi density |
| Fill factor | `0.8` | Use 80% of available line height (leaves room for padding) |
| Min size | `8sp` | Minimum readable font size |
| Max size | `16sp` | Maximum font size for list rows |

### Example

For a field with `viewHeightPx = 200` and `visibleRows = 4`:
```
availableHeightPerLine = 200 / 4 = 50px
rowTextSp = 50 * 0.5 * 0.8 = 20sp → clamped to 16sp
```

For a smaller field with `viewHeightPx = 120` and `visibleRows = 4`:
```
availableHeightPerLine = 120 / 4 = 30px
rowTextSp = 30 * 0.5 * 0.8 = 12sp
```

## Text Style

All text uses plain `TextStyle` — no font weight, no italic.

```kotlin
TextStyle(
    color = ColorProvider(Color.White),
    fontSize = rowSize,
)
```

### Glance Imports

```kotlin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
```

> **Important**: Use `androidx.compose.ui.graphics.Color`, NOT `androidx.glance.color.Color`.

## Colors

| Element | Color | Hex |
|---------|-------|-----|
| Row text (name, distance, ETA) | White | `#FFFFFF` |
| Empty state text ("No upcoming POIs") | LightGray | `#CCCCCC` |
| Next/highlighted row background | Purple | `#9C27B0` |
| Field background | Dark | `#1A1A1A` |
| Header text (if used) | Light Purple | `#BB86FC` |

```kotlin
private val NEXT_POI_PURPLE = Color(0xFF9C27B0)
private val BG_COLOR = Color(0xFF1A1A1A)
private val HEADER_COLOR = Color(0xFFBB86FC)
```

## Layout

### Row Structure

Each row is a horizontal `Row` with three text elements:

```kotlin
Row(
    modifier = GlanceModifier
        .fillMaxWidth()
        .background(ColorProvider(rowBg))
        .padding(vertical = 1.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        text = row.name,
        modifier = GlanceModifier.defaultWeight(),  // takes remaining space
        style = TextStyle(color = ColorProvider(Color.White), fontSize = rowSize),
    )
    Text(
        text = formatDistance(row.distanceMeters, isMetric),
        modifier = GlanceModifier.padding(start = 4.dp),
        style = TextStyle(color = ColorProvider(Color.White), fontSize = rowSize),
    )
    Text(
        text = formatEta(row.etaSeconds),
        modifier = GlanceModifier.padding(start = 8.dp),
        style = TextStyle(color = ColorProvider(Color.White), fontSize = rowSize),
    )
}
```

### Column Container

```kotlin
Column(
    modifier = GlanceModifier
        .fillMaxSize()
        .background(ColorProvider(BG_COLOR))
        .padding(4.dp),
    horizontalAlignment = config.alignment.glanceHorizontalAlignment(),
)
```

### Alignment Helper

```kotlin
private fun ViewConfig.Alignment.glanceHorizontalAlignment(): Alignment.Horizontal {
    return when (this) {
        ViewConfig.Alignment.LEFT -> Alignment.Start
        ViewConfig.Alignment.CENTER -> Alignment.CenterHorizontally
        ViewConfig.Alignment.RIGHT -> Alignment.End
        else -> Alignment.End
    }
}
```

## GlanceRemoteViews

Reuse a single `GlanceRemoteViews` instance — do **not** create one per render call:

```kotlin
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
private val glance = GlanceRemoteViews()

@OptIn(ExperimentalGlanceRemoteViewsApi::class)
suspend fun render(...): RemoteViews {
    val result = glance.compose(context, DpSize.Unspecified) {
        // Column + Row content here
    }
    return result.remoteViews
}
```

## Key Gotchas

1. **`config.textSize`** is for single large numeric values (like speed or heart rate). For list/multi-row fields, compute font size from `config.viewSize` pixels.
2. **`config.viewSize`** returns `Pair<Int, Int>` (widthPx, heightPx).
3. **`config.gridSize`** returns `Pair<Int, Int>` (columns, rows) — use rows to determine how many items fit.
4. **`GlanceRemoteViews`** must be a class field, not per-render — creating one per call causes internal state issues.
5. **`defaultWeight()`** (not `weight()`) is the correct modifier for distributing horizontal space in Glance.
6. **`DpSize.Unspecified`** lets Glance use the RemoteViews layout dimensions.
7. **`ViewEmitter.updateView()`** is internally rate-limited to ~1Hz — no need to throttle rendering yourself.
