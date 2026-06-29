package karoo.next.poi.on.route

import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.extension.DataTypeImpl
import io.hammerhead.karooext.extension.KarooExtension
import karoo.next.poi.on.route.field.PoiListDataType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private const val EXTENSION_ID = "karoo-next-poi"
private const val EXTENSION_VERSION = "1.0"

class PoiExtension : KarooExtension(EXTENSION_ID, EXTENSION_VERSION) {

    val karooSystem: KarooSystemService by lazy { KarooSystemService(this) }

    private val _scrollOffset = MutableStateFlow(0)
    val scrollOffset: StateFlow<Int> = _scrollOffset

    override val types: List<DataTypeImpl> by lazy {
        listOf(
            PoiListDataType(karooSystem, extension, scrollOffset),
        )
    }

    override fun onCreate() {
        super.onCreate()
        karooSystem.connect { }
    }

    override fun onDestroy() {
        karooSystem.disconnect()
        super.onDestroy()
    }

    override fun onBonusAction(actionId: String) {
        when (actionId) {
            "scroll-up" -> _scrollOffset.value = (_scrollOffset.value - 1).coerceAtLeast(0)
            "scroll-down" -> _scrollOffset.value = _scrollOffset.value + 1
        }
    }
}
