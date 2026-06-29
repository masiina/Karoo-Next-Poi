package karoo.next.poi.on.route.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatExtensionsTest {

    // ── formatDistance (metric) ──

    @Test
    fun `formatDistance metric under 1km shows meters`() {
        assertEquals("500 m", formatDistance(500.0, isMetric = true))
    }

    @Test
    fun `formatDistance metric exactly 999m shows meters`() {
        assertEquals("999 m", formatDistance(999.0, isMetric = true))
    }

    @Test
    fun `formatDistance metric at 1km shows kilometers`() {
        assertEquals("1.0 km", formatDistance(1000.0, isMetric = true))
    }

    @Test
    fun `formatDistance metric over 1km shows kilometers with one decimal`() {
        assertEquals("2.5 km", formatDistance(2500.0, isMetric = true))
    }

    @Test
    fun `formatDistance metric large distance`() {
        assertEquals("42.2 km", formatDistance(42200.0, isMetric = true))
    }

    @Test
    fun `formatDistance metric zero meters`() {
        assertEquals("0 m", formatDistance(0.0, isMetric = true))
    }

    // ── formatDistance (imperial) ──

    @Test
    fun `formatDistance imperial under 1 mile shows feet`() {
        assertEquals("1640 ft", formatDistance(500.0, isMetric = false))
    }

    @Test
    fun `formatDistance imperial at 1 mile shows miles`() {
        val result = formatDistance(1609.344, isMetric = false)
        assertEquals("1.0 mi", result)
    }

    @Test
    fun `formatDistance imperial over 1 mile shows miles with one decimal`() {
        val result = formatDistance(8046.72, isMetric = false) // 5 miles
        assertEquals("5.0 mi", result)
    }

    @Test
    fun `formatDistance imperial zero`() {
        assertEquals("0 ft", formatDistance(0.0, isMetric = false))
    }

    // ── formatEta ──

    @Test
    fun `formatEta null returns dashes`() {
        assertEquals("--:--", formatEta(null))
    }

    @Test
    fun `formatEta under 60 seconds shows less than 1m`() {
        assertEquals("<1m", formatEta(30L))
    }

    @Test
    fun `formatEta exactly 59 seconds shows less than 1m`() {
        assertEquals("<1m", formatEta(59L))
    }

    @Test
    fun `formatEta exactly 60 seconds shows 1m`() {
        assertEquals("1m", formatEta(60L))
    }

    @Test
    fun `formatEta minutes under 1 hour`() {
        assertEquals("7m", formatEta(420L)) // 7 minutes
    }

    @Test
    fun `formatEta 59 minutes`() {
        assertEquals("59m", formatEta(3540L)) // 59 minutes
    }

    @Test
    fun `formatEta exactly 1 hour shows H_MM format`() {
        assertEquals("1:00", formatEta(3600L))
    }

    @Test
    fun `formatEta over 1 hour shows H_MM format`() {
        assertEquals("1:30", formatEta(5400L)) // 1h30m
    }

    @Test
    fun `formatEta multiple hours`() {
        assertEquals("2:15", formatEta(8100L)) // 2h15m
    }

    @Test
    fun `formatEta zero seconds shows less than 1m`() {
        assertEquals("<1m", formatEta(0L))
    }
}
