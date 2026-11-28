package com.jrocha.hexthemes.ui

import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jrocha.hexthemes.data.QS_ICON_KEYS
import com.jrocha.hexthemes.theme.PackItem

@Composable
fun PluginsScreen(vm: MainViewModel, goEditor: () -> Unit) {
    val ctx = LocalContext.current
    val pack = vm.pack
    var showInstalled by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<PackItem?>(null) }
    var query by remember { mutableStateOf("") }
    val shown = pack?.icons?.filter { it.name.contains(query.trim(), ignoreCase = true) } ?: emptyList()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            val name = ctx.contentResolver.query(it, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
            } ?: "pacote"
            vm.scanUri(it, name)
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(76.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Plugins e ícones", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Importe um plugin do Hex Installer ou um pacote de ícones (.apk, .zip, .scth) para aproveitar PNGs e fontes no tema atual. " +
                        "Cores do plugin não são lidas. Pacotes protegidos do Galaxy Themes não podem ser lidos por apps de terceiros.",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ picker.launch(arrayOf("*/*")) }) { Text("Escolher arquivo") }
                    OutlinedButton({ vm.loadInstalled(false); showInstalled = true }) { Text("Apps instalados") }
                }
                if (pack != null) {
                    Text("${pack.label}: ${pack.icons.size} PNG(s), ${pack.fonts.size} fonte(s)", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(vm::autoMatchIcons) { Text("Casar ícones automaticamente") }
                        TextButton(goEditor) { Text("Ver no editor") }
                    }
                    pack.fonts.forEach { f ->
                        OutlinedButton({ vm.useFont(f) }) { Text("Usar fonte ${f.name}") }
                    }
                    if (pack.icons.isNotEmpty()) {
                        OutlinedTextField(
                            query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                            label = { Text("Buscar ícone (ex.: wifi, bluetooth, torch)") }
                        )
                        Text("Mostrando ${shown.size} de ${pack.icons.size}. Toque num ícone para escolher onde usar.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (pack != null) {
            items(shown, key = { it.entry }) { item ->
                Thumb(item) { chosen = item }
            }
        }
    }

    chosen?.let { item ->
        AlertDialog(
            onDismissRequest = { chosen = null },
            title = { Text("Usar como…") },
            text = {
                Column {
                    QS_ICON_KEYS.forEach { (key, label) ->
                        TextButton({ vm.useIcon(key, item); chosen = null }) { Text(label) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton({ chosen = null }) { Text("Cancelar") } }
        )
    }

    if (showInstalled) {
        var all by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showInstalled = false },
            title = { Text("Apps instalados") },
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(all, { all = it; vm.loadInstalled(it) })
                        Spacer(Modifier.width(8.dp)); Text("Mostrar todos")
                    }
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(vm.installedPlugins, key = { it.pkg }) { p ->
                            Column(Modifier.fillMaxWidth().clickable { vm.scanInstalled(p); showInstalled = false }.padding(vertical = 8.dp)) {
                                Text(p.label)
                                Text(p.pkg, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton({ showInstalled = false }) { Text("Fechar") } }
        )
    }
}

/** Miniatura: decodifica com amostragem para não estourar memória com PNGs grandes. */
@Composable
private fun Thumb(item: PackItem, onClick: () -> Unit) {
    val bmp = remember(item.entry) {
        runCatching {
        val path = item.file().path
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o)
        var sample = 1
        while (o.outWidth / sample > 192) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) Image(bmp.asImageBitmap(), item.name, Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit)
        }
        Text(item.name.removeSuffix(".png"), maxLines = 1, style = MaterialTheme.typography.labelSmall)
    }
}
