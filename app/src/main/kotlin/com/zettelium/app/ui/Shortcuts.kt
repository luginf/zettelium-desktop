package com.zettelium.app.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.nativeKeyCode

data class KeyChord(val key: Long, val ctrl: Boolean = false, val alt: Boolean = false, val shift: Boolean = false) {
    fun encode() = "${if (ctrl) 'C' else '-'}${if (alt) 'A' else '-'}${if (shift) 'S' else '-'}:$key"

    fun label(): String = buildString {
        if (ctrl) append("Ctrl+")
        if (alt) append("Alt+")
        if (shift) append("Maj+")
        append(java.awt.event.KeyEvent.getKeyText(Key(key).nativeKeyCode))
    }

    /** Refuse ce qui gênerait la frappe : touche sans Ctrl/Alt (hors F1-F12) ou raccourci du champ de texte. */
    fun isAssignable(windows: Boolean = System.getProperty("os.name").startsWith("Windows")): Boolean {
        val k = Key(key)
        // Sous Windows, AltGr arrive comme Ctrl+Alt (€ [ | @...) et Alt+F4 ferme la fenêtre.
        if (windows && ((ctrl && alt) || (alt && k == Key.F4))) return false
        if (k in FUNCTION_KEYS) return true
        if (!ctrl && !alt) return false
        return !(ctrl && !alt && k in TEXT_FIELD_KEYS)
    }

    companion object {
        fun decode(s: String): KeyChord? {
            val (flags, code) = s.split(":", limit = 2).takeIf { it.size == 2 } ?: return null
            if (flags.length != 3) return null
            return KeyChord(code.toLongOrNull() ?: return null, flags[0] == 'C', flags[1] == 'A', flags[2] == 'S')
        }

        private val FUNCTION_KEYS = setOf(
            Key.F1, Key.F2, Key.F3, Key.F4, Key.F5, Key.F6, Key.F7, Key.F8, Key.F9, Key.F10, Key.F11, Key.F12,
        )
        private val TEXT_FIELD_KEYS = setOf(
            Key.A, Key.C, Key.V, Key.X, Key.Z, Key.Y, Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp,
            Key.DirectionDown, Key.MoveHome, Key.MoveEnd, Key.Backspace, Key.Delete, Key.Insert, Key.Enter,
        )
    }
}

enum class ShortcutAction(val id: String, val labelKey: String, val default: KeyChord? = null) {
    SAVE("save", "editor.save", KeyChord(Key.S.keyCode, ctrl = true)),
    PLUGINS("plugins", "editor.plugins", KeyChord(Key.G.keyCode, ctrl = true)),
    CLOSE_TAB("close_tab", "shortcut.closeTab", KeyChord(Key.W.keyCode, ctrl = true)),
    NEXT_TAB("next_tab", "shortcut.nextTab", KeyChord(Key.DirectionRight.keyCode, alt = true)),
    PREVIOUS_TAB("previous_tab", "shortcut.previousTab", KeyChord(Key.DirectionLeft.keyCode, alt = true)),
    QUICK_OPEN("quick_open", "shortcut.quickOpen", KeyChord(Key.O.keyCode, ctrl = true, shift = true)),
    SEARCH("search", "editor.search", KeyChord(Key.F.keyCode, ctrl = true)),
    REPLACE("replace", "editor.replace", KeyChord(Key.H.keyCode, ctrl = true)),
    DISTRACTION_FREE("distraction_free", "editor.distractionFree", KeyChord(Key.D.keyCode, ctrl = true, shift = true)),
    INSERT_ID("insert_id", "editor.insertId"),
    INSERT_LINK("insert_link", "editor.insertLink"),
    GO_TO_ID("go_to_id", "editor.goToId"),
    PREVIEW("preview", "editor.preview", KeyChord(Key.P.keyCode, ctrl = true, shift = true)),
    TOC("toc", "editor.toc", KeyChord(Key.F11.keyCode)),
    BACKLINKS("backlinks", "editor.backlinks"),
    FAVORITE("favorite", "browser.favorite"),
    RENAME("rename", "editor.renameNote"),
    CREATE_BACKUP("create_backup", "editor.createBackup"),
    RESTORE_BACKUP("restore_backup", "editor.restoreBackup"),
    SETTINGS("settings", "editor.settings"),
}

/**
 * Variante modifiée (Ctrl+Maj+V, Ctrl+Alt+V...) d'une touche d'édition du champ de texte : Compose
 * l'exécuterait comme la touche nue. À consommer, après avoir laissé un éventuel raccourci la prendre.
 * Ctrl+Maj+Z reste le "rétablir" du champ ; Alt est ignoré sous Windows (AltGr = Ctrl+Alt).
 */
fun KeyChord.isNearMissOfEditKey(windows: Boolean = System.getProperty("os.name").startsWith("Windows")): Boolean {
    if (!ctrl) return false
    val k = Key(key)
    val modified = shift || (alt && !windows)
    return modified && k in setOf(Key.A, Key.C, Key.V, Key.X, Key.Y, Key.Z) && !(k == Key.Z && shift && !alt)
}

/** [overrides] : seuls les réglages modifiés ("" = aucun raccourci), les autres gardent leur défaut. */
object Shortcuts {
    fun chordFor(overrides: Map<String, String>, action: ShortcutAction): KeyChord? =
        if (action.id in overrides) KeyChord.decode(overrides.getValue(action.id))
        // Un défaut cède la place à la même touche choisie pour une autre action.
        else action.default?.takeIf { it.encode() !in overrides.values }

    fun actionFor(overrides: Map<String, String>, chord: KeyChord): ShortcutAction? =
        ShortcutAction.entries.firstOrNull { chordFor(overrides, it) == chord }

    /** Attribue [chord] (ou rien) à [action] ; l'action qui l'utilisait le perd. */
    fun assign(overrides: Map<String, String>, action: ShortcutAction, chord: KeyChord?): Map<String, String> {
        val result = overrides.toMutableMap()
        if (chord != null) ShortcutAction.entries.filter { it != action && chordFor(overrides, it) == chord }
            .forEach { result[it.id] = "" }
        result[action.id] = chord?.encode().orEmpty()
        return result
    }
}
