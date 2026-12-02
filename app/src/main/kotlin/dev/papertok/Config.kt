// Kotlin, Xposed/LSPatch module, target: TikTok Android (package names and screen classes unconfirmed)
package dev.papertok

object Config {
    // Package names TikTok ships under. UNCONFIRMED for your APK: verify in jadx (AndroidManifest.xml).
    val TARGETS: Set<String> = setOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
    )

    // TikTok's own settings screen (fully qualified Activity class name). UNSET: find it in jadx, see README.
    // null = unset. While unset the PaperTOK entry is not injected anywhere.
    val SETTINGS_ACTIVITY_CLASS: String? = null

    const val PREFS_NAME = "paper"
    const val KEY_REGION = "region"
    const val KEY_STYLE = "style"
    const val KEY_ACCENT = "accent"
    const val KEY_BURN_IN = "burn_in"
    val DEFAULT_ACCENT: Int = 0xFF496AB8.toInt()
    const val LOG_TAG = "paperTOK"

    // Lowercase ISO 3166-1 alpha-2, the format TelephonyManager returns.
    val REGIONS: List<Pair<String, String>> = listOf(
        "us" to "United States",
        "gb" to "United Kingdom",
        "de" to "Germany",
        "fr" to "France",
        "tr" to "Turkey",
        "kz" to "Kazakhstan",
        "ae" to "United Arab Emirates",
        "jp" to "Japan",
    )

    // Pure: returns a valid region code, or null for "unset" (null never means a real value).
    fun normalize_region(raw: String?): String? {
        val code = raw?.trim()?.lowercase() ?: return null
        return if (REGIONS.any { it.first == code }) code else null
    }
}
