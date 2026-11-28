package com.zettelium.app.ui

import androidx.compose.ui.text.font.FontFamily

/**
 * Choix de police pour l'éditeur — inspiré de la LISTE d'`EditorFonts.kt` (Android), pas de
 * son mécanisme (`Typeface.create(familyName, style)` contre `fonts.xml` du système, une
 * API Android sans équivalent JVM). Ici, Compose Desktop fournit directement 4 familles
 * génériques résolues par Skia/le système d'exploitation ([FontFamily.Monospace],
 * `.SansSerif`, `.Serif`, `.Cursive`) — pas besoin d'un mécanisme de résolution maison,
 * contrairement à Android qui n'a pas cet équivalent prêt à l'emploi.
 */
data class EditorFont(val label: String, val family: FontFamily)

val EDITOR_FONTS = listOf(
    EditorFont("Monospace", FontFamily.Monospace),
    EditorFont("Sans-serif", FontFamily.SansSerif),
    EditorFont("Serif", FontFamily.Serif),
    EditorFont("Cursive", FontFamily.Cursive),
)
