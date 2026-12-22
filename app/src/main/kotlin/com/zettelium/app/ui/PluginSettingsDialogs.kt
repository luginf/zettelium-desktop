package com.zettelium.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.i18n.tr
import com.zettelium.app.plugin.PluginEntry
import com.zettelium.app.plugin.PluginOption

/** Valeurs effectives des [options] : celles enregistrées dans [saved], sinon le défaut du greffon. */
fun resolvePluginOptions(options: List<PluginOption>, saved: Map<String, Any?>): Map<String, Any?> =
    options.associate { o ->
        val v = saved[o.key]
        o.key to when (o.type) {
            "bool" -> v as? Boolean ?: o.default
            "choice" -> (v as? String)?.takeIf { id -> o.choices.any { it.first == id } } ?: o.default
            else -> v as? String ?: o.default
        }
    }

/** Liste ordonnée de greffons (démarrage / création) : ajout, retrait, monter, descendre. */
@Composable
fun PluginListDialog(
    title: String,
    hint: String,
    names: List<String>,
    available: List<PluginEntry>,
    onChange: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val nameOf = { file: String -> available.firstOrNull { it.file.name == file }?.displayName ?: file }
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.widthIn(min = 320.dp, max = 520.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(hint, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 8.dp))
                Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                    if (names.isEmpty()) Text(tr("plugins.listEmpty"), modifier = Modifier.padding(vertical = 8.dp))
                    names.forEachIndexed { index, file ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${index + 1}. ${nameOf(file)}", modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { onChange(names.toMutableList().apply { add(index - 1, removeAt(index)) }) },
                                enabled = index > 0,
                            ) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = tr("editor.pluginsMoveUp")) }
                            IconButton(
                                onClick = { onChange(names.toMutableList().apply { add(index + 1, removeAt(index)) }) },
                                enabled = index < names.lastIndex,
                            ) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr("editor.pluginsMoveDown")) }
                            IconButton(onClick = { onChange(names - file) }) {
                                Icon(Icons.Filled.Delete, contentDescription = tr("plugins.remove"))
                            }
                        }
                    }
                }
                val candidates = available.filter { it.file.name !in names }
                if (candidates.isNotEmpty()) {
                    Text(tr("plugins.listAdd"), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
                    Column(Modifier.heightIn(max = 140.dp).verticalScroll(rememberScrollState())) {
                        candidates.forEach { plugin ->
                            TextButton(onClick = { onChange(names + plugin.file.name) }) { Text("+ ${plugin.displayName}") }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(tr("common.close")) }
                }
            }
        }
    }
}

/** Formulaire généré depuis `Plugin.options` ; [onSave] reçoit toutes les valeurs. */
@Composable
fun PluginOptionsDialog(
    title: String,
    options: List<PluginOption>,
    saved: Map<String, Any?>,
    onSave: (Map<String, Any?>) -> Unit,
    onDismiss: () -> Unit,
) {
    val values = remember { mutableStateMapOf<String, Any?>().apply { putAll(resolvePluginOptions(options, saved)) } }
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.widthIn(min = 360.dp, max = 640.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    options.forEach { o ->
                        when (o.type) {
                            "bool" -> Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = values[o.key] as? Boolean ?: false, onCheckedChange = { values[o.key] = it })
                                Text(o.label)
                            }
                            "choice" -> Column {
                                Text(o.label, style = MaterialTheme.typography.labelMedium)
                                o.choices.forEach { (id, label) ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(selected = values[o.key] == id, onClick = { values[o.key] = id })
                                        Text(label)
                                    }
                                }
                            }
                            else -> OutlinedTextField(
                                value = values[o.key] as? String ?: "",
                                onValueChange = { values[o.key] = it },
                                label = { Text(o.label) },
                                singleLine = o.type != "longtext",
                                minLines = if (o.type == "longtext") 6 else 1,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(tr("editor.backupRestoreCancel")) }
                    TextButton(onClick = { onSave(values.toMap()) }) { Text(tr("plugins.save")) }
                }
            }
        }
    }
}
