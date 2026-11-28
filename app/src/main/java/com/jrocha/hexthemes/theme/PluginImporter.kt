package com.jrocha.hexthemes.theme

import android.content.Context
import android.content.pm.ApplicationInfo
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

data class PackItem(val file: File, val name: String)
data class PluginPack(val label: String, val icons: List<PackItem>, val fonts: List<PackItem>)
data class InstalledPlugin(val label: String, val pkg: String, val apkPath: String)

/**
 * Lê plugins do Hex Installer e pacotes de ícones (.apk, .zip, .scth) como arquivos ZIP,
 * extraindo apenas PNGs e fontes. Não instala nem executa nada do pacote.
 * Limitação: cores ficam em resources.arsc (binário) e NÃO são lidas; pacotes
 * criptografados/protegidos (comuns na loja da Samsung) não têm PNGs legíveis.
 */
class PluginImporter(private val ctx: Context) {

    /** Palavras-chave para casar nomes de arquivo com os ícones do quick settings. */
    private val keywords = mapOf(
        "wifi" to listOf("wifi", "wi_fi", "wlan"),
        "bluetooth" to listOf("bluetooth"),
        "flashlight" to listOf("flashlight", "torch", "flash", "lanterna"),
        "airplane" to listOf("airplane", "flight", "aviao"),
        "rotate" to listOf("rotat"),
        "dnd" to listOf("dnd", "donotdisturb", "do_not_disturb", "zen")
    )

    fun scan(label: String, input: InputStream): PluginPack {
        val dir = File(ctx.cacheDir, "plugin").apply { deleteRecursively(); mkdirs() }
        val icons = mutableListOf<PackItem>()
        val fonts = mutableListOf<PackItem>()
        ZipInputStream(input.buffered()).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                val lower = e.name.lowercase()
                if (!e.isDirectory) {
                    val isPng = lower.endsWith(".png") && (lower.startsWith("res/") || lower.startsWith("assets/"))
                    val isFont = lower.endsWith(".ttf") || lower.endsWith(".otf")
                    val wanted = (isPng && icons.size < 500) || (isFont && fonts.size < 20)
                    if (wanted) {
                        val bytes = readLimited(zip, if (isPng) 512_000 else 12_000_000)
                        if (bytes != null && (!isPng || isPngBytes(bytes))) {
                            val base = File(e.name).name   // File(..).name evita path traversal
                            val f = File(dir, "${icons.size + fonts.size}_$base")
                            f.writeBytes(bytes)
                            (if (isPng) icons else fonts).add(PackItem(f, base))
                        }
                    }
                }
                e = zip.nextEntry
            }
        }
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

    private fun isPngBytes(b: ByteArray) = b.size > 8 && b[0] == 0x89.toByte() &&
        b[1] == 0x50.toByte() && b[2] == 0x4E.toByte() && b[3] == 0x47.toByte()

    /** Lê a entrada atual do zip; devolve null se passar do limite (arquivo grande demais). */
    private fun readLimited(zip: ZipInputStream, limit: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = zip.read(buf)
            if (n < 0) break
            total += n
            if (total > limit) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
