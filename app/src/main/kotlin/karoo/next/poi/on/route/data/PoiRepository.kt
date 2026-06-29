package karoo.next.poi.on.route.data

import karoo.next.poi.on.route.util.consumerFlow
import karoo.next.poi.on.route.util.streamDataFlow
import com.mapbox.geojson.Point
import com.mapbox.geojson.utils.PolylineUtils
import com.mapbox.turf.TurfConstants
import com.mapbox.turf.TurfMeasurement
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.models.DataType
import io.hammerhead.karooext.models.OnLocationChanged
import io.hammerhead.karooext.models.OnNavigationState
import io.hammerhead.karooext.models.StreamState
import io.hammerhead.karooext.models.Symbol
import io.hammerhead.karooext.models.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.sample

/**
 * Result of combining all data sources: the list of upcoming POI rows
 * and whether the user prefers metric units.
 */
data class PoiListData(
    val rows: List<PoiRow>,
    val isMetric: Boolean,
)

class PoiRepository(
    private val karooSystem: KarooSystemService,
) {

    /**
     * Produces a flow of [PoiListData] by combining live data streams.
     *
     * Strategy:
     * 1. Fetch navigation state + user profile once with [.first()].
     * 2. Decode the route polyline into a list of points.
     * 3. Combine OnLocationChanged + AVERAGE_SPEED as the 2 live streams.
     * 4. For each location update, find the rider's nearest point on the
     *    decoded route polyline and compute cumulative distance along the
     *    route from start to that point = rider's route progress.
     * 5. For each POI: distanceToPoi = poi.distancesAlongRoute - routeProgress.
     *    This gives true route-following distance, not straight-line.
     */
    fun poiListData(): Flow<PoiListData> = flow {
        // Step 1: Get static state once.
        // Wait for an actual NavigatingRoute state — the first emission may be
        // Idle (route not loaded yet), which would give us empty route/POIs.
        val navState = karooSystem.consumerFlow<OnNavigationState>()
            .first { it.state is OnNavigationState.NavigationState.NavigatingRoute }
        val profile = karooSystem.consumerFlow<UserProfile>().first()
        val isMetric = profile.preferredUnit.distance == UserProfile.PreferredUnit.UnitType.METRIC

        // Extract route info
        val navigatingRoute = navState.state as? OnNavigationState.NavigationState.NavigatingRoute
        val routePolyline = navigatingRoute?.routePolyline ?: ""
        val routeDistance = navigatingRoute?.routeDistance ?: 0.0
        val pois = navigatingRoute?.pois ?: emptyList()

        // Step 2: Decode the route polyline into points
        val routePoints = if (routePolyline.isNotEmpty()) {
            PolylineUtils.decode(routePolyline, 5)
        } else {
            emptyList()
        }

        // Precompute cumulative distances along the route for each vertex
        val cumulativeDistances = computeCumulativeDistances(routePoints)
        val decodedRouteLength = cumulativeDistances.lastOrNull() ?: 0.0

        // Scale factor: the decoded polyline is a simplified version of Karoo's
        // internal route. Scale our routeProgress to match Karoo's authoritative
        // distance scale (used by distancesAlongRoute). This corrects the uniform
        // compression component of the offset.
        val scaleFactor = if (decodedRouteLength > 0.0 && routeDistance > 0.0) {
            routeDistance / decodedRouteLength
        } else {
            1.0
        }

        // Step 3: Combine location + distance-to-destination + time-to-destination.
        // DISTANCE_TO_DESTINATION is Karoo's own route-following remaining distance.
        // routeProgress = routeDistance - distanceToDestination uses Karoo's
        // authoritative scale (same as distancesAlongRoute), eliminating offset.
        // TIME_TO_DESTINATION is Karoo's own ETA to route end (accounts for terrain,
        // stops, etc). ETA to POI is proportional: timeToDest * (distToPoi / distToDest).
        // Polyline projection is the fallback when streams aren't streaming.
        val initialLocation = routePoints.firstOrNull()?.let { p ->
            OnLocationChanged(p.latitude(), p.longitude(), null)
        } ?: OnLocationChanged(0.0, 0.0, null)

        combine(
            karooSystem.consumerFlow<OnLocationChanged>()
                .onStart { emit(initialLocation) },
            karooSystem.streamDataFlow(DataType.Type.DISTANCE_TO_DESTINATION)
                .onStart { emit(StreamState.Idle) },
            karooSystem.streamDataFlow(DataType.Type.TIME_TO_DESTINATION)
                .onStart { emit(StreamState.Idle) },
        ) { location, destState, timeState ->
            val riderPos = Point.fromLngLat(location.lng, location.lat)

            // Step 4: Compute route progress and ETA factor.
            // Primary: Karoo's own streams. Fallback: polyline projection.
            val distToDest: Double?
            val timeToDest: Long?

            if (routeDistance > 0.0) {
                distToDest = (destState as? StreamState.Streaming)
                    ?.dataPoint
                    ?.values
                    ?.get(DataType.Field.DISTANCE_TO_DESTINATION) as? Double
                // TIME_TO_DESTINATION is in milliseconds — convert to seconds
                timeToDest = ((timeState as? StreamState.Streaming)
                    ?.dataPoint
                    ?.values
                    ?.get(DataType.Field.TIME_TO_DESTINATION) as? Double)
                    ?.toLong()
                    ?.div(1000)
            } else {
                distToDest = null
                timeToDest = null
            }

            val routeProgress = if (distToDest != null) {
                (routeDistance - distToDest).coerceIn(0.0, routeDistance)
            } else {
                findRouteProgress(riderPos, routePoints, cumulativeDistances) * scaleFactor
            }

            // ETA to POI = timeToDestination * (distanceToPoi / distanceToDestination)
            // Falls back to null when streams aren't available
            val etaToDest = timeToDest
            val distRemaining = distToDest

            // Step 5: Build POI rows using route distance
            val rows = buildPoiRows(pois, routeProgress, etaToDest, distRemaining)
            PoiListData(rows, isMetric)
        }.sample(1000).collect { emit(it) }
    }

    companion object {
        /**
         * Build the list of upcoming POI rows from the current state.
         *
         * Uses [Symbol.POI.distancesAlongRoute] (distance from route start to POI)
         * minus the rider's route progress to compute remaining route distance.
         * ETA is computed proportionally from Karoo's own timeToDestination:
         * etaToPoi = timeToDest * (distanceToPoi / distanceRemaining).
         */
        internal fun buildPoiRows(
            pois: List<Symbol.POI>,
            routeProgress: Double,
            timeToDest: Long?,
            distanceRemaining: Double?,
        ): List<PoiRow> {
            if (pois.isEmpty()) return emptyList()

            val upcoming = pois.mapNotNull { poi ->
                if (poi.distancesAlongRoute.isEmpty()) return@mapNotNull null

                // Find the nearest upcoming occurrence of this POI along the route
                val poiRouteDistance = poi.distancesAlongRoute
                    .filter { it > routeProgress }
                    .minOrNull() ?: return@mapNotNull null

                val distanceToPoi = poiRouteDistance - routeProgress

                // ETA proportional to Karoo's own time-to-destination:
                // etaToPoi = timeToDest * (distanceToPoi / distanceRemaining)
                val etaSeconds = if (timeToDest != null && distanceRemaining != null &&
                    distanceRemaining > 0.0 && distanceToPoi > 0.0
                ) {
                    (timeToDest * distanceToPoi / distanceRemaining).toLong()
                } else {
                    null
                }

                Triple(poi, distanceToPoi, etaSeconds)
            }

            if (upcoming.isEmpty()) return emptyList()

            val minIndex = upcoming.indices.minByOrNull { upcoming[it].second } ?: -1

            return upcoming
                .mapIndexed { index, (poi, distanceToPoi, etaSeconds) ->
                    PoiRow(
                        id = poi.id,
                        name = poi.name ?: "Unnamed POI",
                        type = poi.type,
                        distanceMeters = distanceToPoi,
                        etaSeconds = etaSeconds,
                        isNext = index == minIndex,
                    )
                }
                .sortedBy { it.distanceMeters }
        }

        /**
         * Compute cumulative distances along a list of route points.
         *
         * Returns a list where index i contains the total distance (in meters)
         * from route start to point i. Index 0 is always 0.0.
         */
        internal fun computeCumulativeDistances(points: List<Point>): List<Double> {
            if (points.isEmpty()) return emptyList()
            if (points.size == 1) return listOf(0.0)

            val result = ArrayList<Double>(points.size)
            result.add(0.0)
            var total = 0.0
            for (i in 1 until points.size) {
                total += TurfMeasurement.distance(
                    points[i - 1], points[i], TurfConstants.UNIT_METERS
                )
                result.add(total)
            }
            return result
        }

        /**
         * Find the rider's progress along the route.
         *
         * Projects the rider's position onto the route polyline and returns
         * the cumulative distance from route start to that projected point.
         *
         * Algorithm: for each segment of the polyline, find the closest point
         * on that segment to the rider. Track which segment has the overall
         * closest point, then compute the cumulative distance to that point.
         */
        internal fun findRouteProgress(
            riderPos: Point,
            routePoints: List<Point>,
            cumulativeDistances: List<Double>,
        ): Double {
            if (routePoints.isEmpty() || cumulativeDistances.isEmpty()) return 0.0
            if (routePoints.size == 1) return 0.0

            var minDistance = Double.MAX_VALUE
            var bestProgress = 0.0

            for (i in 0 until routePoints.size - 1) {
                val segStart = routePoints[i]
                val segEnd = routePoints[i + 1]
                val segStartDist = cumulativeDistances[i]
                val segEndDist = cumulativeDistances[i + 1]
                val segLength = segEndDist - segStartDist

                // Find closest point on this segment to the rider
                val (closestPoint, distToSegment) = closestPointOnSegment(riderPos, segStart, segEnd)

                if (distToSegment < minDistance) {
                    minDistance = distToSegment
                    // Compute how far along the segment the closest point is
                    val distFromSegStart = TurfMeasurement.distance(
                        segStart, closestPoint, TurfConstants.UNIT_METERS
                    )
                    // Clamp to segment length to avoid overshoot
                    val clampedDist = distFromSegStart.coerceIn(0.0, segLength)
                    bestProgress = segStartDist + clampedDist
                }
            }

            return bestProgress
        }

        /**
         * Find the closest point on a line segment to a given point.
         *
         * Uses vector projection. Returns the closest point and the distance to it.
         */
        internal fun closestPointOnSegment(point: Point, segStart: Point, segEnd: Point): Pair<Point, Double> {
            val px = point.longitude()
            val py = point.latitude()
            val ax = segStart.longitude()
            val ay = segStart.latitude()
            val bx = segEnd.longitude()
            val by = segEnd.latitude()

            val dx = bx - ax
            val dy = by - ay

            val segmentLengthSq = dx * dx + dy * dy

            if (segmentLengthSq == 0.0) {
                // Segment is a single point
                val dist = TurfMeasurement.distance(point, segStart, TurfConstants.UNIT_METERS)
                return segStart to dist
            }

            // Project point onto segment, clamped to [0, 1]
            var t = ((px - ax) * dx + (py - ay) * dy) / segmentLengthSq
            t = t.coerceIn(0.0, 1.0)

            val closestLng = ax + t * dx
            val closestLat = ay + t * dy
            val closestPoint = Point.fromLngLat(closestLng, closestLat)

            val dist = TurfMeasurement.distance(point, closestPoint, TurfConstants.UNIT_METERS)
            return closestPoint to dist
        }
    }
}
