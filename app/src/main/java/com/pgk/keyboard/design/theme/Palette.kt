package com.pgk.keyboard.design.theme

/** Semantic colour tokens (ARGB). Components never hardcode colours. */
data class Palette(
    val background: Int,
    val key: Int,
    val keyAction: Int,
    val keyPressed: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val divider: Int,
    val accent: Int,
    val onAccent: Int,
    val popup: Int,
    val card: Int,
    val page: Int,
    val dark: Boolean,
) {
    companion object {
        private fun c(v: Long) = v.toInt()

        val LIGHT = Palette(
            c(0xFFEFEEEB), c(0xFFFDFDFC), c(0xFFDAD9D5), c(0xFFC6C5C1), c(0xFF171717), c(0xFF6D6D6B),
            c(0xFFD3D2CE), c(0xFF3559E0), c(0xFFFFFFFF), c(0xFFFFFFFF), c(0xFFFFFFFF), c(0xFFF2F2F4), false,
        )
        val DARK = Palette(
            c(0xFF121214), c(0xFF38383C), c(0xFF252529), c(0xFF55555B), c(0xFFF4F4F5), c(0xFF9A9AA0),
            c(0xFF303035), c(0xFF8EA6FF), c(0xFF0B1020), c(0xFF47474D), c(0xFF1C1C1F), c(0xFF000000), true,
        )
        val LIGHT_CONTRAST = LIGHT.copy(
            background = c(0xFFFFFFFF), key = c(0xFFE8E8E8), keyAction = c(0xFFC4C4C4),
            textPrimary = c(0xFF000000), textSecondary = c(0xFF262626), divider = c(0xFF555555), accent = c(0xFF0026B3),
        )
        val DARK_CONTRAST = DARK.copy(
            background = c(0xFF000000), key = c(0xFF2B2B2B), keyAction = c(0xFF161616),
            textPrimary = c(0xFFFFFFFF), textSecondary = c(0xFFE0E0E0), divider = c(0xFF999999), accent = c(0xFFFFE14D),
        )

        fun of(dark: Boolean, highContrast: Boolean): Palette = when {
            dark && highContrast -> DARK_CONTRAST
            dark -> DARK
            highContrast -> LIGHT_CONTRAST
            else -> LIGHT
        }
    }
}
