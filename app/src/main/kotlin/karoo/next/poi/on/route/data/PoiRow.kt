package karoo.next.poi.on.route.data

data class PoiRow(
    val id: String,
    val name: String,
    val type: String,
    val distanceMeters: Double,
    val etaSeconds: Long?,
    val isNext: Boolean,
)
