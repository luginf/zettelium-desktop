package com.zettelium.app.ui

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class EditorTabsTest {
    private fun newState() = ZetteliumAppState(configDir = Files.createTempDirectory("zettelium-tabs").toFile())

    @Test
    fun openAddsOnceAndActivates() {
        val s = newState()
        s.openNoteInTab("r", "a.txt"); s.openNoteInTab("r", "b.txt"); s.openNoteInTab("r", "a.txt")
        assertEquals(listOf(EditorTab("r", "a.txt"), EditorTab("r", "b.txt")), s.openTabs)
        assertEquals(Screen.Editor("r", "a.txt"), s.screen)
    }

    @Test
    fun replaceSwapsCurrentTabInPlace() {
        val s = newState()
        s.openNoteInTab("r", "a.txt"); s.openNoteInTab("r", "b.txt")
        s.replaceCurrentTab("r", "c.txt")
        assertEquals(listOf(EditorTab("r", "a.txt"), EditorTab("r", "c.txt")), s.openTabs)
        s.replaceCurrentTab("r", "a.txt")
        assertEquals(listOf(EditorTab("r", "a.txt")), s.openTabs)
    }

    @Test
    fun closeActiveSelectsNeighbourAndCycleWraps() {
        val s = newState()
        listOf("a", "b", "c").forEach { s.openNoteInTab("r", it) }
        s.cycleTab(1)
        assertEquals(Screen.Editor("r", "a"), s.screen)
        s.cycleTab(-1)
        assertEquals(Screen.Editor("r", "c"), s.screen)
        s.closeTab(EditorTab("r", "c"))
        assertEquals(Screen.Editor("r", "b"), s.screen)
        s.closeTab(EditorTab("r", "a"))
        assertEquals(listOf(EditorTab("r", "b")), s.openTabs)
    }

    @Test
    fun capEvictsOldestOther() {
        val s = newState()
        (1..12).forEach { s.openNoteInTab("r", "n$it") }
        assertEquals(EditorTab.MAX, s.openTabs.size)
        assertEquals(EditorTab("r", "n12"), s.openTabs.last())
    }
}
