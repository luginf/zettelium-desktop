package com.zettelium.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.i18n.tr
import com.zettelium.app.plugin.PluginEntry
import com.zettelium.app.plugin.SCOPE_REPOSITORY
import com.zettelium.app.plugin.SCOPE_SELECTION
import com.zettelium.app.plugin.pluginScopeAllows
import com.zettelium.app.plugin.RemotePlugin

// Liste des greffons disponibles (Dialog, comme BackupRestoreDialog) - clic exécute le
// greffon sur la note ouverte, voir EditorScreen.runPlugin. L'icône de réglage bascule en
// mode "gérer" : une case à cocher par greffon pour l'activer ou le désactiver.
@Composable
fun PluginRunDialog(
    plugins: List<PluginEntry>,
    disabled: Set<String>,
    onToggleDisabled: (PluginEntry, Boolean) -> Unit,
    // Mode gérer : options d'un greffon, listes "au démarrage" et "à la création d'une note".
    onOptions: (PluginEntry) -> Unit = {},
    onStartupList: () -> Unit = {},
    onCreateList: () -> Unit = {},
    order: List<String>,
    onReorder: (List<String>) -> Unit,
    colors: Map<String, String>,
    onColorChange: (PluginEntry, String?) -> Unit,
    onSelect: (PluginEntry) -> Unit,
    onInstall: (RemotePlugin) -> Boolean,
    onUpdate: (RemotePlugin) -> Boolean,
    onRemove: (PluginEntry) -> Unit,
    onDismiss: () -> Unit,
    // Réglages : gestion seule, sans lancement ; [subtitle] = dépôt concerné.
    manageOnly: Boolean = false,
    subtitle: String? = null,
    // Où l'on se trouve : les greffons non applicables sont grisés.
    context: String = com.zettelium.app.plugin.SCOPE_NOTE,
    hasSelection: Boolean = false,
) {
    var manage by remember { mutableStateOf(manageOnly) }
    var pendingRemove by remember { mutableStateOf<PluginEntry?>(null) }
    var online by remember { mutableStateOf(false) }
    val sorted = plugins.sortedWith(
        compareBy<PluginEntry> { order.indexOf(it.file.name).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE }.thenBy { it.displayName },
    )
    val visible = if (manage) sorted else sorted.filter { it.file.name !in disabled }
val navigation = remember(manage, online, visible.map { it.file.name }) { ListNavigation() }
    val listState = rememberLazyListState()
    KeepSelectionVisible(navigation, listState)
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.widthIn(min = 320.dp, max = 560.dp)
                .dialogListKeys(navigation, if (online) 0 else visible.size) { i ->
                    val plugin = visible[i]
                    if (manage) onToggleDisabled(plugin, plugin.file.name !in disabled)
                    else if (pluginScopeAllows(plugin.scope, context, hasSelection)) onSelect(plugin)
                },
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        tr(if (online) "plugins.onlineTitle" else if (manage) "editor.pluginsManageTitle" else "editor.pluginsTitle"),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (online) {
                        TextButton(onClick = { online = false }) { Text(tr("plugins.onlineBack")) }
                    } else if (plugins.isNotEmpty() && !manageOnly) {
                        if (manage) {
                            TextButton(onClick = { manage = false }) { Text(tr("editor.pluginsManageDone")) }
                        } else {
                            IconButton(onClick = { manage = true }) {
                                Icon(Icons.Filled.Settings, contentDescription = tr("editor.pluginsManage"))
                            }
                        }
                    }
                }
                if (subtitle != null && !online) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall)
                }
                if (online) {
                    OnlinePlugins(plugins, onInstall, onUpdate)
                } else if (plugins.isEmpty()) {
                    Text(tr("editor.pluginsEmpty"), modifier = Modifier.padding(top = 12.dp))
                } else if (visible.isEmpty()) {
                    Text(tr("editor.pluginsAllDisabled"), modifier = Modifier.padding(top = 12.dp))
                } else {
                    ScrollList(Modifier.fillMaxWidth().height(240.dp).padding(top = 8.dp), listState) {
                        itemsIndexed(visible, key = { _, p -> p.file.absolutePath }) { rowIndex, plugin ->
                            val enabled = plugin.file.name !in disabled
                            val allowed = manage || pluginScopeAllows(plugin.scope, context, hasSelection)
                            val reason = if (allowed) null
                            else tr(
                                when (plugin.scope) {
                                    SCOPE_REPOSITORY -> "plugins.needsRepo"
                                    SCOPE_SELECTION -> "plugins.needsSelection"
                                    else -> "plugins.needsNote"
                                },
                            )
                            ListItem(
                                headlineContent = {
                                    Text(plugin.displayName, color = if (allowed) Color.Unspecified else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
                                },
                                supportingContent = if (manage || plugin.needsNewerApp) ({
                                    Column {
                                        if (manage) Text(plugin.file.name)
                                        if (plugin.needsNewerApp) Text(tr("plugins.needsNewerAppShort"), color = MaterialTheme.colorScheme.error)
                                    }
                                }) else reason?.let { { Text(it) } },
                                leadingContent = colors[plugin.file.name]?.let { hex ->
                                    { PluginDot(hex, if (manage) ({ onColorChange(plugin, nextSwatch(hex)) }) else null) }
                                } ?: if (manage) ({ PluginDot(null) { onColorChange(plugin, nextSwatch(null)) } }) else null,
                                trailingContent = if (manage) ({
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val names = sorted.map { it.file.name }
                                        val index = names.indexOf(plugin.file.name)
                                        fun move(delta: Int) {
                                            val reordered = names.toMutableList()
                                            reordered.add(index + delta, reordered.removeAt(index))
                                            onReorder(reordered)
                                        }
                                        IconButton(onClick = { move(-1) }, enabled = index > 0) {
                                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = tr("editor.pluginsMoveUp"))
                                        }
                                        IconButton(onClick = { move(1) }, enabled = index < names.lastIndex) {
                                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr("editor.pluginsMoveDown"))
                                        }
                                        if (plugin.hasOptions) {
                                            TextButton(onClick = { onOptions(plugin) }) { Text(tr("plugins.options")) }
                                        }
                                        Checkbox(checked = enabled, onCheckedChange = { onToggleDisabled(plugin, !it) })
                                        IconButton(onClick = { pendingRemove = plugin }) {
                                            Icon(Icons.Filled.Delete, contentDescription = tr("plugins.remove"))
                                        }
                                    }
                                }) else null,
                                colors = rowColors(rowIndex == navigation.selected),
                                modifier = Modifier.clickable {
                                    if (manage) onToggleDisabled(plugin, enabled) else if (allowed) onSelect(plugin)
                                },
                            )
                        }
                    }
                }
                if (!online && manage) {
                    Row {
                        TextButton(onClick = onStartupList) { Text(tr("plugins.startup")) }
                        TextButton(onClick = onCreateList) { Text(tr("plugins.onCreateList")) }
                    }
                }
                if (!online && (manage || plugins.isEmpty())) {
                    TextButton(onClick = { online = true }) { Text(tr("plugins.searchOnline")) }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(tr(if (manageOnly) "common.close" else "editor.backupRestoreCancel")) }
                }
            }
        }
    }
    pendingRemove?.let { plugin ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text(tr("plugins.removeTitle")) },
            text = { Text(tr("plugins.removeConfirm", plugin.displayName, plugin.file.absolutePath)) },
            confirmButton = {
                TextButton(onClick = { pendingRemove = null; onRemove(plugin) }) { Text(tr("plugins.remove")) }
            },
            dismissButton = { TextButton(onClick = { pendingRemove = null }) { Text(tr("editor.backupRestoreCancel")) } },
        )
    }
}

/** Couleur suivante dans la palette : aucune -> 8 teintes -> aucune. */
private fun nextSwatch(current: String?): String? =
    REPOSITORY_COLOR_SWATCHES.getOrNull((current?.let { REPOSITORY_COLOR_SWATCHES.indexOf(it) } ?: -1) + 1)

/** Puce de couleur ; [hex] `null` = contour vide (mode gérer, pour en choisir une). */
@Composable
private fun PluginDot(hex: String?, onClick: (() -> Unit)? = null) {
    val base = Modifier.size(20.dp).clip(CircleShape)
    val shaped = if (hex != null) base.background(Color(0xFF000000L.toInt() or hex.removePrefix("#").toLong(16).toInt()))
    else base.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
    Box(if (onClick != null) shaped.clickable(onClick = onClick) else shaped)
}
