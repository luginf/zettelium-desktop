package com.zettelium.app.ui

import androidx.compose.runtime.Composable
import com.zettelium.app.data.storage.FileRepositoryAccess
import com.zettelium.app.i18n.Strings
import com.zettelium.app.plugin.PluginEntry
import com.zettelium.app.plugin.PluginHost
import java.io.File

/** Nom affiché de chaque fichier de greffon (repli : nom du fichier). */
fun readPluginEntries(files: List<File>): List<PluginEntry> = files.map { pluginFile ->
    val source = runCatching { FileRepositoryAccess.readNote(pluginFile) }.getOrNull()
    PluginEntry(pluginFile, source?.let { PluginHost.readName(it, Strings.currentLocale.language) } ?: pluginFile.name)
}

/** Dépôt géré depuis les réglages : greffons partagés, sinon dernier dépôt ouvert, sinon le premier. */
fun pluginsManagementRepository(state: ZetteliumAppState) = state.config.let { c ->
    c.globalPluginsRepositoryId?.let { state.repositoryById(it) }
        ?: (c.lastRepositoryId ?: c.lastOpenedRepositoryId)?.let { state.repositoryById(it) }
        ?: c.repositories.firstOrNull()
}

/** [PluginRunDialog] relié à la configuration ; [reload] relit la liste après installation ou retrait. */
@Composable
fun PluginsDialog(
    state: ZetteliumAppState,
    plugins: List<PluginEntry>,
    installRoot: File,
    reload: () -> Unit,
    onSelect: (PluginEntry) -> Unit,
    onDismiss: () -> Unit,
    manageOnly: Boolean = false,
    subtitle: String? = null,
) {
    val config = state.config
    PluginRunDialog(
        plugins = plugins,
        disabled = config.disabledPlugins,
        onToggleDisabled = { plugin, off ->
            val name = plugin.file.name
            state.updateConfig { it.copy(disabledPlugins = if (off) it.disabledPlugins + name else it.disabledPlugins - name) }
        },
        order = config.pluginOrder,
        onReorder = { order -> state.updateConfig { it.copy(pluginOrder = order) } },
        colors = config.pluginColors,
        onColorChange = { plugin, hex ->
            state.updateConfig { it.copy(pluginColors = if (hex == null) it.pluginColors - plugin.file.name else it.pluginColors + (plugin.file.name to hex)) }
        },
        onSelect = onSelect,
        onInstall = { plugin -> FileRepositoryAccess.installPlugin(installRoot, plugin.fileName, plugin.source).also { if (it) reload() } },
        // Remplace le fichier existant de ce nom (dépôt courant ou partagé).
        onUpdate = { remote ->
            val target = plugins.firstOrNull { it.file.name == remote.fileName }?.file
            target != null && runCatching { FileRepositoryAccess.writeNote(target, remote.source) }.isSuccess
        },
        // Réglages du fichier oubliés : une réinstallation repart à zéro.
        onRemove = { plugin ->
            if (FileRepositoryAccess.deleteNote(plugin.file)) {
                val name = plugin.file.name
                state.updateConfig {
                    it.copy(disabledPlugins = it.disabledPlugins - name, pluginOrder = it.pluginOrder - name, pluginColors = it.pluginColors - name)
                }
            }
            reload()
        },
        onDismiss = onDismiss,
        manageOnly = manageOnly,
        subtitle = subtitle,
    )
}
