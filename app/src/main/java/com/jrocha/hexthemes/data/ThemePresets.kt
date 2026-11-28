package com.jrocha.hexthemes.data

data class ThemePreset(
    val id: String,
    val label: String,
    val light: ThemePalette,
    val dark: ThemePalette,
    val cornerDp: Int
)

private fun c(hex: Long) = (0xFF000000L or hex).toInt()

/** Presets: cada um define conjunto de cores + raio dos cantos (forma). */
val THEME_PRESETS = listOf(
    ThemePreset(
        "minimal", "Minimal",
        light = ThemePalette(c(0x2D2D2D), c(0xFAFAFA), c(0x1A1A1A), c(0x2D2D2D)),
        dark = ThemePalette(c(0xE0E0E0), c(0x101010), c(0xF2F2F2), c(0xE0E0E0)),
        cornerDp = 8
    ),
    ThemePreset(
        "stock", "Stock Android",
        light = ThemePalette(c(0x1A73E8), c(0xFFFFFF), c(0x202124), c(0x1A73E8)),
        dark = ThemePalette(c(0x8AB4F8), c(0x202124), c(0xE8EAED), c(0x8AB4F8)),
        cornerDp = 24
    ),
    ThemePreset(
        "miui", "Estilo MIUI",
        light = ThemePalette(c(0xFF6900), c(0xF4F4F4), c(0x222222), c(0xFF6900)),
        dark = ThemePalette(c(0xFF8A3D), c(0x0B0B0B), c(0xEDEDED), c(0xFF8A3D)),
        cornerDp = 14
    )
)

fun presetById(id: String) = THEME_PRESETS.firstOrNull { it.id == id } ?: THEME_PRESETS.first()

fun newDraftFromPreset(id: String = "minimal"): ThemeConfig {
    val p = presetById(id)
    return ThemeConfig(presetId = p.id, light = p.light, dark = p.dark, cornerDp = p.cornerDp)
}
