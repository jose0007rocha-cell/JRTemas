package com.jrocha.hexthemes.theme

import com.jrocha.hexthemes.data.ThemeConfig
import com.jrocha.hexthemes.data.ThemePalette
import com.jrocha.hexthemes.data.ThemeRepository
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Monta o pacote de tema (.zip). Estrutura gerada:
 *
 *   manifest.json            -> identificação, versão do formato, variantes
 *   res/values/colors_light.xml
 *   res/values-night/colors_dark.xml
 *   res/values/shapes.xml    -> raio dos cantos
 *   fonts/<arquivo>          -> fonte opcional (.ttf/.otf)
 *   icons/<arquivo>.png      -> ícones do quick settings (opcionais)
 *   meta/jrtheme.json        -> configuração original (usada para importar/reeditar)
 *
 * ATENÇÃO: o Galaxy Themes só aceita pacotes no formato oficial da Samsung (assinados).
 * A especificação não é pública; os nomes de recursos acima são o ponto único de
 * adaptação (ver [ThemePackager.colorResources]). Valide em aparelho real antes de distribuir.
 */
class ThemePackager(private val repo: ThemeRepository) {

    fun build(cfg: ThemeConfig, out: File, onProgress: (Float, String) -> Unit): File {
        out.parentFile?.mkdirs()
        val assets = repo.assetsDir(cfg.id)
        ZipOutputStream(out.outputStream().buffered()).use { zip ->

            // Etapa 1: manifesto do pacote
            onProgress(0.1f, "Gravando manifesto")
            zip.put("manifest.json", manifest(cfg).toString(2).toByteArray())

            // Etapa 2: cores da variante clara
            onProgress(0.3f, "Gerando variante clara")
            zip.put("res/values/colors_light.xml", colorResources(cfg.light).toByteArray())

            // Etapa 3: cores da variante escura (qualifier -night)
            onProgress(0.45f, "Gerando variante escura")
            zip.put("res/values-night/colors_dark.xml", colorResources(cfg.dark).toByteArray())

            // Etapa 4: formas (cantos arredondados)
            onProgress(0.55f, "Aplicando formas")
            zip.put(
                "res/values/shapes.xml",
                "<resources>\n    <dimen name=\"theme_corner_radius\">${cfg.cornerDp}dp</dimen>\n</resources>\n".toByteArray()
            )

            // Etapa 5: fonte customizada
            onProgress(0.7f, "Incluindo fonte")
            cfg.fontFile?.let { f ->
                val src = File(assets, f)
                if (src.exists()) zip.put("fonts/$f", src.readBytes())
            }

            // Etapa 6: ícones PNG do quick panel
            onProgress(0.85f, "Incluindo ícones")
            cfg.qsIcons.values.forEach { f ->
                val src = File(assets, f)
                if (src.exists()) zip.put("icons/$f", src.readBytes())
            }

            // Etapa 7: metadados para reimportar o tema depois
            onProgress(0.95f, "Gravando metadados")
            zip.put("meta/jrtheme.json", ThemeRepository.toJson(cfg).toString(2).toByteArray())
        }
        onProgress(1f, "Pacote pronto")
        return out
    }

    private fun manifest(cfg: ThemeConfig) = JSONObject()
        .put("formatVersion", 1)
        .put("packageId", "com.jrocha.hexthemes.theme.${cfg.id.take(8)}")
        .put("name", cfg.name)
        .put("variants", listOf("light", "dark"))
        .put("hasFont", cfg.fontFile != null)
        .put("icons", cfg.qsIcons.keys.toList())

    /** Ponto único para mapear nossas cores aos nomes de recurso do Theme Engine. */
    private fun colorResources(p: ThemePalette): String = buildString {
        appendLine("<resources>")
        appendLine("    <color name=\"theme_accent\">${hex(p.accent)}</color>")
        appendLine("    <color name=\"theme_background\">${hex(p.background)}</color>")
        appendLine("    <color name=\"theme_text\">${hex(p.text)}</color>")
        appendLine("    <color name=\"theme_qs_icon\">${hex(p.qsIcon)}</color>")
        appendLine("</resources>")
    }

    private fun hex(c: Int) = String.format("#%08X", c)

    private fun ZipOutputStream.put(name: String, data: ByteArray) {
        putNextEntry(ZipEntry(name)); write(data); closeEntry()
    }
}
