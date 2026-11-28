package com.zettelium.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.i18n.tr
import com.zettelium.app.plugin.PluginOutcome

// Zone de silence autour du code, en modules (QR : 4, code-barres : 10 - minimums des normes).
private fun quietZone(bars: Boolean) = if (bars) 10 else 4

// Rapport largeur/hauteur de la zone dessinée : carré pour un QR code, large pour un code-barres.
fun pluginDisplayAspect(display: PluginOutcome.Display): Float {
    val q = quietZone(display.bars)
    val width = (display.modules.first().length + 2 * q).toFloat()
    return if (display.bars) 2f else width / (display.modules.size + 2 * q)
}

// Affiche l'image produite par un greffon (Plugin.action -> {display: ...}) : toujours noir
// sur fond blanc, quel que soit le thème, pour rester lisible par un lecteur. Un clic sur
// l'image l'agrandit à toute la fenêtre (nouveau clic : retour à la taille normale).
@Composable
fun PluginDisplayDialog(display: PluginOutcome.Display, onDismiss: () -> Unit) {
    var fullscreen by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = if (fullscreen) Modifier.fillMaxSize() else Modifier.widthIn(min = 320.dp, max = 520.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                if (display.title.isNotBlank()) Text(display.title, style = MaterialTheme.typography.titleMedium)
                val q = quietZone(display.bars)
                val cols = display.modules.first().length + 2 * q
                val rows = if (display.bars) 1 else display.modules.size + 2 * q
                val canvasModifier = if (fullscreen) Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)
                else Modifier.fillMaxWidth().padding(top = 8.dp).aspectRatio(pluginDisplayAspect(display))
                Canvas(modifier = canvasModifier.clickable { fullscreen = !fullscreen }) {
                    drawRect(Color.White)
                    // Taille de module entière quand c'est possible : bords nets, lecture fiable.
                    val module = if (display.bars) size.width / cols
                    else minOf(size.width / cols, size.height / rows).let { if (it >= 1f) kotlin.math.floor(it) else it }
                    val originX = (size.width - module * cols) / 2f
                    val originY = if (display.bars) 0f else (size.height - module * rows) / 2f
                    // Plein écran en paysage : le code-barres s'allonge sur toute la zone ; sinon rapport fixe.
                    val fullHeight = if (fullscreen && size.width > size.height) size.height
                    else minOf(size.height, size.width / pluginDisplayAspect(display))
                    // Code-barres à deux rangs (ex. EAN-13) : le 1er à 85 % de hauteur, le 2e (repères de garde) à 100 %.
                    val shortHeight = if (display.modules.size > 1) fullHeight * 0.85f else fullHeight
                    display.modules.forEachIndexed { y, line ->
                        var x = 0
                        while (x < line.length) {
                            if (line[x] != '1') { x++; continue }
                            val start = x
                            while (x < line.length && line[x] == '1') x++
                            drawRect(
                                Color.Black,
                                topLeft = Offset(originX + (start + q) * module, originY + if (display.bars) 0f else (y + q) * module),
                                size = Size((x - start) * module, if (!display.bars) module else if (y == 0) shortHeight else fullHeight),
                            )
                        }
                    }
                }
                if (display.caption.isNotBlank()) {
                    Text(display.caption, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(tr("common.close")) }
                }
            }
        }
    }
}
