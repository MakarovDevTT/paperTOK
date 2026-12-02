// Kotlin: PaperTOK screen styles and colors. Pure helpers (blend, parse_accent) need no Android runtime.
package dev.papertok

enum class PaperStyle(val id: String, val label: String) {
    PAPER("paper", "Paper (classic)"),
    GLASS("glass", "Liquid glass"),
    M3("m3", "Material 3");

    companion object {
        fun from_id(id: String?): PaperStyle = values().firstOrNull { it.id == id } ?: PAPER
    }
}

class Palette(
    val style: PaperStyle,
    val ink: Int,
    val ink_soft: Int,
    val card_fill: Int,
    val card_stroke: Int,
    val window_fill: Int,
    val corner_dp: Int,
    val card_elevation_dp: Int,
    val accent: Int,
)

object Theme {
    val ACCENT_PRESETS: List<Pair<String, Int>> = listOf(
        "Paper blue" to 0xFF496AB8.toInt(),
        "Coral" to 0xFFE5484D.toInt(),
        "Mint" to 0xFF2BB673.toInt(),
        "Amber" to 0xFFF5A524.toInt(),
        "Violet" to 0xFF7C5CFF.toInt(),
    )

    fun style(): PaperStyle = PaperStyle.from_id(Store.get_string(Config.KEY_STYLE))

    fun accent(): Int = Store.get_int(Config.KEY_ACCENT, Config.DEFAULT_ACCENT)

    // Pure: linear RGB mix of base toward over by t (0..1), opaque result.
    fun blend(base: Int, over: Int, t: Float): Int {
        fun ch(shift: Int): Int {
            val a = (base shr shift) and 0xFF
            val b = (over shr shift) and 0xFF
            return (a + (b - a) * t).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    fun with_alpha(color: Int, alpha: Int): Int = (alpha.coerceIn(0, 255) shl 24) or (color and 0xFFFFFF)

    // Pure: "#RRGGBB" or "RRGGBB" -> opaque ARGB, otherwise null.
    fun parse_accent(raw: String): Int? {
        val hex = raw.trim().removePrefix("#")
        if (!Regex("^[0-9a-fA-F]{6}$").matches(hex)) return null
        return (0xFF shl 24) or hex.toInt(16)
    }

    fun palette(): Palette {
        val accent = accent()
        val white = 0xFFFFFFFF.toInt()
        return when (style()) {
            PaperStyle.PAPER -> Palette(
                PaperStyle.PAPER,
                ink = 0xFF1F2430.toInt(), ink_soft = 0xFF5B6270.toInt(),
                card_fill = white, card_stroke = 0x22000000,
                window_fill = 0xFFF4F1E8.toInt(), corner_dp = 16, card_elevation_dp = 2, accent = accent,
            )
            PaperStyle.GLASS -> Palette(
                PaperStyle.GLASS,
                ink = white, ink_soft = 0xCCFFFFFF.toInt(),
                card_fill = 0x33FFFFFF, card_stroke = 0x66FFFFFF,
                window_fill = with_alpha(blend(0xFF101018.toInt(), accent, 0.25f), 0x99),
                corner_dp = 28, card_elevation_dp = 0, accent = accent,
            )
            PaperStyle.M3 -> Palette(
                PaperStyle.M3,
                ink = 0xFF1D1B20.toInt(), ink_soft = 0xFF49454F.toInt(),
                card_fill = blend(white, accent, 0.14f), card_stroke = 0,
                window_fill = blend(white, accent, 0.05f), corner_dp = 28, card_elevation_dp = 0, accent = accent,
            )
        }
    }
}
