package com.zettelium.app.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.zettelium.app.data.storage.FileRepositoryAccess
import com.zettelium.app.i18n.Strings
import com.zettelium.app.i18n.tr
import com.zettelium.app.plugin.PluginHost
import com.zettelium.app.plugin.PluginOutcome
import com.zettelium.app.plugin.PluginSettings
import com.zettelium.app.plugin.RunningTimer
import com.zettelium.app.plugin.openPluginHtmlPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Greffons de la liste "au démarrage" (zettelium.json), lancés dans l'ordre sans note : seuls les
 * résultats message, image, page et minuteur sont gardés.
 */
fun startupPluginOutcomes(state: ZetteliumAppState): List<PluginOutcome> {
    val base = pluginsManagementRepository(state) ?: return emptyList()
    val settings = PluginSettings.read(pluginSettingsRoot(state, base))
    if (settings.startup.isEmpty()) return emptyList()
    val local = FileRepositoryAccess.listPluginFiles(File(base.rootPath))
    val shared = state.config.globalPluginsRepositoryId?.takeIf { it != base.id }?.let { state.repositoryById(it) }
    val localNames = local.map { it.name }.toSet()
    val all = local + shared?.let { FileRepositoryAccess.listPluginFiles(File(it.rootPath)) }.orEmpty().filter { it.name !in localNames }
    return settings.startup.mapNotNull { name ->
        val file = all.firstOrNull { it.name == name }?.takeIf { name !in state.config.disabledPlugins } ?: return@mapNotNull null
        val source = runCatching { FileRepositoryAccess.readNote(file) }.getOrNull() ?: return@mapNotNull null
        PluginHost.runAction(source, "", 0, "", "", Strings.currentLocale.language, "", settings.options[name].orEmpty(), state.config.markupPreference)
            ?.let { if (it == PluginOutcome.NeedsNewerApp) PluginOutcome.Message(needsNewerAppMessage(source, name)) else it }
            ?.takeIf { it is PluginOutcome.Message || it is PluginOutcome.Display || it is PluginOutcome.Html || it is PluginOutcome.Timer }
    }
}

/** Lance les greffons de démarrage une fois, puis présente leurs résultats l'un après l'autre. */
@Composable
fun StartupPlugins(state: ZetteliumAppState) {
    var queue by remember { mutableStateOf<List<PluginOutcome>>(emptyList()) }
    LaunchedEffect(Unit) { queue = withContext(Dispatchers.IO) { startupPluginOutcomes(state) } }
    val next = { queue = queue.drop(1) }
    when (val head = queue.firstOrNull()) {
        is PluginOutcome.Message -> AlertDialog(
            onDismissRequest = next,
            text = { Text(head.text) },
            confirmButton = { TextButton(onClick = next) { Text(tr("common.close")) } },
        )
        is PluginOutcome.Display -> PluginDisplayDialog(display = head, onDismiss = next)
        is PluginOutcome.Html -> LaunchedEffect(head) { openPluginHtmlPage(head.title, head.html); next() }
        is PluginOutcome.Timer -> LaunchedEffect(head) {
            val now = System.currentTimeMillis()
            state.timerNow = now
            state.timerFlashUntil = 0
            state.pluginTimer = RunningTimer(head.spec, now)
            next()
        }
        else -> {}
    }
}
