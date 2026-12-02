package com.zettelium.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.i18n.tr
import com.zettelium.app.plugin.PluginChoice

// Interaction supplémentaire d'un greffon qui déclare Plugin.choices (ex. QR code ou
// Code 128) : le choix est transmis à Plugin.action en 4e paramètre.
@Composable
fun PluginChoiceDialog(title: String, choices: List<PluginChoice>, onSelect: (PluginChoice) -> Unit, onDismiss: () -> Unit) {
val navigation = remember { ListNavigation() }
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.widthIn(min = 280.dp, max = 400.dp).dialogListKeys(navigation, choices.size) { onSelect(choices[it]) }) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    choices.forEachIndexed { index, choice ->
                        ListItem(
                            headlineContent = { Text(choice.label) },
                            colors = rowColors(index == navigation.selected),
                            modifier = Modifier.clickable { onSelect(choice) },
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(tr("editor.backupRestoreCancel")) }
                }
            }
        }
    }
}
