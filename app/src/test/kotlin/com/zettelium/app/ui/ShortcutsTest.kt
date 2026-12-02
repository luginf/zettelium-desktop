package com.zettelium.app.ui

import androidx.compose.ui.input.key.Key
import com.zettelium.app.data.storage.AppConfig
import com.zettelium.app.data.storage.AppConfigState
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShortcutsTest {
    private val ctrlG = KeyChord(Key.G.keyCode, ctrl = true)

    @Test
    fun assignMovesChordAndSurvivesSave() {
        val moved = Shortcuts.assign(emptyMap(), ShortcutAction.SEARCH, ctrlG)
        assertEquals(ShortcutAction.SEARCH, Shortcuts.actionFor(moved, ctrlG))
        assertNull(Shortcuts.chordFor(moved, ShortcutAction.PLUGINS))
        // Dernière entrée vide : sa tabulation est rognée à la relecture du .ini.
        val cleared = Shortcuts.assign(moved, ShortcutAction.SAVE, null)
        val dir = Files.createTempDirectory("zettelium-shortcuts").toFile()
        AppConfig.save(AppConfigState(shortcuts = cleared), dir)
        val loaded = AppConfig.load(dir).shortcuts
        assertEquals(ctrlG, Shortcuts.chordFor(loaded, ShortcutAction.SEARCH))
        assertNull(Shortcuts.chordFor(loaded, ShortcutAction.PLUGINS))
        assertNull(Shortcuts.chordFor(loaded, ShortcutAction.SAVE))
    }

    @Test
    fun searchShortcutDependsOnScreen() {
        val ctrlF = KeyChord(Key.F.keyCode, ctrl = true)
        val s = ZetteliumAppState(configDir = Files.createTempDirectory("zettelium-search").toFile())
        assertTrue(s.runShortcut(ctrlF))
        assertEquals(Screen.Search(null), s.screen)
        s.screen = Screen.Browser("r")
        assertTrue(s.runShortcut(ctrlF))
        assertEquals(Screen.Search("r"), s.screen)
        // Un choix antérieur de Ctrl+F pour une autre action l'emporte sur le nouveau défaut.
        val taken = mapOf(ShortcutAction.TOC.id to ctrlF.encode())
        assertEquals(ShortcutAction.TOC, Shortcuts.actionFor(taken, ctrlF))
        assertNull(Shortcuts.chordFor(taken, ShortcutAction.SEARCH))
    }

    @Test
    fun typingKeysAreRefused() {
        assertFalse(KeyChord(Key.G.keyCode).isAssignable())
        assertFalse(KeyChord(Key.G.keyCode, shift = true).isAssignable())
        assertFalse(KeyChord(Key.C.keyCode, ctrl = true).isAssignable())
        assertTrue(ctrlG.isAssignable())
        assertTrue(KeyChord(Key.F2.keyCode).isAssignable())
        val altGr = KeyChord(Key.E.keyCode, ctrl = true, alt = true)
        assertFalse(altGr.isAssignable(windows = true))
        assertTrue(altGr.isAssignable(windows = false))
        assertFalse(KeyChord(Key.F4.keyCode, alt = true).isAssignable(windows = true))
    }

    @Test
    fun tabsMoveAndCloseOthers() {
        val s = ZetteliumAppState(configDir = Files.createTempDirectory("zettelium-move").toFile())
        listOf("a", "b", "c").forEach { s.openNoteInTab("r", it) }
        s.moveTab(EditorTab("r", "c"), 0)
        assertEquals(listOf("c", "a", "b"), s.openTabs.map { it.path })
        s.closeOtherTabs(EditorTab("r", "a"))
        assertEquals(listOf("a"), s.openTabs.map { it.path })
        assertEquals(Screen.Editor("r", "a"), s.screen)
        assertEquals(2, dropIndex(listOf(100, 100, 100), 0, 220f))
        assertEquals(0, dropIndex(listOf(100, 100, 100), 2, -220f))
        assertEquals(1, dropIndex(listOf(100, 100, 100), 1, 40f))
    }

    @Test
    fun defaultsForPreviewAndToc() {
        assertEquals(KeyChord(Key.F11.keyCode), Shortcuts.chordFor(emptyMap(), ShortcutAction.TOC))
        assertEquals(
            KeyChord(Key.P.keyCode, ctrl = true, shift = true),
            Shortcuts.chordFor(emptyMap(), ShortcutAction.PREVIEW),
        )
    }

    @Test
    fun nearMissOfEditKeys() {
        fun miss(k: Key, ctrl: Boolean = true, alt: Boolean = false, shift: Boolean = false) =
            KeyChord(k.keyCode, ctrl, alt, shift).isNearMissOfEditKey(windows = false)
        assertTrue(miss(Key.V, shift = true))
        assertTrue(miss(Key.C, alt = true))
        assertTrue(miss(Key.Z, alt = true))
        assertFalse(miss(Key.Z, shift = true))
        assertFalse(miss(Key.V))
        assertFalse(miss(Key.V, ctrl = false, shift = true))
        assertFalse(miss(Key.DirectionRight, shift = true))
        assertFalse(KeyChord(Key.V.keyCode, ctrl = true, alt = true).isNearMissOfEditKey(windows = true))
    }
}
