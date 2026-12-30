package com.zettelium.app.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.zettelium.app.data.Repository
import com.zettelium.app.data.storage.FileRepositoryAccess
import com.zettelium.app.i18n.Strings
import com.zettelium.app.i18n.tr
import com.zettelium.app.plugin.PluginChoice
import com.zettelium.app.plugin.PluginApi
import com.zettelium.app.plugin.PluginEntry
import com.zettelium.app.plugin.PluginHost
import com.zettelium.app.plugin.PluginOutcome
import com.zettelium.app.plugin.PluginSettings
import com.zettelium.app.plugin.RunningTimer
import com.zettelium.app.plugin.SCOPE_GLOBAL
import com.zettelium.app.plugin.SCOPE_REPOSITORY
import com.zettelium.app.plugin.openPluginHtmlPage
import com.zettelium.app.plugin.pluginScopeAllows
import java.io.File

/** Où l'on se trouve hors de l'éditeur : un dépôt (liste, recherche) ou nulle part. */
private data class PluginPlace(val repo: Repository, val context: String, val folder: String)

private fun pluginPlace(state: ZetteliumAppState): PluginPlace? {
    val (id, folder) = when (val screen = state.screen) {
        is Screen.Browser -> screen.repositoryId to screen.relativeDir
        is Screen.Search -> screen.repositoryId to ""
        else -> null to ""
    }
    val here = id?.let { state.repositoryById(it) }
    if (here != null) return PluginPlace(here, SCOPE_REPOSITORY, folder)
    return pluginsManagementRepository(state)?.let { PluginPlace(it, SCOPE_GLOBAL, "") }
}

/**
 * Greffons sans note ouverte : liste, choix et résultats. Aucun texte à remplacer ici, seuls les
 * greffons applicables (`Plugin.scope`) sont lançables. L'éditeur d'une note garde les siens.
 */
@Composable
fun GlobalPlugins(state: ZetteliumAppState) {
    var message by remember { mutableStateOf<String?>(null) }
    var choicePending by remember { mutableStateOf<Pair<PluginEntry, List<PluginChoice>>?>(null) }
    var display by remember { mutableStateOf<PluginOutcome.Display?>(null) }
    var newNote by remember { mutableStateOf<Pair<PluginPlace, TextFieldValue>?>(null) }
    var reload by remember { mutableStateOf(0) }
    val place = remember(state.showPlugins, state.screen) { if (state.showPlugins) pluginPlace(state) else null }
    SideEffect {
        state.pluginOverlay = state.showPlugins || message != null || choicePending != null || display != null || newNote != null
    }

    fun options(plugin: PluginEntry, at: PluginPlace) =
        PluginSettings.read(pluginSettingsRoot(state, at.repo)).options[plugin.file.name].orEmpty()

    fun run(plugin: PluginEntry, at: PluginPlace, choice: String) {
        state.showPlugins = false
        choicePending = null
        if (!pluginScopeAllows(plugin.scope, at.context)) return
        val source = runCatching { FileRepositoryAccess.readNote(plugin.file) }.getOrNull() ?: return
        val selected = if (!PluginHost.usesClipboard(source)) "" else runCatching {
            java.awt.Toolkit.getDefaultToolkit().systemClipboard.getData(java.awt.datatransfer.DataFlavor.stringFlavor) as? String
        }.getOrNull().orEmpty()
        when (val outcome = PluginHost.runAction(source, "", 0, selected, choice, Strings.currentLocale.language, "", options(plugin, at), state.config.markupPreference)) {
            null -> message = tr("editor.pluginFailed")
            PluginOutcome.NeedsNewerApp -> message = tr("plugins.needsNewerApp", plugin.displayName)
            is PluginOutcome.Message -> message = outcome.text
            is PluginOutcome.Timer -> {
                val now = System.currentTimeMillis()
                state.timerNow = now
                state.timerFlashUntil = 0
                state.pluginTimer = RunningTimer(outcome.spec, now)
            }
            is PluginOutcome.Display -> display = outcome
            is PluginOutcome.Html -> if (!openPluginHtmlPage(outcome.title, outcome.html)) message = tr("editor.pluginBrowserFailed")
            is PluginOutcome.NewNote -> if (at.context != SCOPE_REPOSITORY) message = tr("plugins.needsRepo") else {
                val dir = File(at.repo.rootPath, at.folder)
                val name = FileRepositoryAccess.freeNoteName(dir, outcome.name, state.config.noteExtensions)
                newNote = at to TextFieldValue(name, TextRange(outcome.selectStart.coerceAtMost(name.length), name.length))
            }
            is PluginOutcome.RenameImages, is PluginOutcome.Replace -> message = tr("plugins.needsNote")
        }
    }

    if (state.showPlugins) {
        if (place == null) {
            AlertDialog(
                onDismissRequest = { state.showPlugins = false },
                text = { Text(tr("plugins.noRepository")) },
                confirmButton = { TextButton(onClick = { state.showPlugins = false }) { Text(tr("common.close")) } },
            )
        } else {
            val entries = remember(place, reload) { readPluginEntries(collectPluginFiles(state, place.repo)) }
            val shared = state.config.globalPluginsRepositoryId?.let { state.repositoryById(it) }
            PluginsDialog(
                state = state,
                repo = place.repo,
                plugins = entries,
                installRoot = File((shared ?: place.repo).rootPath),
                reload = { reload++ },
                onSelect = { plugin ->
                    val source = runCatching { FileRepositoryAccess.readNote(plugin.file) }.getOrNull()
                    val choices = source?.takeIf { !PluginApi.needsNewerApp(it) }?.let { PluginHost.readChoices(it, Strings.currentLocale.language, options(plugin, place)) }.orEmpty()
                    if (choices.size <= 1) run(plugin, place, choices.firstOrNull()?.id.orEmpty())
                    else { state.showPlugins = false; choicePending = plugin to choices }
                },
                onDismiss = { state.showPlugins = false },
                subtitle = if (place.context == SCOPE_GLOBAL) tr("plugins.repository", place.repo.displayName) else null,
                context = place.context,
            )
        }
    }
    choicePending?.let { (plugin, choices) ->
        PluginChoiceDialog(
            title = plugin.displayName,
            choices = choices,
            onSelect = { choice -> pluginPlace(state)?.let { run(plugin, it, choice.id) } },
            onDismiss = { choicePending = null },
        )
    }
    message?.let { text ->
        AlertDialog(
            onDismissRequest = { message = null },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text(tr("common.close")) } },
        )
    }
    display?.let { PluginDisplayDialog(display = it, onDismiss = { display = null }) }
    newNote?.let { (at, initial) ->
        NewNoteDialog(
            initial = initial,
            onCreate = { typed ->
                newNote = null
                val name = FileRepositoryAccess.ensureExtension(typed, state.config.noteExtensions)
                val root = File(at.repo.rootPath)
                val target = File(File(root, at.folder), name)
                if (target.exists()) message = tr("browser.duplicateExists", name)
                else {
                    writeNewNote(state, at.repo, target)
                    state.indexer.indexNote(at.repo, target, state.config.idPattern)
                    state.openNoteInTab(at.repo.id, FileRepositoryAccess.relativePath(root, target))
                }
            },
            onDismiss = { newNote = null },
        )
    }
}
