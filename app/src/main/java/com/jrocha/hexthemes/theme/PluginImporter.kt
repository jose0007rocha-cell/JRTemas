package com.jrocha.hexthemes.theme

import android.content.Context
import android.content.pm.ApplicationInfo
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

/**
 * Item de um pacote (PNG ou fonte). Só guardamos o NOME da entrada; o arquivo é extraído
 * sob demanda em [file], assim pacotes com milhares de PNGs não estouram cache nem memória.
 */
data class PackItem(val name: String, val entry: String, val zip: File, val cacheDir: File) {
    fun file(): File {
        val out = File(cacheDir, "${entry.hashCode().toUInt()}_$name")
        if (!out.exists()) {
            ZipFile(zip).use { z ->
                val e = z.getEntry(entry) ?: error("Entrada não encontrada no pacote")
                z.getInputStream(e).use { i -> out.outputStream().use { i.copyTo(it) } }
            }
        }
        return out
    }
}

data class PluginPack(val label: String, val icons: List<PackItem>, val fonts: List<PackItem>)
data class InstalledPlugin(val label: String, val pkg: String, val apkPath: String)

/**
 * Lê plugins do Hex Installer e pacotes de ícones (.apk, .zip, .scth) como ZIP, listando PNGs e fontes.
 * Nada do pacote é instalado ou executado. Cores (resources.arsc) NÃO são lidas, e pacotes
 * protegidos/criptografados não têm PNGs legíveis.
 */
class PluginImporter(private val ctx: Context) {

    /** Palavras-chave (no nome do arquivo) para casar com os ícones do quick settings. */
    private val keywords = mapOf(
        "wifi" to listOf("wifi", "wi_fi", "wi-fi", "wlan"),
        "bluetooth" to listOf("bluetooth"),
        "flashlight" to listOf("flashlight", "torch", "flash_light", "lanterna"),
        "airplane" to listOf("airplane", "flightmode", "flight_mode", "aviao"),
        "rotate" to listOf("autorotate", "auto_rotate", "rotat"),
        "dnd" to listOf("dnd", "donotdisturb", "do_not_disturb", "zen_mode")
    )

    private fun workDir() = File(ctx.cacheDir, "plugin").apply { deleteRecursively(); mkdirs() }

    /** Pacote vindo de um Uri (seletor de arquivos): copia para o cache e lê como ZIP. */
    fun scanStream(label: String, input: InputStream): PluginPack {
        val dir = workDir()
        val src = File(dir, "source.zip")
        input.use { i -> src.outputStream().use { i.copyTo(it) } }
        return scanZip(label, src, dir)
    }

    /** APK de um app instalado (leitura direta, sem copiar). */
    fun scanFile(label: String, apk: File): PluginPack = scanZip(label, apk, workDir())

    private fun scanZip(label: String, zip: File, dir: File): PluginPack {
        val thumbs = File(dir, "items").apply { mkdirs() }
        val best = LinkedHashMap<String, Pair<String, Long>>()   // nome base -> (entrada, tamanho)
        val fonts = mutableListOf<PackItem>()
        ZipFile(zip).use { z ->
            for (e in z.entries()) {
                if (e.isDirectory) continue
                val lower = e.name.lowercase()
                val base = File(e.name).name   // File(..).name evita path traversal
                val isPng = lower.endsWith(".png") && !lower.endsWith(".9.png") &&
                    (lower.startsWith("res/") || lower.startsWith("assets/")) && e.size in 1..512_000
                val isFont = (lower.endsWith(".ttf") || lower.endsWith(".otf")) && e.size in 1..12_000_000
                if (isPng) {
                    // Mesma imagem em várias densidades: fica a de maior tamanho (maior resolução)
                    val prev = best[base]
                    if (prev == null || e.size > prev.second) best[base] = e.name to e.size
                } else if (isFont && fonts.size < 50) {
                    fonts.add(PackItem(base, e.name, zip, thumbs))
                }
            }
        }
        val icons = best.entries.sortedBy { it.key.lowercase() }.map { PackItem(it.key, it.value.first, zip, thumbs) }
        return PluginPack(label, icons, fonts)
    }

    /** Sugere, para cada ícone do quick settings, o primeiro PNG cujo nome combina. */
    fun autoMatch(pack: PluginPack): Map<String, PackItem> {
        val out = mutableMapOf<String, PackItem>()
        for ((key, words) in keywords) {
            pack.icons.firstOrNull { item -> words.any { item.name.lowercase().contains(it) } }
                ?.let { out[key] = it }
        }
        return out
    }

    /** Apps instalados (não-sistema) que parecem plugins/pacotes de ícones, ou todos. */
    fun installed(showAll: Boolean): List<InstalledPlugin> {
        val pm = ctx.packageManager
        return pm.getInstalledApplications(0)
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 && it.packageName != ctx.packageName }
            .map { InstalledPlugin(pm.getApplicationLabel(it).toString(), it.packageName, it.sourceDir) }
            .filter { p ->
                showAll || listOf("hex", "icon", "theme", "tema").any {
                    p.label.lowercase().contains(it) || p.pkg.lowercase().contains(it)
                }
            }
            .sortedBy { it.label.lowercase() }
    }
}
