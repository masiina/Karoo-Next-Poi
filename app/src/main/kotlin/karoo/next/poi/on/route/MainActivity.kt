package karoo.next.poi.on.route

import android.app.Activity
import android.os.Bundle

/**
 * Minimal launcher activity so the Karoo System recognizes this app
 * as a launchable extension and lists it in the extensions menu.
 */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // No UI needed — the extension is configured via Karoo's system settings.
        // This activity exists solely for the LAUNCHER intent-filter.
    }
}
