package com.zettelium.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.zettelium.app.i18n.tr
import com.zettelium.app.ui.KeyChord
import com.zettelium.app.ui.ZetteliumApp
import com.zettelium.app.ui.ZetteliumAppState
import com.zettelium.app.ui.ZetteliumTheme
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent

// TEMPORAIRE (diagnostic démarrage à froid round 2, à retirer une fois lu) : le round
// précédent instrumentait jusqu'à "premier contenu composé" (~1s en cache chaud), mais
// l'utilisateur mesure ~5s de façon stable, chaud ou froid — donc un coût supplémentaire
// STABLE (pas lié au cache disque) se cache entre la composition et la fenêtre réellement
// visible/peinte. Trois points supplémentaires : la première "frame" demandée par Compose
// (`withFrameNanos`, plus proche du rendu réel que la composition), et l'évènement AWT
// `windowOpened` (le système d'exploitation considère la fenêtre visible).
private val appStartNanos = System.nanoTime()

private fun logPerf(label: String) {
    val elapsedMs = (System.nanoTime() - appStartNanos) / 1_000_000
    System.err.println("[PERF] +${elapsedMs}ms $label")
}

private val MODIFIER_KEYS = setOf(
    Key.CtrlLeft, Key.CtrlRight, Key.AltLeft, Key.AltRight, Key.ShiftLeft, Key.ShiftRight, Key.MetaLeft, Key.MetaRight,
)

private fun KeyEvent.toChord() = KeyChord(key.keyCode, isCtrlPressed, isAltPressed, isShiftPressed)

/**
 * Point d'entrée Compose Desktop. Ne peut pas être vérifié par rendu graphique réel dans
 * cet environnement (voir CLAUDE.md, section "piège Skiko/Xvfb") : seule la compilation
 * est vérifiée ici.
 *
 * Garde-fou "enregistrer avant de quitter" au niveau FENÊTRE (fermeture via le système
 * d'exploitation — croix de la fenêtre, Alt+F4, etc.) : `onCloseRequest` n'appelle
 * `exitApplication()` directement que si [ZetteliumAppState.hasUnsavedChanges] est faux ;
 * sinon une confirmation s'affiche (mêmes trois choix que le garde-fou local
 * `EditorScreen.requestLeave`, pour une expérience cohérente). Gap noté Phase 2, comblé
 * ici — round Phase 3-6.
 */
fun main() {
    logPerf("main() start")
    application {
    val appState = remember { ZetteliumAppState().also { logPerf("ZetteliumAppState prêt (config chargé)") } }
    var windowTitle by remember { mutableStateOf("Zettelium") }
    var showExitConfirm by remember { mutableStateOf(false) }
    // Vrai après un raccourci, jusqu'à la prochaine touche enfoncée.
    val typed = remember { BooleanArray(1) }
    remember { logPerf("juste avant Window()") }

    Window(
        onCloseRequest = {
            if (appState.hasUnsavedChanges) showExitConfirm = true else exitApplication()
        },
        title = windowTitle,
        // Saisie d'un raccourci (réglages) : interceptée avant tout le monde.
        onPreviewKeyEvent = { event ->
            val capture = appState.shortcutCapture
            if (event.type == KeyEventType.KeyDown) typed[0] = false
            if (capture == null) {
                // Alt+lettre produit aussi un caractère, qui écraserait l'effet du raccourci.
                typed[0] && event.type == KeyEventType.Unknown
            } else {
                if (event.type == KeyEventType.KeyDown && event.key !in MODIFIER_KEYS) {
                    capture(if (event.key == Key.Escape) null else event.toChord())
                }
                true
            }
        },
        // Après le champ de texte, qui garde ainsi ses propres touches.
        onKeyEvent = { event ->
            val handled = event.type == KeyEventType.KeyDown && appState.runShortcut(event.toChord())
            if (handled) typed[0] = true
            handled
        },
    ) {
        remember { logPerf("premier contenu de Window() composé") }
        LaunchedEffect(Unit) {
            withFrameNanos { logPerf("première frame demandée (withFrameNanos)") }
        }
        DisposableEffect(Unit) {
            val listener = object : WindowAdapter() {
                override fun windowOpened(e: WindowEvent) {
                    logPerf("windowOpened (AWT, fenêtre visible côté système)")
                }
            }
            window.addWindowListener(listener)
            onDispose { window.removeWindowListener(listener) }
        }
        // Bascule clair/sombre au niveau application (PLAN.md section 5, gap comblé round 3)
        // — `appState.config.themeMode` ("system"/"light"/"dark", réglable dans
        // `SettingsScreen`) remplace le `MaterialTheme { ... }` par défaut (toujours clair).
        ZetteliumTheme(themeMode = appState.config.themeMode) {
            ZetteliumApp(state = appState, onTitleChange = { windowTitle = it })

            if (showExitConfirm) {
                AlertDialog(
                    onDismissRequest = { showExitConfirm = false },
                    title = { Text(tr("editor.unsavedTitle")) },
                    text = { Text(tr("editor.unsavedMessage")) },
                    confirmButton = {
                        TextButton(onClick = {
                            appState.saveCurrentEditor?.invoke()
                            showExitConfirm = false
                            exitApplication()
                        }) { Text(tr("editor.saveAndLeave")) }
                    },
                    dismissButton = {
                        Row {
                            TextButton(onClick = { showExitConfirm = false }) { Text(tr("editor.cancel")) }
                            TextButton(onClick = {
                                showExitConfirm = false
                                exitApplication()
                            }) { Text(tr("editor.discard")) }
                        }
                    },
                )
            }
        }
    }
    }
}
