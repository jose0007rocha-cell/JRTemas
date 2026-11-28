package com.jrocha.hexthemes.data

import java.util.UUID

/** Paleta de uma variante (clara ou escura). Cores em ARGB (Int). */
data class ThemePalette(
    val accent: Int,       // cor de destaque
    val background: Int,   // fundo
    val text: Int,         // texto
    val qsIcon: Int        // ícones do quick panel
)

/**
 * Configuração completa de um tema. Os arquivos escolhidos pelo usuário (fonte e ícones)
 * ficam em filesDir/themes/<id>/assets/ e aqui guardamos só o nome do arquivo.
 */
data class ThemeConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Meu tema",
    val presetId: String = "minimal",
    val light: ThemePalette,
    val dark: ThemePalette,
    val cornerDp: Int = 16,
    val fontFile: String? = null,
    val qsIcons: Map<String, String> = emptyMap(),   // chave do ícone -> nome do PNG
    val createdAt: Long = System.currentTimeMillis()
)

/** Ícones do quick settings que o usuário pode substituir. */
val QS_ICON_KEYS = listOf(
    "wifi" to "Wi-Fi",
    "bluetooth" to "Bluetooth",
    "flashlight" to "Lanterna",
    "airplane" to "Modo avião",
    "rotate" to "Rotação",
    "dnd" to "Não perturbe"
)
