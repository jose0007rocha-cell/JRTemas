package com.jrocha.hexthemes.data

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.zip.ZipInputStream

/** Persistência local dos temas: filesDir/themes/<id>/ (config.json e pasta assets). */
class ThemeRepository(private val ctx: Context) {

    private val root get() = File(ctx.filesDir, "themes").apply { mkdirs() }
    fun dir(id: String) = File(root, id).apply { mkdirs() }
    fun assetsDir(id: String) = File(dir(id), "assets").apply { mkdirs() }

    fun save(cfg: ThemeConfig) {
        File(dir(cfg.id), "config.json").writeText(toJson(cfg).toString())
    }

    fun list(): List<ThemeConfig> =
        root.listFiles()?.mapNotNull { d ->
            val f = File(d, "config.json")
            if (f.exists()) runCatching { fromJson(JSONObject(f.readText())) }.getOrNull() else null
        }?.sortedByDescending { it.createdAt } ?: emptyList()

    fun delete(id: String) { File(root, id).deleteRecursively() }

    /** Copia um arquivo escolhido pelo usuário (SAF) para a pasta de assets do tema. */
    fun copyAsset(id: String, uri: Uri, targetName: String) {
        ctx.contentResolver.openInputStream(uri)?.use { input ->
            File(assetsDir(id), targetName).outputStream().use { input.copyTo(it) }
        } ?: error("Não foi possível abrir o arquivo")
    }

    /**
     * Importa um pacote gerado por este app (.zip). Lê meta/jrtheme.json e os arquivos
     * de fonts/ e icons/. Sempre cria um novo id para não sobrescrever temas existentes.
     */
    fun importPackage(uri: Uri): ThemeConfig {
        val newId = UUID.randomUUID().toString()
        var json: String? = null
        ctx.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                var e = zip.nextEntry
                while (e != null) {
                    val n = e.name
                    when {
                        n == "meta/jrtheme.json" -> json = zip.readBytes().decodeToString()
                        n.startsWith("fonts/") || n.startsWith("icons/") -> {
                            // File(n).name evita path traversal (zip-slip)
                            File(assetsDir(newId), File(n).name).outputStream().use { zip.copyTo(it) }
                        }
                    }
                    e = zip.nextEntry
                }
            }
        } ?: error("Não foi possível abrir o arquivo")
        val cfg = fromJson(JSONObject(json ?: error("Pacote inválido: faltam metadados do tema")))
            .copy(id = newId, createdAt = System.currentTimeMillis())
        save(cfg)
        return cfg
    }

    companion object {
        private fun pal(p: ThemePalette) = JSONObject()
            .put("accent", p.accent).put("background", p.background)
            .put("text", p.text).put("qsIcon", p.qsIcon)

        private fun pal(o: JSONObject) = ThemePalette(
            o.getInt("accent"), o.getInt("background"), o.getInt("text"), o.getInt("qsIcon")
        )

        fun toJson(c: ThemeConfig): JSONObject = JSONObject()
            .put("id", c.id).put("name", c.name).put("presetId", c.presetId)
            .put("light", pal(c.light)).put("dark", pal(c.dark))
            .put("cornerDp", c.cornerDp).put("fontFile", c.fontFile ?: JSONObject.NULL)
            .put("qsIcons", JSONObject(c.qsIcons as Map<*, *>))
            .put("createdAt", c.createdAt)

        fun fromJson(o: JSONObject): ThemeConfig {
            val icons = mutableMapOf<String, String>()
            o.optJSONObject("qsIcons")?.let { j -> j.keys().forEach { k -> icons[k] = j.getString(k) } }
            return ThemeConfig(
                id = o.getString("id"), name = o.getString("name"),
                presetId = o.optString("presetId", "minimal"),
                light = pal(o.getJSONObject("light")), dark = pal(o.getJSONObject("dark")),
                cornerDp = o.optInt("cornerDp", 16),
                fontFile = if (o.isNull("fontFile")) null else o.getString("fontFile"),
                qsIcons = icons, createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }
}
