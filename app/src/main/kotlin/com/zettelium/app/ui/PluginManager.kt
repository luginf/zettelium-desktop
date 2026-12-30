package com.zettelium.app.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.zettelium.app.i18n.tr
import com.zettelium.app.plugin.PluginSettings
import com.zettelium.app.data.storage.FileRepositoryAccess
import com.zettelium.app.i18n.Strings
import com.zettelium.app.plugin.PluginApi
import com.zettelium.app.plugin.PluginEntry
import com.zettelium.app.plugin.PluginOutcome
import com.zettelium.app.plugin.PluginHost
import java.io.File

/** Nom affiché (repli : nom du fichier), champ d'application et options de chaque greffon. */
fun readPluginEntries(files: List<File>): List<PluginEntry> = files.map { pluginFile ->
    val source = runCatching { FileRepositoryAccess.readNote(pluginFile) }.getOrNull()
    val info = source?.let { PluginHost.readInfo(it, Strings.currentLocale.language) }
    PluginEntry(
        pluginFile,
        info?.name ?: pluginFile.name,
        hasOptions = info?.hasOptions == true,
        needsNewerApp = source != null && PluginApi.needsNewerApp(source),
        scope = info?.scope ?: com.zettelium.app.plugin.SCOPE_NOTE,
    )
}

/** Greffons de [repo] puis du dépôt partagé ([repo] prioritaire en cas de nom identique). */
fun collectPluginFiles(state: ZetteliumAppState, repo: com.zettelium.app.data.Repository): List<File> {
    val local = FileRepositoryAccess.listPluginFiles(File(repo.rootPath))
    val globalId = state.config.globalPluginsRepositoryId?.takeIf { it != repo.id } ?: return local
    val shared = state.repositoryById(globalId) ?: return local
    val localNames = local.map { it.name }.toSet()
    return (local + FileRepositoryAccess.listPluginFiles(File(shared.rootPath)).filter { it.name !in localNames })
        .sortedBy { it.name.lowercase() }
}

/** "Mettez à jour Zettelium", avec le nom du greffon. */
fun needsNewerAppMessage(source: String, fileName: String): String =
    tr("plugins.needsNewerApp", PluginHost.readName(source, Strings.currentLocale.language) ?: fileName)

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
    repo: com.zettelium.app.data.Repository,
    plugins: List<PluginEntry>,
    installRoot: File,
    reload: () -> Unit,
    onSelect: (PluginEntry) -> Unit,
    onDismiss: () -> Unit,
    manageOnly: Boolean = false,
    subtitle: String? = null,
    context: String = com.zettelium.app.plugin.SCOPE_NOTE,
    hasSelection: Boolean = false,
) {
    val config = state.config
    val home = pluginSettingsRoot(state, repo)
    var settings by remember(home) { mutableStateOf(PluginSettings.read(home)) }
    var listKind by remember { mutableStateOf<String?>(null) }
    var optionsFor by remember { mutableStateOf<PluginEntry?>(null) }
    var failure by remember { mutableStateOf(false) }
    fun save(updated: PluginSettings) {
        if (PluginSettings.write(home, updated)) settings = updated else failure = true
    }
    PluginRunDialog(
        plugins = plugins,
        disabled = config.disabledPlugins,
        onToggleDisabled = { plugin, off ->
            val name = plugin.file.name
            state.updateConfig { it.copy(disabledPlugins = if (off) it.disabledPlugins + name else it.disabledPlugins - name) }
        },
        onOptions = { optionsFor = it },
        onStartupList = { listKind = "startup" },
        onCreateList = { listKind = "onCreate" },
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
                val cleaned = settings.without(name)
                if (cleaned != settings) save(cleaned)
            }
            reload()
        },
        onDismiss = onDismiss,
        manageOnly = manageOnly,
        subtitle = subtitle,
        context = context,
        hasSelection = hasSelection,
    )
    listKind?.let { kind ->
        val startup = kind == "startup"
        PluginListDialog(
            title = tr(if (startup) "plugins.startup" else "plugins.onCreateList"),
            hint = tr(if (startup) "plugins.startupHint" else "plugins.onCreateHint"),
            names = if (startup) settings.startup else settings.onCreate,
            available = plugins,
            onChange = { names -> save(if (startup) settings.copy(startup = names) else settings.copy(onCreate = names)) },
            onDismiss = { listKind = null },
        )
    }
    optionsFor?.let { plugin ->
        val source = remember(plugin) { runCatching { FileRepositoryAccess.readNote(plugin.file) }.getOrNull() }
        val declared = remember(plugin) { source?.let { PluginHost.readOptions(it, Strings.currentLocale.language) }.orEmpty() }
        if (declared.isEmpty()) optionsFor = null else PluginOptionsDialog(
            title = tr("plugins.optionsTitle", plugin.displayName),
            options = declared,
            saved = settings.options[plugin.file.name].orEmpty(),
            onSave = { values -> save(settings.withOptions(plugin.file.name, values)); optionsFor = null },
            onDismiss = { optionsFor = null },
        )
    }
    if (failure) {
        AlertDialog(
            onDismissRequest = { failure = false },
            text = { Text(tr("plugins.settingsFailed")) },
            confirmButton = { TextButton(onClick = { failure = false }) { Text(tr("common.close")) } },
        )
    }
}

/** Dossier dont le `zettelium.json` porte les réglages des greffons : dépôt de greffons partagés, sinon [repo]. */
fun pluginSettingsRoot(state: ZetteliumAppState, repo: com.zettelium.app.data.Repository): File =
    File((state.config.globalPluginsRepositoryId?.let { state.repositoryById(it) } ?: repo).rootPath)

/**
 * Contenu initial d'une nouvelle note : les greffons de la liste "à la création" (zettelium.json),
 * dans l'ordre de cette liste, actifs seulement, appliqués à la suite sur un texte vide. Seuls les
 * résultats texte comptent. Renvoie (texte, ligne du curseur).
 */
fun newNoteTemplate(state: ZetteliumAppState, repo: com.zettelium.app.data.Repository, noteName: String): Pair<String, Int> {
    val config = state.config
    val settings = PluginSettings.read(pluginSettingsRoot(state, repo))
    if (settings.onCreate.isEmpty()) return "" to 0
    val local = FileRepositoryAccess.listPluginFiles(File(repo.rootPath))
    val globalRepo = config.globalPluginsRepositoryId?.takeIf { it != repo.id }?.let { state.repositoryById(it) }
    val localNames = local.map { it.name }.toSet()
    val all = local + (globalRepo?.let { FileRepositoryAccess.listPluginFiles(File(it.rootPath)) }.orEmpty().filter { it.name !in localNames })
    var text = ""
    var cursor = 0
    for (name in settings.onCreate) {
        val file = all.firstOrNull { it.name == name } ?: continue
        if (name in config.disabledPlugins) continue
        val source = runCatching { FileRepositoryAccess.readNote(file) }.getOrNull() ?: continue
        val outcome = PluginHost.runAction(
            source, text, text.length, "", "", Strings.currentLocale.language, noteName, settings.options[name].orEmpty(), config.markupPreference,
        )
        // La note est créée quand même, sans l'apport de ce greffon.
        if (outcome == PluginOutcome.NeedsNewerApp) state.notice = needsNewerAppMessage(source, name)
        if (outcome !is PluginOutcome.Replace) continue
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
