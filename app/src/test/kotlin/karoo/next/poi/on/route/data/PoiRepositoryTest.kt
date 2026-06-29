package karoo.next.poi.on.route.data

import com.mapbox.geojson.Point
import io.hammerhead.karooext.models.Symbol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PoiRepositoryTest {

    // ── Test helpers ──

    private fun poi(
        id: String,
        name: String? = null,
        distancesAlongRoute: List<Double> = emptyList(),
        type: String = Symbol.POI.Types.GENERIC,
    ) = Symbol.POI(
        id = id,
        lat = 0.0,
        lng = 0.0,
        type = type,
        name = name,
        distancesAlongRoute = distancesAlongRoute,
    )

    // ── computeCumulativeDistances ──

    @Test
    fun `computeCumulativeDistances empty list returns empty`() {
        assertTrue(PoiRepository.computeCumulativeDistances(emptyList()).isEmpty())
    }

    @Test
    fun `computeCumulativeDistances single point returns zero`() {
        val points = listOf(Point.fromLngLat(0.0, 0.0))
        val result = PoiRepository.computeCumulativeDistances(points)
        assertEquals(1, result.size)
        assertEquals(0.0, result[0], 0.01)
    }

    @Test
    fun `computeCumulativeDistances two points returns correct distance`() {
        val points = listOf(
            Point.fromLngLat(0.0, 0.0),
            Point.fromLngLat(0.0, 0.009), // ~1km north
        )
        val result = PoiRepository.computeCumulativeDistances(points)
        assertEquals(2, result.size)
        assertEquals(0.0, result[0], 0.01)
        assertEquals(1000.0, result[1], 100.0)
    }

    @Test
    fun `computeCumulativeDistances three points accumulates`() {
        val points = listOf(
            Point.fromLngLat(0.0, 0.0),
            Point.fromLngLat(0.0, 0.009), // ~1km
            Point.fromLngLat(0.0, 0.018), // ~2km
        )
        val result = PoiRepository.computeCumulativeDistances(points)
        assertEquals(3, result.size)
        assertEquals(0.0, result[0], 0.01)
        assertEquals(1000.0, result[1], 100.0)
        assertEquals(2000.0, result[2], 200.0)
    }

    // ── closestPointOnSegment ──

    @Test
    fun `closestPointOnSegment point at start returns start`() {
        val segStart = Point.fromLngLat(0.0, 0.0)
        val segEnd = Point.fromLngLat(0.0, 0.009)
        val point = Point.fromLngLat(0.0, 0.0)
        val (closest, dist) = PoiRepository.closestPointOnSegment(point, segStart, segEnd)
        assertEquals(0.0, dist, 1.0)
    }

    @Test
    fun `closestPointOnSegment point at end returns end`() {
        val segStart = Point.fromLngLat(0.0, 0.0)
        val segEnd = Point.fromLngLat(0.0, 0.009)
        val point = Point.fromLngLat(0.0, 0.009)
        val (closest, dist) = PoiRepository.closestPointOnSegment(point, segStart, segEnd)
        assertEquals(0.0, dist, 1.0)
    }

    @Test
    fun `closestPointOnSegment point off to side returns perpendicular projection`() {
        val segStart = Point.fromLngLat(0.0, 0.0)
        val segEnd = Point.fromLngLat(0.0, 0.009) // ~1km north
        val point = Point.fromLngLat(0.009, 0.0045) // east of midpoint
        val (closest, dist) = PoiRepository.closestPointOnSegment(point, segStart, segEnd)
        // Closest point should be at midpoint of segment
        assertEquals(0.0045, closest.latitude(), 0.001)
        assertEquals(0.0, closest.longitude(), 0.001)
        // Distance should be ~500m (half of 0.009 degrees longitude at this latitude)
        assertTrue("dist should be > 300m, was $dist", dist > 300.0)
    }

    @Test
    fun `closestPointOnSegment point beyond start clamps to start`() {
        val segStart = Point.fromLngLat(0.0, 0.005)
        val segEnd = Point.fromLngLat(0.0, 0.009)
        val point = Point.fromLngLat(0.0, 0.0) // south of start
        val (closest, dist) = PoiRepository.closestPointOnSegment(point, segStart, segEnd)
        assertEquals(segStart.latitude(), closest.latitude(), 0.001)
    }

    @Test
    fun `closestPointOnSegment point beyond end clamps to end`() {
        val segStart = Point.fromLngLat(0.0, 0.0)
        val segEnd = Point.fromLngLat(0.0, 0.005)
        val point = Point.fromLngLat(0.0, 0.009) // north of end
        val (closest, dist) = PoiRepository.closestPointOnSegment(point, segStart, segEnd)
        assertEquals(segEnd.latitude(), closest.latitude(), 0.001)
    }

    // ── findRouteProgress ──

    @Test
    fun `findRouteProgress empty route returns zero`() {
        val riderPos = Point.fromLngLat(0.0, 0.0)
        assertEquals(0.0, PoiRepository.findRouteProgress(riderPos, emptyList(), emptyList()), 0.01)
    }

    @Test
    fun `findRouteProgress single point route returns zero`() {
        val points = listOf(Point.fromLngLat(0.0, 0.0))
        val cumDists = listOf(0.0)
        val riderPos = Point.fromLngLat(0.0, 0.0)
        assertEquals(0.0, PoiRepository.findRouteProgress(riderPos, points, cumDists), 0.01)
    }

    @Test
    fun `findRouteProgress rider at start returns near zero`() {
        val points = listOf(
            Point.fromLngLat(0.0, 0.0),
            Point.fromLngLat(0.0, 0.009),
            Point.fromLngLat(0.0, 0.018),
        )
        val cumDists = PoiRepository.computeCumulativeDistances(points)
        val riderPos = Point.fromLngLat(0.0, 0.0)
        val progress = PoiRepository.findRouteProgress(riderPos, points, cumDists)
        assertEquals(0.0, progress, 50.0)
    }

    @Test
    fun `findRouteProgress rider at midpoint returns half distance`() {
        val points = listOf(
            Point.fromLngLat(0.0, 0.0),
            Point.fromLngLat(0.0, 0.009),
            Point.fromLngLat(0.0, 0.018),
        )
        val cumDists = PoiRepository.computeCumulativeDistances(points)
        val riderPos = Point.fromLngLat(0.0, 0.009) // at midpoint
        val progress = PoiRepository.findRouteProgress(riderPos, points, cumDists)
        assertEquals(1000.0, progress, 100.0)
    }

    @Test
    fun `findRouteProgress rider at end returns full distance`() {
        val points = listOf(
            Point.fromLngLat(0.0, 0.0),
            Point.fromLngLat(0.0, 0.009),
            Point.fromLngLat(0.0, 0.018),
        )
        val cumDists = PoiRepository.computeCumulativeDistances(points)
        val riderPos = Point.fromLngLat(0.0, 0.018) // at end
        val progress = PoiRepository.findRouteProgress(riderPos, points, cumDists)
        assertEquals(2000.0, progress, 100.0)
    }

    @Test
    fun `findRouteProgress rider off route projects to nearest segment`() {
        val points = listOf(
            Point.fromLngLat(0.0, 0.0),
            Point.fromLngLat(0.0, 0.018), // straight north 2km
        )
        val cumDists = PoiRepository.computeCumulativeDistances(points)
        // Rider is slightly east of the midpoint
        val riderPos = Point.fromLngLat(0.001, 0.009)
        val progress = PoiRepository.findRouteProgress(riderPos, points, cumDists)
        // Should project to ~1km along the route
        assertEquals(1000.0, progress, 200.0)
    }

    // ── buildPoiRows ──

    @Test
    fun `buildPoiRows returns empty when no POIs`() {
        val result = PoiRepository.buildPoiRows(emptyList(), 0.0, null, null)
        assertTrue(result.isEmpty())
    }

    @Test
    fun `buildPoiRows returns empty when all POIs have been passed`() {
        val pois = listOf(
            poi("p1", name = "Coffee", distancesAlongRoute = listOf(3000.0)),
            poi("p2", name = "Water", distancesAlongRoute = listOf(5000.0)),
        )
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 6000.0, timeToDest = 3600L, distanceRemaining = 10000.0)
        assertTrue(result.isEmpty())
    }

    @Test
    fun `buildPoiRows filters to upcoming POIs only`() {
        val pois = listOf(
            poi("passed", name = "Passed POI", distancesAlongRoute = listOf(2000.0)),
            poi("upcoming1", name = "Coffee Stop", distancesAlongRoute = listOf(10000.0)),
            poi("upcoming2", name = "Water", distancesAlongRoute = listOf(20000.0)),
        )
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 5000.0, timeToDest = 3600L, distanceRemaining = 10000.0)

        assertEquals(2, result.size)
        assertEquals("Coffee Stop", result[0].name)
        assertEquals("Water", result[1].name)
    }

    @Test
    fun `buildPoiRows computes correct remaining route distance`() {
        val pois = listOf(
            poi("p1", name = "POI 1", distancesAlongRoute = listOf(10000.0)),
        )
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 3000.0, timeToDest = 3600L, distanceRemaining = 10000.0)

        assertEquals(1, result.size)
        assertEquals(7000.0, result[0].distanceMeters, 0.01)
    }

    @Test
    fun `buildPoiRows computes ETA proportionally from timeToDestination`() {
        val pois = listOf(
            poi("p1", name = "POI 1", distancesAlongRoute = listOf(10000.0)),
        )
        // distanceToPoi = 7000m, distanceRemaining = 10000m, timeToDest = 2000s
        // etaToPoi = 2000 * 7000 / 10000 = 1400 seconds
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 3000.0, timeToDest = 2000L, distanceRemaining = 10000.0)
        assertEquals(1, result.size)
        assertEquals(1400L, result[0].etaSeconds)
    }

    @Test
    fun `buildPoiRows returns null ETA when timeToDest is null`() {
        val pois = listOf(
            poi("p1", name = "POI 1", distancesAlongRoute = listOf(10000.0)),
        )
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 3000.0, timeToDest = null, distanceRemaining = null)
        assertEquals(1, result.size)
        assertNull(result[0].etaSeconds)
    }

    @Test
    fun `buildPoiRows returns null ETA when distanceRemaining is zero`() {
        val pois = listOf(
            poi("p1", name = "POI 1", distancesAlongRoute = listOf(10000.0)),
        )
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 3000.0, timeToDest = 2000L, distanceRemaining = 0.0)
        assertEquals(1, result.size)
        assertNull(result[0].etaSeconds)
    }

    @Test
    fun `buildPoiRows marks nearest upcoming POI as isNext`() {
        val pois = listOf(
            poi("p3", name = "Far", distancesAlongRoute = listOf(20000.0)),
            poi("p2", name = "Near", distancesAlongRoute = listOf(10000.0)),
            poi("p1", name = "Passed", distancesAlongRoute = listOf(2000.0)),
        )
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 5000.0, timeToDest = 3600L, distanceRemaining = 10000.0)

        assertEquals(2, result.size)
        assertTrue(result[0].isNext)
        assertFalse(result[1].isNext)
        assertEquals("Near", result[0].name)
    }

    @Test
    fun `buildPoiRows sorts by distance ascending`() {
        val pois = listOf(
            poi("p3", name = "Farthest", distancesAlongRoute = listOf(30000.0)),
            poi("p1", name = "Nearest", distancesAlongRoute = listOf(8000.0)),
            poi("p2", name = "Middle", distancesAlongRoute = listOf(15000.0)),
        )
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 5000.0, timeToDest = 3600L, distanceRemaining = 10000.0)

        assertEquals(3, result.size)
        assertEquals("Nearest", result[0].name)
        assertEquals("Middle", result[1].name)
        assertEquals("Farthest", result[2].name)
    }

    @Test
    fun `buildPoiRows uses Unnamed POI when name is null`() {
        val pois = listOf(
            poi("p1", name = null, distancesAlongRoute = listOf(10000.0)),
        )
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 5000.0, timeToDest = 3600L, distanceRemaining = 10000.0)

        assertEquals(1, result.size)
        assertEquals("Unnamed POI", result[0].name)
    }

    @Test
    fun `buildPoiRows handles POI with multiple distancesAlongRoute on loop route`() {
        val pois = listOf(
            poi("p1", name = "Loop POI", distancesAlongRoute = listOf(8000.0, 28000.0)),
        )
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 5000.0, timeToDest = 3600L, distanceRemaining = 10000.0)

        assertEquals(1, result.size)
        assertEquals(3000.0, result[0].distanceMeters, 0.01)
    }

    @Test
    fun `buildPoiRows handles POI with multiple distancesAlongRoute after first pass`() {
        val pois = listOf(
            poi("p1", name = "Loop POI", distancesAlongRoute = listOf(8000.0, 28000.0)),
        )
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 10000.0, timeToDest = 3600L, distanceRemaining = 10000.0)

        assertEquals(1, result.size)
        assertEquals(18000.0, result[0].distanceMeters, 0.01)
    }

    @Test
    fun `buildPoiRows skips POIs without distancesAlongRoute`() {
        val pois = listOf(
            poi("p1", name = "No distance", distancesAlongRoute = emptyList()),
            poi("p2", name = "Has distance", distancesAlongRoute = listOf(10000.0)),
        )
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 5000.0, timeToDest = 3600L, distanceRemaining = 10000.0)

        assertEquals(1, result.size)
        assertEquals("Has distance", result[0].name)
    }

    @Test
    fun `buildPoiRows preserves POI type`() {
        val pois = listOf(
            poi("p1", name = "Coffee", distancesAlongRoute = listOf(10000.0), type = Symbol.POI.Types.COFFEE),
        )
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 5000.0, timeToDest = 3600L, distanceRemaining = 10000.0)

        assertEquals(1, result.size)
        assertEquals(Symbol.POI.Types.COFFEE, result[0].type)
    }

    @Test
    fun `buildPoiRows with zero route progress shows full route distance to POI`() {
        val pois = listOf(
            poi("p1", name = "POI 1", distancesAlongRoute = listOf(10000.0)),
        )
        val result = PoiRepository.buildPoiRows(pois, routeProgress = 0.0, timeToDest = 3600L, distanceRemaining = 10000.0)

        assertEquals(1, result.size)
        assertEquals(10000.0, result[0].distanceMeters, 0.01)
    }
}
