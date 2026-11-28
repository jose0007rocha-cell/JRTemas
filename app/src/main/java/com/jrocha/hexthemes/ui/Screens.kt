package com.jrocha.hexthemes.ui

import android.provider.OpenableColumns
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jrocha.hexthemes.data.QS_ICON_KEYS
import com.jrocha.hexthemes.data.THEME_PRESETS
import com.jrocha.hexthemes.theme.GalaxyThemesLauncher
import com.jrocha.hexthemes.util.SystemSettingsHelper

// ======================= EDITOR =======================
@Composable
fun EditorScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    val d = vm.draft
    val pal = if (vm.editingDark) d.dark else d.light

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            val name = ctx.contentResolver.query(it, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
            } ?: "font.ttf"
            vm.pickFont(it, name)
        }
    }
    var iconTarget by remember { mutableStateOf<String?>(null) }
    val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val k = iconTarget; if (uri != null && k != null) vm.pickIcon(k, uri)
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        var area by remember { mutableStateOf(PreviewArea.NOTIFICATIONS) }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PreviewArea.values().forEach { a -> FilterChip(area == a, { area = a }, { Text(a.label) }) }
        }
        ThemePreview(d, vm.editingDark, area)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!vm.editingDark, { vm.editingDark = false }, { Text("Claro") })
            FilterChip(vm.editingDark, { vm.editingDark = true }, { Text("Escuro") })
        }

        OutlinedTextField(d.name, vm::setName, label = { Text("Nome do tema") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        Text("Presets", style = MaterialTheme.typography.titleSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            THEME_PRESETS.forEach { p ->
                FilterChip(d.presetId == p.id, { vm.applyPreset(p.id) }, { Text(p.label) })
            }
        }

        Text("Cores (${if (vm.editingDark) "variante escura" else "variante clara"})", style = MaterialTheme.typography.titleSmall)
        HexColorField("Destaque (accent)", pal.accent) { c -> vm.updatePalette { it.copy(accent = c) } }
        HexColorField("Fundo", pal.background) { c -> vm.updatePalette { it.copy(background = c) } }
        HexColorField("Texto", pal.text) { c -> vm.updatePalette { it.copy(text = c) } }
        HexColorField("Ícones do quick panel", pal.qsIcon) { c -> vm.updatePalette { it.copy(qsIcon = c) } }

        Text("Cantos: ${d.cornerDp} dp", style = MaterialTheme.typography.titleSmall)
        Slider(d.cornerDp.toFloat(), { vm.setCorner(it.toInt()) }, valueRange = 0f..32f)

        Text("Fonte customizada", style = MaterialTheme.typography.titleSmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ fontPicker.launch(arrayOf("*/*")) }) { Text(if (d.fontFile == null) "Escolher .ttf/.otf" else "Trocar fonte") }
            if (d.fontFile != null) TextButton(vm::clearFont) { Text("Remover") }
        }

        Text("Ícones do quick settings (PNG)", style = MaterialTheme.typography.titleSmall)
        QS_ICON_KEYS.forEach { (key, label) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f))
                if (d.qsIcons.containsKey(key)) {
                    Text("✔  ", color = MaterialTheme.colorScheme.primary)
                    TextButton({ vm.removeIcon(key) }) { Text("Remover") }
                }
                OutlinedButton({ iconTarget = key; iconPicker.launch(arrayOf("image/png")) }) { Text("PNG") }
            }
        }

        if (vm.busy) Column {
            LinearProgressIndicator({ vm.progress }, Modifier.fillMaxWidth())
            Text("${(vm.progress * 100).toInt()}% · ${vm.progressText}", style = MaterialTheme.typography.bodySmall)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(vm::save, Modifier.weight(1f)) { Text("Salvar") }
            Button({ vm.generateAndInstall() }, Modifier.weight(2f), enabled = !vm.busy) { Text("Gerar e abrir no Galaxy Themes") }
        }
        vm.lastPackage?.let { f ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Último pacote: ${f.name}", style = MaterialTheme.typography.titleSmall)
                    Text("Se o Galaxy Themes não abrir o arquivo, salve em Downloads e importe por lá.", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(vm::reopenLast) { Text("Abrir") }
                        TextButton(vm::shareLast) { Text("Compartilhar") }
                        TextButton(vm::saveLastToDownloads) { Text("Salvar") }
                    }
                }
            }
        }
        if (!GalaxyThemesLauncher.isInstalled(ctx)) {
            Text("Galaxy Themes não encontrado neste aparelho.", color = MaterialTheme.colorScheme.error)
        }
    }
}

