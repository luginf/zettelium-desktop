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
        templates = config.templatePlugins,
        onToggleTemplate = { plugin, on ->
            val name = plugin.file.name
            state.updateConfig { it.copy(templatePlugins = if (on) it.templatePlugins + name else it.templatePlugins - name) }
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
                    it.copy(disabledPlugins = it.disabledPlugins - name, templatePlugins = it.templatePlugins - name, pluginOrder = it.pluginOrder - name, pluginColors = it.pluginColors - name)
                }
            }
            reload()
        },
        onDismiss = onDismiss,
        manageOnly = manageOnly,
        subtitle = subtitle,
    )
}

/**
 * Contenu initial d'une nouvelle note : les greffons cochés "à la création" (actifs), dans l'ordre du
 * gestionnaire, appliqués à la suite sur un texte vide. Seuls les résultats texte comptent.
 * Renvoie (texte, ligne du curseur).
 */
fun newNoteTemplate(state: ZetteliumAppState, repo: com.zettelium.app.data.Repository, noteName: String): Pair<String, Int> {
    val config = state.config
    if (config.templatePlugins.isEmpty()) return "" to 0
    val local = FileRepositoryAccess.listPluginFiles(File(repo.rootPath))
    val globalRepo = config.globalPluginsRepositoryId?.takeIf { it != repo.id }?.let { state.repositoryById(it) }
    val localNames = local.map { it.name }.toSet()
    val all = local + (globalRepo?.let { FileRepositoryAccess.listPluginFiles(File(it.rootPath)) }.orEmpty().filter { it.name !in localNames })
    val files = all
        .filter { it.name in config.templatePlugins && it.name !in config.disabledPlugins }
        .sortedBy { config.pluginOrder.indexOf(it.name).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE }
    var text = ""
    var cursor = 0
    for (file in files) {
        val source = runCatching { FileRepositoryAccess.readNote(file) }.getOrNull() ?: continue
        val outcome = PluginHost.runAction(source, text, text.length, "", "", Strings.currentLocale.language, noteName) as? com.zettelium.app.plugin.PluginOutcome.Replace ?: continue
        val (stripped, at) = com.zettelium.app.plugin.stripPluginCursorMarker(outcome.text, outcome.text.length)
        text = stripped
        cursor = at
    }
    return text to text.take(cursor).count { it == '\n' }
}

/** Écrit la nouvelle note [file] (modèle compris) et prépare la ligne initiale du curseur. */
fun writeNewNote(state: ZetteliumAppState, repo: com.zettelium.app.data.Repository, file: File) {
    val (text, line) = newNoteTemplate(state, repo, FileRepositoryAccess.baseName(file.name))
    FileRepositoryAccess.writeNote(file, text)
    if (line > 0) state.setLastOpened(repo.id, FileRepositoryAccess.relativePath(File(repo.rootPath), file), line)
}
