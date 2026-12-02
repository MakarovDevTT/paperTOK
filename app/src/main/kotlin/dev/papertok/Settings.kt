// Kotlin, runs inside the TikTok process: settings store and feature registry
package dev.papertok

import android.app.Application
import android.content.Context
import android.content.SharedPreferences

// One row in the PaperTOK screen. ready = false rows are never shown: no fake switches.
class Feature(
    val id: String,
    val title: String,
    val summary: String,
    val kind: Kind,
    val ready: Boolean,
) {
    enum class Kind { TOGGLE, REGION, STYLE, ACCENT }
}

object Registry {
    // Add a Feature here only together with the hook that makes it real.
    // Not started (need TikTok internals, see README): top/bottom/side panel customization, theming of TikTok's own UI.
    val all: List<Feature> = listOf(
        Feature(Config.KEY_REGION, "Region", "Region reported to TikTok by the device APIs", Feature.Kind.REGION, true),
        Feature(Config.KEY_STYLE, "Style", "Look of this screen: paper, liquid glass, Material 3 (TikTok's own panels: not yet)", Feature.Kind.STYLE, true),
        Feature(Config.KEY_ACCENT, "Accent color", "Main color of this screen (TikTok's own UI: not yet)", Feature.Kind.ACCENT, true),
        Feature(Config.KEY_BURN_IN, "Anti burn-in", "Shifts screen content by 2 dp every minute against image retention", Feature.Kind.TOGGLE, true),
    ).filter { it.ready }
}

object Store {
    @Volatile private var app: Application? = null

    private fun application(): Application? {
        app?.let { return it }
        return try {
            val at = Class.forName("android.app.ActivityThread")
            (at.getMethod("currentApplication").invoke(null) as? Application)?.also { app = it }
        } catch (t: Throwable) {
            null
        }
    }

    // null while the Application does not exist yet (very early hook calls): callers pass the original value through.
    private fun prefs(): SharedPreferences? =
        application()?.getSharedPreferences(Config.PREFS_NAME, Context.MODE_PRIVATE)

    fun get_string(key: String): String? = prefs()?.getString(key, null)

    fun set_string(key: String, value: String?) {
        val p = prefs() ?: return
        p.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
    }

    fun get_int(key: String, default: Int): Int = prefs()?.getInt(key, default) ?: default

    fun set_int(key: String, value: Int) {
        prefs()?.edit()?.putInt(key, value)?.apply()
    }

    fun region(): String? = Config.normalize_region(get_string(Config.KEY_REGION))

    fun set_region(code: String?) = set_string(Config.KEY_REGION, code)

    fun toggle(id: String): Boolean = prefs()?.getBoolean("toggle_$id", false) ?: false

    fun set_toggle(id: String, on: Boolean) {
        prefs()?.edit()?.putBoolean("toggle_$id", on)?.apply()
    }
}