// ======================= MEUS TEMAS =======================
@Composable
fun ThemesScreen(vm: MainViewModel, onEdit: () -> Unit) {
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> uri?.let(vm::import) }
    var toDelete by remember { mutableStateOf<String?>(null) }

    Column(Modifier.padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Meus temas", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            OutlinedButton({ importer.launch(arrayOf("application/zip", "application/octet-stream")) }) {
                Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("Importar")
            }
        }
        Spacer(Modifier.height(8.dp))
        if (vm.themes.isEmpty()) Text("Nenhum tema salvo ainda.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.themes, key = { it.id }) { t ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(t.name, style = MaterialTheme.typography.titleMedium)
                        Text("Preset: ${t.presetId}", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton({ vm.edit(t); onEdit() }) { Text("Editar") }
                            TextButton({ vm.generateAndInstall(t) }) { Text("Reaplicar") }
                            IconButton({ vm.share(t) }) { Icon(Icons.Default.Share, "Exportar") }
                            IconButton({ toDelete = t.id }) { Icon(Icons.Default.Delete, "Excluir") }
                        }
                    }
                }
            }
        }
    }
    toDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Excluir tema?") },
            text = { Text("Essa ação não pode ser desfeita.") },
            confirmButton = { TextButton({ vm.themes.firstOrNull { it.id == id }?.let(vm::delete); toDelete = null }) { Text("Excluir") } },
            dismissButton = { TextButton({ toDelete = null }) { Text("Cancelar") } }
        )
    }
}

// ======================= ANTI-DESATIVAÇÃO =======================
@Composable
fun KeepAliveScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    var batteryOk by remember { mutableStateOf(SystemSettingsHelper.isIgnoringBattery(ctx)) }
    var explain by remember { mutableStateOf(false) }

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.toggleKeepAlive(true)
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Manter ativo", style = MaterialTheme.typography.titleLarge)

        Card { Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Serviço em primeiro plano", style = MaterialTheme.typography.titleMedium)
                    Text("Mostra uma notificação com o progresso da geração e reinicia após o boot.", style = MaterialTheme.typography.bodySmall)
                }
                Switch(vm.keepAlive, { on ->
                    if (on && android.os.Build.VERSION.SDK_INT >= 33) notifPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    else vm.toggleKeepAlive(on)
                })
            }
        } }

        Card { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Bateria", style = MaterialTheme.typography.titleMedium)
            Text(if (batteryOk) "Otimização de bateria já desativada para o app." else "O app está sujeito à otimização de bateria.")
            if (!batteryOk) Button({ explain = true }) { Text("Desativar otimização") }
        } }

        Card { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Autostart (${SystemSettingsHelper.manufacturer()})", style = MaterialTheme.typography.titleMedium)
            Text("Alguns fabricantes bloqueiam apps após o boot. Abra a tela do fabricante e permita o JR Temas.", style = MaterialTheme.typography.bodySmall)
            Button({
                val opened = SystemSettingsHelper.openAutoStart(ctx)
                if (!opened) android.widget.Toast.makeText(ctx, "Tela do fabricante não encontrada; abri os detalhes do app.", android.widget.Toast.LENGTH_LONG).show()
            }) { Text("Abrir configurações de autostart") }
        } }
    }

    if (explain) AlertDialog(
        onDismissRequest = { explain = false },
        title = { Text("Por que pedir isso?") },
        text = { Text("Sem a isenção, o Android pode encerrar o app durante a geração de temas longos e impedir o serviço de reiniciar. O sistema vai pedir sua confirmação; você pode reverter nas configurações a qualquer momento.") },
        confirmButton = { TextButton({ explain = false; SystemSettingsHelper.requestIgnoreBattery(ctx); batteryOk = SystemSettingsHelper.isIgnoringBattery(ctx) }) { Text("Continuar") } },
        dismissButton = { TextButton({ explain = false }) { Text("Agora não") } }
    )
}
