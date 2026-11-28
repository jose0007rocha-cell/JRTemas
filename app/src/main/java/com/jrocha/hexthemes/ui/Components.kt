package com.jrocha.hexthemes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jrocha.hexthemes.data.ThemeConfig
import com.jrocha.hexthemes.data.ThemePalette

fun colorToHex(c: Int) = String.format("#%06X", c and 0xFFFFFF)

/** Aceita "#RRGGBB", "RRGGBB" ou "#AARRGGBB". Retorna null se inválido. */
fun parseHex(s: String): Int? {
    val h = s.trim().removePrefix("#")
    if (h.length != 6 && h.length != 8) return null
    val v = h.toLongOrNull(16) ?: return null
    return if (h.length == 6) (0xFF000000L or v).toInt() else v.toInt()
}

@Composable
fun HexColorField(label: String, color: Int, onColor: (Int) -> Unit) {
    var text by remember(color) { mutableStateOf(colorToHex(color)) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Color(color)))
        Spacer(Modifier.width(12.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; parseHex(it)?.let(onColor) },
            label = { Text(label) },
            singleLine = true,
            isError = parseHex(text) == null,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Prévia em tempo real: status bar, quick settings, menu e teclado com a paleta atual. */
@Composable
fun ThemePreview(cfg: ThemeConfig, dark: Boolean) {
    val p: ThemePalette = if (dark) cfg.dark else cfg.light
    val r = RoundedCornerShape(cfg.cornerDp.dp)
    val bg = Color(p.background); val fg = Color(p.text); val acc = Color(p.accent); val qs = Color(p.qsIcon)

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(bg).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Status bar
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("12:30", color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(3) { Box(Modifier.size(8.dp).clip(CircleShape).background(fg)) }
            }
        }
        // Quick settings
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("Wi-Fi", "BT", "Lanterna", "Avião").forEachIndexed { i, l ->
                val active = i < 2
                Column(
                    Modifier.weight(1f).clip(r).background(if (active) acc else fg.copy(alpha = 0.10f)).padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.size(18.dp).clip(CircleShape).background(if (active) bg else qs))
                    Text(l, fontSize = 10.sp, color = if (active) bg else fg)
                }
            }
        }
        // Menu
        Column(Modifier.fillMaxWidth().clip(r).background(fg.copy(alpha = 0.08f)).padding(10.dp)) {
            listOf("Rede e internet", "Tela", "Bateria").forEach {
                Text(it, color = fg, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
            }
            Text("Ativar", color = acc, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        // Teclado
        Column(Modifier.fillMaxWidth().clip(r).background(fg.copy(alpha = 0.06f)).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM").forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    row.forEach { ch ->
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(bg).padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center) {
                            Text(ch.toString(), color = fg, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
