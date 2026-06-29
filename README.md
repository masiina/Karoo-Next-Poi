# Next POI on route

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)

A Karoo bicycle computer extension that shows upcoming POIs (Points of Interest) on the active route directly in the RideView custom field. Displays POI name, route-following distance, and estimated time of arrival.

## Features

- **Route-following distance** — uses Karoo's own `DISTANCE_TO_DESTINATION` stream for accurate route progress, not straight-line GPS distance
- **ETA from Karoo's own calculation** — proportional ETA derived from Karoo's `TIME_TO_DESTINATION` stream, accounting for terrain and riding conditions
- **Scrollable list** — scroll up/down via bonus actions mapped to controller buttons
- **Passed POIs drop off** — only upcoming POIs are shown
- **Next POI highlighted** — the nearest upcoming POI is highlighted in purple
- **Adaptive font sizing** — text size computed from field pixel dimensions, works in any grid cell size
- **Metric and imperial units** — respects user's Karoo unit preference

## Screenshots

<!-- Add screenshots of the field in action on Karoo here -->
<!-- Example: ![Route POIs field on Karoo](screenshots/field-on-route.png) -->

_Screenshots coming soon_

## Installation

### Prerequisites

- Karoo bicycle computer (Karoo 2 or Karoo 3)
- Route with POIs loaded and navigation started

### Build from source

```bash
# Clone the repository
git clone https://github.com/masiina/Karoo-Next-Poi.git
cd Karoo-Next-Poi

# Build the debug APK
./gradlew assembleDebug
```

The APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

### Sideload to Karoo

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

### Setup

1. On the Karoo, go to **Settings > Extensions** and enable "Next POI on route"
2. Add the "Route POIs" field to a ride page via the ride profile editor
3. Map the "POI list up" and "POI list down" bonus actions to controller buttons (optional, for scrolling)
4. Start a ride with a route that has POIs

## How it works

### Data sources

The extension combines three live data streams from the Karoo SDK:

| Stream | Purpose |
|--------|---------|
| `OnLocationChanged` | Rider position (fallback for route progress) |
| `DISTANCE_TO_DESTINATION` | Karoo's own route-following remaining distance (primary) |
| `TIME_TO_DESTINATION` | Karoo's own ETA to route end (for proportional POI ETA) |

Static state (navigation state, user profile) is fetched once with `.first()` when the field starts.

### Route progress

```
routeProgress = routeDistance - distanceToDestination
```

This uses Karoo's authoritative route distance scale, matching the scale used by `Symbol.POI.distancesAlongRoute`. The decoded route polyline projection is used as a fallback when the `DISTANCE_TO_DESTINATION` stream isn't available.

### Distance to POI

```
distanceToPoi = poi.distancesAlongRoute - routeProgress
```

POIs that have been passed (`distancesAlongRoute < routeProgress`) are filtered out.

### ETA to POI

```
etaToPoi = timeToDestination * (distanceToPoi / distanceToDestination)
```

Proportional ETA derived from Karoo's own time-to-destination calculation, which accounts for terrain, stops, and current riding conditions.

### Rendering

The field is rendered using Glance RemoteViews (`GlanceRemoteViews.compose()`). Font size is computed dynamically from the field's pixel height — see [docs/FONT_SPECIFICATION.md](docs/FONT_SPECIFICATION.md) for details.

## Architecture

```
app/src/main/kotlin/karoo/next/poi/on/route/
├── PoiExtension.kt          # KarooExtension service, bonus action handling
├── MainActivity.kt          # Launcher activity (required for extension menu visibility)
├── data/
│   ├── PoiRow.kt            # Data model for a displayed POI row
│   └── PoiRepository.kt     # Core logic: streams, route progress, POI distance/ETA
├── field/
│   ├── PoiListDataType.kt   # DataTypeImpl, combines repository + scroll offset
│   └── PoiListRenderer.kt   # Glance RemoteViews rendering
└── util/
    ├── FlowExtensions.kt   # streamDataFlow/consumerFlow with DROP_OLDEST buffer
    └── FormatExtensions.kt # Distance and ETA formatting
```

## Tech stack

- **Kotlin** + **Coroutines** (flow-based reactive streams)
- **karoo-ext SDK** 1.1.9 (Hammerhead Karoo extension SDK)
- **AndroidX Glance** 1.1.0 (RemoteViews rendering)
- **Mapbox Turf** 5.8.0 (geo calculations for fallback route projection)
- **JUnit 4** (unit tests for route math and formatting)

## Testing

```bash
./gradlew test
```

Unit tests cover:
- Route cumulative distance computation
- Route progress projection (closest point on segment)
- POI row building (filtering, distance, ETA, sorting, highlighting)
- Distance and ETA formatting (metric and imperial)

## License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.

## Acknowledgements

- [Hammerhead Nav](https://github.com/hammerheadnav) for the [karoo-ext](https://github.com/hammerheadnav/karoo-ext) SDK
- [Mapbox](https://github.com/mapbox/mapbox-java) for the Turf geo library
