package com.zettelium.app.ui

import com.zettelium.app.i18n.tr
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.focusable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding

/**
 * Racine de l'UI — dispatche vers l'écran courant de [ZetteliumAppState]. Pas de
 * bibliothèque de navigation (Compose Desktop n'a pas d'équivalent direct de
 * `androidx.navigation.compose` utilisé côté Android) : un simple `when` sur un état scellé.
 *
 * [state] est créé par l'appelant (`Main.kt`, `remember { ZetteliumAppState() }`), PAS ici
 * via un `remember` interne — `Main.kt` a besoin de la MÊME instance pour son propre
 * garde-fou "enregistrer avant de quitter" au niveau fenêtre (`hasUnsavedChanges`/
 * `saveCurrentEditor`, voir `AppState.kt`), une instance créée à l'intérieur de cette
 * fonction ne serait pas accessible depuis `Window(onCloseRequest = ...)`.
 */
@Composable
fun ZetteliumApp(state: ZetteliumAppState, onTitleChange: (String) -> Unit) {
    LaunchedEffect(state.screen, state.config) {
        val title = when (val screen = state.screen) {
            is Screen.RepositoryList -> "Zettelium"
            is Screen.Browser -> {
                val repo = state.repositoryById(screen.repositoryId)
                "Zettelium - ${repo?.displayName ?: "?"}${if (screen.relativeDir.isNotEmpty()) "/${screen.relativeDir}" else ""}"
            }
            is Screen.Editor -> "Zettelium - ${screen.relativePath}" +
                if (screen.repositoryId == EXTERNAL_REPOSITORY_ID) " (${state.externalRoot})" else ""
            is Screen.Search -> "Zettelium - ${tr("search.title")}"
            is Screen.Settings -> "Zettelium - ${tr("settings.title")}"
            is Screen.EditorThemes -> "Zettelium - ${tr("scheme.listTitle")}"
            is Screen.Help -> "Zettelium - ${tr("help.title")}"
        }
        onTitleChange(title)
    }

    LaunchedEffect(state.screen) {
        when (val screen = state.screen) {
            is Screen.Browser -> state.rememberRepository(screen.repositoryId)
            is Screen.Editor -> if (screen.repositoryId != EXTERNAL_REPOSITORY_ID) state.rememberRepository(screen.repositoryId)
            else -> {}
        }
        if (state.screen !is Screen.Editor) state.distractionFree = false
    }

    PluginTimerTicker(state)
    StartupPlugins(state)
    state.notice?.let { message ->
        AlertDialog(
            onDismissRequest = { state.notice = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { state.notice = null }) { Text(tr("common.close")) } },
        )
    }
    GlobalPlugins(state)

    when (val screen = state.screen) {
        is Screen.RepositoryList -> KeyboardTarget(state) { RepositoryPickerScreen(state) }
        is Screen.Browser -> KeyboardTarget(state) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) { BrowserScreen(state, screen) }
                EditorTabBar(state, null, showNew = false)
            }
        }
        is Screen.Editor -> KeyboardTarget(state) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) { EditorScreen(state, screen) }
                if (screen.repositoryId != EXTERNAL_REPOSITORY_ID && !state.distractionFree) {
                    EditorTabBar(state, EditorTab(screen.repositoryId, screen.relativePath), showNew = true)
                }
            }
        }
        is Screen.Search -> SearchScreen(state, screen)
        is Screen.Settings -> SettingsScreen(state)
        is Screen.EditorThemes -> EditorThemesScreen(state)
        is Screen.Help -> HelpScreen(state)
    }

    // Hors de l'éditeur (qui a sa propre barre), le minuteur flotte en bas à droite.
    if (state.screen !is Screen.Editor && state.pluginTimer != null) {
        val aboveTabs = if (state.screen is Screen.Browser && state.openTabs.isNotEmpty()) 44.dp else 0.dp
        Box(Modifier.fillMaxSize().padding(12.dp).padding(bottom = aboveTabs), contentAlignment = Alignment.BottomEnd) {
            PluginTimerChip(state, onInsert = {})
        }
    }
}

/** Sans élément actif, Compose ne reçoit aucune touche : l'écran reprend alors le focus (raccourcis). */
@Composable
private fun KeyboardTarget(state: ZetteliumAppState, content: @Composable () -> Unit) {
    val requester = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(hasFocus) { if (!hasFocus) requester.requestFocus() }
    Box(
        Modifier.fillMaxSize().onPreviewKeyEvent { state.listKeyHandler?.invoke(it) == true }
            .focusRequester(requester).onFocusChanged { hasFocus = it.hasFocus }.focusable(),
    ) { content() }
}
