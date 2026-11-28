package com.zettelium.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.i18n.tr

/** Palette fixe pour la couleur d'identification d'un dépôt — mêmes 8 valeurs hexadécimales
 *  EXACTES que `RepositoryColorTag.kt` Android (round 5 fidélité : les swatches portées ici
 *  au round 4 utilisaient les teintes Material standard 500, visuellement proches mais pas
 *  identiques aux teintes réellement plus douces choisies côté Android), pas la roue teinte/
 *  saturation de `ColorPickerDialog.kt` Android (réservée là-bas aux thèmes d'éditeur
 *  personnalisés, hors périmètre desktop — voir PLAN.md, pas de création de thème perso). */
val REPOSITORY_COLOR_SWATCHES = listOf(
    "#E57373", "#F0A868", "#DBC257", "#81C784",
    "#4FC3F7", "#7986CB", "#BA68C8", "#A1887F",
)

/** Sélecteur de couleur de dépôt (palette fixe + "aucune") — gap comblé round 4 (audit de
 *  fidélité : `Repository.colorTag`/`ZetteliumAppState.setColorTag` existaient déjà sans
 *  aucun point d'entrée UI). */
@Composable
fun RepositoryColorPickerDialog(current: String?, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(tr("browser.repositoryColorTitle"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(null) }.padding(vertical = 6.dp),
                ) {
                    Swatch(color = null, selected = current == null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("browser.colorNone"))
                }
                LazyVerticalGrid(columns = GridCells.Fixed(4), modifier = Modifier.height(120.dp)) {
                    items(REPOSITORY_COLOR_SWATCHES) { hex ->
                        Row(
                            modifier = Modifier.padding(6.dp).clickable { onPick(hex) },
                        ) {
                            Swatch(color = hex, selected = current == hex)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(tr("common.close")) }
                }
            }
        }
    }
}

@Composable
private fun Swatch(color: String?, selected: Boolean) {
    val resolved = color?.let { runCatching { Color(parseHexColorArgb(it)) }.getOrNull() } ?: Color.Transparent
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(resolved)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = if (color == null) MaterialTheme.colorScheme.onSurface else Color.White)
    }
}

private fun parseHexColorArgb(hex: String): Int {
    val cleaned = hex.removePrefix("#")
    val rgb = cleaned.toLong(16).toInt()
    return (0xFF shl 24) or rgb
}
