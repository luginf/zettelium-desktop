package com.zettelium.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zettelium.app.i18n.Strings
import com.zettelium.app.i18n.tr
import androidx.compose.material3.AlertDialog
import com.zettelium.app.data.storage.FileRepositoryAccess
import com.zettelium.app.plugin.PluginCatalog
import com.zettelium.app.plugin.PluginEntry
import com.zettelium.app.plugin.PluginVersion
import com.zettelium.app.plugin.PluginApi
import com.zettelium.app.plugin.RemotePlugin
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Greffons publiés en ligne ; [installed] = greffons présents (nom de fichier = déjà installé).
@Composable
fun OnlinePlugins(installed: List<PluginEntry>, onInstall: (RemotePlugin) -> Boolean, onUpdate: (RemotePlugin) -> Boolean) {
    var result by remember { mutableStateOf<Result<List<RemotePlugin>>?>(null) }
    var failed by remember { mutableStateOf(false) }
    // Nom de fichier -> source locale, relue avec la liste.
    var local by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var pendingUpdate by remember { mutableStateOf<RemotePlugin?>(null) }
    var pendingAll by remember { mutableStateOf<List<RemotePlugin>>(emptyList()) }
    LaunchedEffect(Unit) {
        val lang = Strings.currentLocale.language
        result = withContext(Dispatchers.IO) {
            local = installed.associate { it.file.name to runCatching { FileRepositoryAccess.readNote(it.file) }.getOrDefault("") }
            runCatching { PluginCatalog.fetch(lang) }
        }
    }
    val plugins = result?.getOrNull()
    val status = when {
        result == null -> "plugins.onlineLoading"
        plugins == null -> "plugins.onlineError"
        failed -> "plugins.onlineInstallFailed"
        else -> null
    }
    if (status != null) Text(tr(status), Modifier.padding(top = 12.dp))
    if (plugins != null) {
        val updatable = plugins.filter { p ->
            local[p.fileName]?.let { PluginVersion.updateAvailable(it, p.source) } == true && !PluginApi.needsNewerApp(p.source)
        }
        if (updatable.isNotEmpty()) {
            TextButton(onClick = { pendingAll = updatable }) { Text(tr("plugins.updateAll", updatable.size.toString())) }
        }
        ScrollList(Modifier.fillMaxWidth().height(360.dp).padding(top = 8.dp)) {
            items(plugins, key = { it.fileName }) { plugin ->
                ListItem(
                    headlineContent = { Text(plugin.name) },
                    supportingContent = {
                        val file = listOfNotNull(plugin.fileName, PluginVersion.read(plugin.source)).joinToString("  ")
                        Text(if (plugin.description.isEmpty()) file else plugin.description + "\n" + file)
                    },
                    trailingContent = {
                        val localSource = local[plugin.fileName]
                        when {
                            // Ni installation ni mise à jour : la copie locale, qui marche, est gardée.
                            localSource?.replace("\r\n", "\n") != plugin.source.replace("\r\n", "\n") && PluginApi.needsNewerApp(plugin.source) ->
                                Text(tr("plugins.needsNewerAppShort"), Modifier.widthIn(max = 160.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            localSource == null ->
                                TextButton(onClick = { failed = !onInstall(plugin) }) { Text(tr("plugins.onlineInstall")) }
                            PluginVersion.updateAvailable(localSource, plugin.source) ->
                                TextButton(onClick = { pendingUpdate = plugin }) { Text(tr("plugins.onlineUpdate")) }
                            else -> Text(tr("plugins.onlineInstalled"))
                        }
                    },
                )
            }
        }
    }
    if (pendingAll.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { pendingAll = emptyList() },
            title = { Text(tr("plugins.updateAll", pendingAll.size.toString())) },
            text = { Text(tr("plugins.updateAllConfirm") + "\n\n" + pendingAll.joinToString("\n") { it.fileName }) },
            confirmButton = {
                TextButton(onClick = {
                    val targets = pendingAll
                    pendingAll = emptyList()
                    failed = false
                    targets.forEach { if (onUpdate(it)) local = local + (it.fileName to it.source) else failed = true }
                }) { Text(tr("plugins.onlineUpdate")) }
            },
            dismissButton = { TextButton(onClick = { pendingAll = emptyList() }) { Text(tr("editor.backupRestoreCancel")) } },
        )
    }
    pendingUpdate?.let { plugin ->
        AlertDialog(
            onDismissRequest = { pendingUpdate = null },
            title = { Text(tr("plugins.updateTitle")) },
            text = { Text(tr("plugins.updateConfirm", plugin.fileName, PluginVersion.read(plugin.source) ?: "?", local[plugin.fileName]?.let { PluginVersion.read(it) } ?: "?")) },
            confirmButton = {
                TextButton(onClick = {
                    pendingUpdate = null
                    if (onUpdate(plugin)) local = local + (plugin.fileName to plugin.source) else failed = true
                }) { Text(tr("plugins.onlineUpdate")) }
            },
            dismissButton = { TextButton(onClick = { pendingUpdate = null }) { Text(tr("editor.backupRestoreCancel")) } },
        )
    }
}
