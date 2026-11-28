package com.jrocha.hexthemes.ui

import android.app.Application
import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jrocha.hexthemes.data.*
import com.jrocha.hexthemes.service.KeepAliveService
import com.jrocha.hexthemes.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import java.io.File

sealed class UiEvent {
    data class Message(val text: String) : UiEvent()
    data class Launch(val file: File) : UiEvent()
    data class Share(val file: File) : UiEvent()
}

class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repo = ThemeRepository(app)
    private val packager = ThemePackager(repo)
    private val importer = PluginImporter(app)
    val prefs = AppPrefs(app)

    var draft by mutableStateOf(newDraftFromPreset())
        private set
    var editingDark by mutableStateOf(false)
    var themes by mutableStateOf(repo.list())
        private set
    var busy by mutableStateOf(false)
        private set
    var progress by mutableStateOf(0f)
        private set
    var keepAlive by mutableStateOf(prefs.keepAlive)
        private set
    var progressText by mutableStateOf("")
        private set
    /** Último pacote gerado: permite reabrir, compartilhar ou salvar sem gerar de novo. */
    var lastPackage by mutableStateOf<File?>(null)
        private set

    val events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)

    // ---------- edição ----------
    fun setName(n: String) { draft = draft.copy(name = n) }
    fun setCorner(dp: Int) { draft = draft.copy(cornerDp = dp) }

    fun applyPreset(id: String) {
        val p = presetById(id)
        draft = draft.copy(presetId = id, light = p.light, dark = p.dark, cornerDp = p.cornerDp)
    }

    fun updatePalette(t: (ThemePalette) -> ThemePalette) {
        draft = if (editingDark) draft.copy(dark = t(draft.dark)) else draft.copy(light = t(draft.light))
    }

    fun newTheme() { draft = newDraftFromPreset(); editingDark = false }
    fun edit(cfg: ThemeConfig) { draft = cfg; editingDark = false }

    /** Fonte: valida o cabeçalho do arquivo (TTF/OTF/TTC) antes de aceitar. */
    fun pickFont(uri: Uri, displayName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val head = app.contentResolver.openInputStream(uri)?.use { ins -> ByteArray(4).also { ins.read(it) } }
            val ok = head != null && head.size == 4 && (
                head.contentEquals(byteArrayOf(0, 1, 0, 0)) ||
                head.decodeToString() in listOf("OTTO", "true", "ttcf"))
            if (!ok) { events.emit(UiEvent.Message("Arquivo de fonte inválido (use .ttf ou .otf).")); return@launch }
            val name = if (displayName.lowercase().endsWith(".otf")) "font.otf" else "font.ttf"
            draft.fontFile?.let { File(repo.assetsDir(draft.id), it).delete() }
            repo.copyAsset(draft.id, uri, name)
            draft = draft.copy(fontFile = name)
        }
    }

    fun clearFont() {
        draft.fontFile?.let { File(repo.assetsDir(draft.id), it).delete() }
        draft = draft.copy(fontFile = null)
    }

    /** Ícone: precisa ser PNG de verdade (assinatura 89 50 4E 47) e decodificável. */
    fun pickIcon(key: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            val isPng = bytes != null && bytes.size > 8 &&
                bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
            val decodable = bytes != null && BitmapFactory.decodeByteArray(bytes, 0, bytes.size) != null
            if (!isPng || !decodable) { events.emit(UiEvent.Message("O ícone precisa ser um PNG válido.")); return@launch }
            val name = "qs_$key.png"
            File(repo.assetsDir(draft.id), name).writeBytes(bytes!!)
            draft = draft.copy(qsIcons = draft.qsIcons + (key to name))
        }
    }

    fun removeIcon(key: String) {
        draft.qsIcons[key]?.let { File(repo.assetsDir(draft.id), it).delete() }
        draft = draft.copy(qsIcons = draft.qsIcons - key)
    }

    // ---------- persistência / geração ----------
    fun save() {
        if (draft.name.isBlank()) { events.tryEmit(UiEvent.Message("Dê um nome ao tema.")); return }
        repo.save(draft); themes = repo.list()
        events.tryEmit(UiEvent.Message("Tema salvo."))
    }

    fun generateAndInstall(cfg: ThemeConfig = draft) {
        if (busy) return
        viewModelScope.launch(Dispatchers.IO) {
            busy = true; progress = 0f
            try {
                repo.save(cfg); themes = repo.list()
                val out = File(app.cacheDir, "export/${safeName(cfg.name)}.zip")
                packager.build(cfg, out) { p, msg ->
                    progress = p; progressText = msg
                    // Notificação de progresso só se o usuário ativou o serviço opcional
                    if (keepAlive) KeepAliveService.start(app, msg, (p * 100).toInt())
                }
                lastPackage = out
                events.emit(UiEvent.Launch(out))
            } catch (e: Exception) {
                events.emit(UiEvent.Message("Falha ao gerar o tema: ${e.message}"))
            } finally {
                if (keepAlive) KeepAliveService.start(app, "Editor ativo", -1)
                busy = false
            }
        }
    }

    fun reopenLast() { lastPackage?.let { events.tryEmit(UiEvent.Launch(it)) } }
    fun shareLast() { lastPackage?.let { events.tryEmit(UiEvent.Share(it)) } }

    /** Copia o pacote para Downloads/JRTemas (MediaStore, sem permissão extra) para importar manualmente. */
    fun saveLastToDownloads() {
        val f = lastPackage ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cv = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, f.name)
                    put(MediaStore.Downloads.MIME_TYPE, "application/zip")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/JRTemas")
                }
                val uri = app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
                    ?: error("sem acesso à pasta Downloads")
                app.contentResolver.openOutputStream(uri)?.use { o -> f.inputStream().use { it.copyTo(o) } }
                events.emit(UiEvent.Message("Salvo em Downloads/JRTemas/${f.name}"))
            } catch (e: Exception) { events.emit(UiEvent.Message("Não foi possível salvar: ${e.message}")) }
        }
    }

    fun delete(cfg: ThemeConfig) { repo.delete(cfg.id); themes = repo.list() }

    fun share(cfg: ThemeConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val out = File(app.cacheDir, "export/${safeName(cfg.name)}.zip")
                packager.build(cfg, out) { _, _ -> }
                events.emit(UiEvent.Share(out))
            } catch (e: Exception) { events.emit(UiEvent.Message("Falha ao exportar: ${e.message}")) }
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cfg = repo.importPackage(uri); themes = repo.list()
                events.emit(UiEvent.Message("Tema \"${cfg.name}\" importado."))
            } catch (e: Exception) { events.emit(UiEvent.Message("Não foi possível importar: ${e.message}")) }
        }
    }

    // ---------- plugins Hex / pacotes de ícones ----------
    var pack by mutableStateOf<PluginPack?>(null)
        private set
    var installedPlugins by mutableStateOf<List<InstalledPlugin>>(emptyList())
        private set

    fun loadInstalled(showAll: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { installedPlugins = importer.installed(showAll) }
    }

    /** Escaneia um arquivo escolhido pelo usuário (.apk/.zip/.scth). */
    fun scanUri(uri: Uri, label: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val input = app.contentResolver.openInputStream(uri) ?: error("Não foi possível abrir o arquivo")
                showPack(importer.scanStream(label, input))
            } catch (e: Exception) { events.emit(UiEvent.Message("Não foi possível ler o pacote: ${e.message}")) }
        }
    }

    /** Escaneia o APK de um plugin já instalado no aparelho. */
    fun scanInstalled(p: InstalledPlugin) {
        viewModelScope.launch(Dispatchers.IO) {
            try { showPack(importer.scanFile(p.label, File(p.apkPath))) }
            catch (e: Exception) { events.emit(UiEvent.Message("Não foi possível ler ${p.label}: ${e.message}")) }
        }
    }

    private suspend fun showPack(result: PluginPack) {
        pack = result
        if (result.icons.isEmpty() && result.fonts.isEmpty()) {
            events.emit(UiEvent.Message("Nenhum PNG ou fonte legível. O pacote pode ser protegido/criptografado."))
        }
    }

    fun useIcon(key: String, item: PackItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val name = "qs_$key.png"
            item.file().copyTo(File(repo.assetsDir(draft.id), name), overwrite = true)
            draft = draft.copy(qsIcons = draft.qsIcons + (key to name))
        }
    }

    fun useFont(item: PackItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val name = if (item.name.lowercase().endsWith(".otf")) "font.otf" else "font.ttf"
            draft.fontFile?.let { File(repo.assetsDir(draft.id), it).delete() }
            item.file().copyTo(File(repo.assetsDir(draft.id), name), overwrite = true)
            draft = draft.copy(fontFile = name)
            events.emit(UiEvent.Message("Fonte aplicada ao tema atual."))
        }
    }

    fun autoMatchIcons() {
        val p = pack ?: return
        val m = importer.autoMatch(p)
        if (m.isEmpty()) { events.tryEmit(UiEvent.Message("Nenhum nome combinou automaticamente. Use a busca (ex.: wifi) e toque no ícone.")); return }
        m.forEach { (k, item) -> useIcon(k, item) }
        events.tryEmit(UiEvent.Message("${m.size} ícone(s) aplicados ao tema atual."))
    }

    // ---------- anti-desativação ----------
    fun toggleKeepAlive(on: Boolean) {
        keepAlive = on; prefs.keepAlive = on
        if (on) KeepAliveService.start(app) else KeepAliveService.stop(app)
    }

    private fun safeName(n: String) = n.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "tema" }
}
