package karoo.next.poi.on.route.util

import java.util.Locale

private const val METERS_PER_KILOMETER = 1000.0
private const val METERS_PER_MILE = 1609.344
private const val METERS_PER_FOOT = 0.3048
private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3600

fun formatDistance(meters: Double, isMetric: Boolean): String {
    return if (isMetric) {
        if (meters < METERS_PER_KILOMETER) {
            String.format(Locale.getDefault(), "%d m", meters.toInt())
        } else {
            String.format(Locale.getDefault(), "%.1f km", meters / METERS_PER_KILOMETER)
        }
    } else {
        val feet = meters / METERS_PER_FOOT
        if (feet < 5280) {
            String.format(Locale.getDefault(), "%d ft", feet.toInt())
        } else {
            String.format(Locale.getDefault(), "%.1f mi", meters / METERS_PER_MILE)
        }
    }
}

fun formatEta(seconds: Long?): String {
    if (seconds == null) return "--:--"
    return when {
        seconds < SECONDS_PER_MINUTE -> "<1m"
        seconds < SECONDS_PER_HOUR -> {
            val minutes = seconds / SECONDS_PER_MINUTE
            "${minutes}m"
        }
        else -> {
            val hours = seconds / SECONDS_PER_HOUR
            val minutes = (seconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
            String.format(Locale.getDefault(), "%d:%02d", hours, minutes)
        }
    }
}
