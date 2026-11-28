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
import androidx.compose.ui.graphics.Shape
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

enum class PreviewArea(val label: String) {
    NOTIFICATIONS("Notificações"), HOME("Início"), DIALER("Discador"),
    KEYBOARD("Teclado"), LOCK("Bloqueio"), MESSAGES("Mensagens")
}

/** Cores e forma da variante atual, passadas para cada tela de prévia. */
private class PV(val bg: Color, val fg: Color, val acc: Color, val qs: Color, val r: Shape)

/** Prévia em tempo real por área (inspirada nas áreas de prévia do Hex), usando a paleta atual. */
@Composable
fun ThemePreview(cfg: ThemeConfig, dark: Boolean, area: PreviewArea = PreviewArea.NOTIFICATIONS) {
    val p: ThemePalette = if (dark) cfg.dark else cfg.light
    val v = PV(Color(p.background), Color(p.text), Color(p.accent), Color(p.qsIcon), RoundedCornerShape(cfg.cornerDp.dp))

    Column(
        Modifier.fillMaxWidth().heightIn(min = 320.dp).clip(RoundedCornerShape(20.dp)).background(v.bg).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Barra de status (comum a todas as áreas)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("12:30", color = v.fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(3) { Box(Modifier.size(8.dp).clip(CircleShape).background(v.fg)) }
            }
        }
        when (area) {
            PreviewArea.NOTIFICATIONS -> NotificationsPreview(v)
            PreviewArea.HOME -> HomePreview(v)
            PreviewArea.DIALER -> DialerPreview(v)
            PreviewArea.KEYBOARD -> KeyboardPreview(v)
            PreviewArea.LOCK -> LockPreview(v)
            PreviewArea.MESSAGES -> MessagesPreview(v)
        }
    }
}

@Composable
private fun NotificationsPreview(v: PV) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        listOf("Wi-Fi", "BT", "Lanterna", "Avião").forEachIndexed { i, l ->
            val active = i < 2
            Column(
                Modifier.weight(1f).clip(v.r).background(if (active) v.acc else v.fg.copy(alpha = 0.10f)).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.size(18.dp).clip(CircleShape).background(if (active) v.bg else v.qs))
                Text(l, fontSize = 10.sp, color = if (active) v.bg else v.fg)
            }
        }
    }
    Column(Modifier.fillMaxWidth().clip(v.r).background(v.fg.copy(alpha = 0.08f)).padding(10.dp)) {
        listOf("Rede e internet", "Tela", "Bateria").forEach {
            Text(it, color = v.fg, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
        }
        Text("Ativar", color = v.acc, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HomePreview(v: PV) {
    Spacer(Modifier.height(8.dp))
    repeat(3) { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            repeat(4) { col ->
                Box(Modifier.size(46.dp).clip(v.r).background(if ((row + col) % 2 == 0) v.acc else v.qs.copy(alpha = 0.85f)))
            }
        }
        Spacer(Modifier.height(6.dp))
    }
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier.fillMaxWidth().clip(v.r).background(v.fg.copy(alpha = 0.10f)).padding(8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) { repeat(4) { Box(Modifier.size(40.dp).clip(v.r).background(v.acc.copy(alpha = 0.8f))) } }
}

@Composable
private fun DialerPreview(v: PV) {
    Text("(11) 91234-5678", color = v.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
    listOf("123", "456", "789", "*0#").forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            row.forEach { ch ->
                Box(Modifier.size(46.dp).clip(v.r).background(v.fg.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                    Text(ch.toString(), color = v.fg, fontSize = 18.sp)
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.width(120.dp).height(44.dp).clip(v.r).background(v.acc), contentAlignment = Alignment.Center) {
            Text("Ligar", color = v.bg, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun KeyboardPreview(v: PV) {
    Box(Modifier.fillMaxWidth().clip(v.r).background(v.fg.copy(alpha = 0.08f)).padding(12.dp)) {
        Text("Digite uma mensagem…", color = v.fg.copy(alpha = 0.6f), fontSize = 13.sp)
    }
    Spacer(Modifier.height(40.dp))
    Column(Modifier.fillMaxWidth().clip(v.r).background(v.fg.copy(alpha = 0.06f)).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM").forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                row.forEach { ch ->
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(v.bg).padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center) { Text(ch.toString(), color = v.fg, fontSize = 12.sp) }
                }
            }
        }
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(v.acc).padding(vertical = 8.dp),
            contentAlignment = Alignment.Center) { Text("Enviar", color = v.bg, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun LockPreview(v: PV) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("12:30", color = v.fg, fontSize = 52.sp, fontWeight = FontWeight.Light)
        Text("sáb., 28 de novembro", color = v.fg.copy(alpha = 0.7f), fontSize = 13.sp)
    }
    Spacer(Modifier.height(16.dp))
    Column(Modifier.fillMaxWidth().clip(v.r).background(v.fg.copy(alpha = 0.10f)).padding(12.dp)) {
        Text("Mensagens", color = v.acc, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text("Nova mensagem de Maria", color = v.fg, fontSize = 13.sp)
    }
    Spacer(Modifier.height(24.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(v.fg.copy(alpha = 0.12f)))
        Box(Modifier.size(40.dp).clip(CircleShape).background(v.fg.copy(alpha = 0.12f)))
    }
}

@Composable
private fun MessagesPreview(v: PV) {
    Box(Modifier.clip(v.r).background(v.fg.copy(alpha = 0.10f)).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text("Oi, tudo bem?", color = v.fg, fontSize = 13.sp)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Box(Modifier.clip(v.r).background(v.acc).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text("Tudo ótimo! E você?", color = v.bg, fontSize = 13.sp)
        }
    }
    Box(Modifier.clip(v.r).background(v.fg.copy(alpha = 0.10f)).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text("Vamos hoje à noite?", color = v.fg, fontSize = 13.sp)
    }
    Spacer(Modifier.height(60.dp))
    Row(Modifier.fillMaxWidth().clip(v.r).background(v.fg.copy(alpha = 0.08f)).padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Mensagem", color = v.fg.copy(alpha = 0.6f), fontSize = 13.sp)
        Text("Enviar", color = v.acc, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
