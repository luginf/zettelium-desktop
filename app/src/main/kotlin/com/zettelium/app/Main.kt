package com.zettelium.app

import com.zettelium.app.ui.resolvePalette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import com.zettelium.app.data.storage.AppConfig
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.zettelium.app.i18n.tr
import com.zettelium.app.ui.DialogKeys
import com.zettelium.app.ui.KeyChord
import com.zettelium.app.ui.ShortcutAction
import com.zettelium.app.ui.Shortcuts
import com.zettelium.app.ui.isNearMissOfEditKey
import com.zettelium.app.ui.UiScale
import com.zettelium.app.ui.ZetteliumApp
import com.zettelium.app.ui.ZetteliumAppState
import com.zettelium.app.ui.ZetteliumTheme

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
fun main(args: Array<String>) {
    val cfg = runCatching { AppConfig.load() }.getOrNull()
    // Rendu logiciel : doit être choisi avant le premier chargement de Skiko.
    if (cfg?.softwareRendering == true && System.getenv("SKIKO_RENDER_API") == null) {
        System.setProperty("skiko.renderApi", "SOFTWARE")
    }
    // Éditeur Swing des gros textes : même rendu du texte pour la mesure (position du curseur) et le dessin.
    if (cfg?.largeNoteEditor != false) {
        System.setProperty("awt.useSystemAAFontSettings", "on")
        System.setProperty("swing.aatext", "true")
    }
    // Premier argument : fichier à ouvrir, relatif au dossier courant.
    val file = args.firstOrNull { it.isNotBlank() && !it.startsWith("-") }
        ?.let { java.io.File(it).absoluteFile.normalize() }?.takeUnless { it.isDirectory }
    runApp(file)
}

private fun initialWindowSize(scale: Float): DpSize {
    val screen = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    return DpSize(
        (800 * scale).coerceIn(800f, screen.width.toFloat().coerceAtLeast(800f)).dp,
        (600 * scale).coerceIn(600f, screen.height.toFloat().coerceAtLeast(600f)).dp,
    )
}

private fun runApp(openFile: java.io.File?) = application {
    val appState = remember { ZetteliumAppState(openFile = openFile) }
    var windowTitle by remember { mutableStateOf("Zettelium") }
    var showExitConfirm by remember { mutableStateOf(false) }
    // Vrai après un raccourci, jusqu'à la prochaine touche enfoncée.
    val typed = remember { BooleanArray(1) }

    // Taille initiale proportionnée au grossissement, sans dépasser l'écran.
    val windowState = rememberWindowState(size = remember { initialWindowSize(appState.config.uiScale) })

    Window(
        state = windowState,
        onCloseRequest = {
            if (appState.hasUnsavedChanges) showExitConfirm = true else exitApplication()
        },
        title = windowTitle,
        icon = androidx.compose.ui.res.painterResource("zettelium.png"),
        // Saisie d'un raccourci (réglages) : interceptée avant tout le monde.
        onPreviewKeyEvent = { event ->
            val capture = appState.shortcutCapture
            if (event.type == KeyEventType.KeyDown) typed[0] = false
            if (capture == null) {
                if (DialogKeys.handler?.invoke(event) == true) return@Window true
                val chord = event.toChord()
                if (event.type == KeyEventType.KeyDown && chord.isNearMissOfEditKey()) {
                    if (appState.runShortcut(chord)) typed[0] = true
                    return@Window true
                }
                // Ctrl+H (remplacer) : le champ de texte la consomme aussi.
                if (event.type == KeyEventType.KeyDown && chord.ctrl &&
                    Shortcuts.actionFor(appState.config.shortcuts, chord) == ShortcutAction.REPLACE && appState.runShortcut(chord)
                ) {
                    typed[0] = true
                    return@Window true
                }
                // Alt+flèche : le champ de texte la consommerait avant l'onKeyEvent ci-dessous.
                if (event.type == KeyEventType.KeyDown && chord.alt && !chord.ctrl &&
                    (event.key == Key.DirectionLeft || event.key == Key.DirectionRight) && appState.runShortcut(chord)
                ) {
                    typed[0] = true
                    return@Window true
                }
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
        // Bascule clair/sombre au niveau application (PLAN.md section 5, gap comblé round 3)
        // — `appState.config.themeMode` ("system"/"light"/"dark", réglable dans
        // `SettingsScreen`) remplace le `MaterialTheme { ... }` par défaut (toujours clair).
        ZetteliumTheme(
            themeMode = appState.config.themeMode,
            palette = resolvePalette(appState.config.editorColorScheme, appState.config.customEditorSchemes),
        ) { UiScale(appState.config.uiScale) {
            ZetteliumApp(state = appState, onTitleChange = { windowTitle = it })

            // Éditeur rapide actif : un composant Swing se dessine au-dessus des dialogues Compose
            // (et cette confirmation n'est pas gérée par l'écran de l'éditeur) ; boîte Swing native.
            if (showExitConfirm && appState.config.largeNoteEditor) {
                LaunchedEffect(Unit) {
                    val options = arrayOf(tr("editor.saveAndLeave"), tr("editor.discard"), tr("editor.cancel"))
                    val choice = javax.swing.JOptionPane.showOptionDialog(
                        null, tr("editor.unsavedMessage"), tr("editor.unsavedTitle"),
                        javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.QUESTION_MESSAGE,
                        null, options, options[0],
                    )
                    showExitConfirm = false
                    when (choice) {
                        0 -> {
                            appState.saveFailed = false
                            appState.saveCurrentEditor?.invoke()
                            if (!appState.saveFailed) exitApplication()
                        }
                        1 -> exitApplication()
                    }
                }
            } else if (showExitConfirm) {
                AlertDialog(
                    onDismissRequest = { showExitConfirm = false },
                    title = { Text(tr("editor.unsavedTitle")) },
                    text = { Text(tr("editor.unsavedMessage")) },
                    confirmButton = {
                        TextButton(onClick = {
                            appState.saveFailed = false
                            appState.saveCurrentEditor?.invoke()
                            showExitConfirm = false
                            if (!appState.saveFailed) exitApplication()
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
        } }
    }
}
