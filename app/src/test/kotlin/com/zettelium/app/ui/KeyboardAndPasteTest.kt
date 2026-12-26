package com.zettelium.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.nio.file.Files

@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
class KeyboardAndPasteTest {
    @get:Rule
    val rule = createComposeRule()

    private val original = PrimarySelection.current

    @After
    fun restore() {
        PrimarySelection.current = original
    }

    private val repoRoot: File = Files.createTempDirectory("zk-repo").toFile()
    private val state = ZetteliumAppState(configDir = Files.createTempDirectory("zk-config").toFile())

    private fun repoId(): String {
        state.addRepository(repoRoot)
        return state.config.repositories.single().id
    }

    private fun frames() = repeat(30) { rule.mainClock.advanceTimeByFrame() }

    private fun start() {
        rule.mainClock.autoAdvance = false
        rule.setContent { Box(Modifier.size(700.dp, 500.dp)) { ZetteliumApp(state) {} } }
        frames()
    }

    private fun key(key: Key) {
        rule.onNode(isFocused()).performKeyInput { pressKey(key) }
        frames()
    }

    private val field = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)

    private fun fieldText() = rule.onNode(field).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    @Test(timeout = 60_000)
    fun `editor has focus on open and middle click pastes primary selection`() {
        File(repoRoot, "note.txt").writeText("abc")
        val id = repoId()
        var primary: String? = "XY"
        PrimarySelection.current = object : PrimarySelection {
            override fun read() = primary
            override fun write(text: String) { primary = text }
        }
        state.screen = Screen.Editor(id, "note.txt")
        start()
        rule.onNode(field).assertIsFocused()
        rule.onNode(field).performMouseInput { moveTo(Offset(1f, 5f)); press(MouseButton.Tertiary); release(MouseButton.Tertiary) }
        frames()
        assertEquals("XYabc", fieldText())
        rule.onNode(field).performMouseInput { press(MouseButton.Tertiary); release(MouseButton.Tertiary) }
        frames()
        assertEquals("XYXYabc", fieldText())
    }

    @Test(timeout = 60_000)
    fun `arrows and enter walk from repository list into a note`() {
        File(repoRoot, "dossier").mkdirs()
        File(repoRoot, "dossier/dedans.txt").writeText("d")
        File(repoRoot, "a.txt").writeText("a")
        File(repoRoot, "b.txt").writeText("b")
        val id = repoId()
        state.screen = Screen.RepositoryList
        start()
        key(Key.DirectionDown)
        key(Key.Enter)
        assertEquals(Screen.Browser(id), state.screen)
        key(Key.DirectionDown) // dossier
        key(Key.Enter)
        assertEquals(Screen.Browser(id, "dossier"), state.screen)
        key(Key.Backspace)
        assertEquals(Screen.Browser(id), state.screen)
        key(Key.DirectionDown)
        key(Key.DirectionDown)
        key(Key.DirectionDown)
        key(Key.DirectionDown)
        key(Key.DirectionUp)
        key(Key.Enter)
        assertEquals("a.txt", (state.screen as Screen.Editor).relativePath)
        rule.onNode(field).assertIsFocused()
        rule.onNode(field).performTextInput("z")
        frames()
        assertEquals("za", fieldText())
    }

    @Test(timeout = 60_000)
    fun `arrows and enter open a search result`() {
        File(repoRoot, "note-un.txt").writeText("1")
        File(repoRoot, "note-deux.txt").writeText("2")
        val id = repoId()
        state.screen = Screen.Search(id, SearchMode.NAME, "note")
        start()
        rule.waitUntil(10_000) { rule.mainClock.advanceTimeByFrame(); rule.onAllNodesWithText("note-un.txt", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        frames()
        rule.onNode(hasSetTextAction()).assertIsFocused()
        key(Key.DirectionDown)
        key(Key.DirectionDown)
        key(Key.Enter)
        // La recherche par nom ne lit aucun contenu : rien n'a été indexé.
        assertTrue(state.indexer.entries(id).isEmpty())
        val second = state.indexer.listNames(state.repositoryById(id)!!, state.config.noteExtensions, false)[1].path
        assertEquals(second, (state.screen as Screen.Editor).relativePath)
    }

    @Test(timeout = 60_000)
    fun `selected row stays visible in a long list`() {
        repeat(100) { File(repoRoot, "n%03d.txt".format(it)).writeText("x") }
        state.screen = Screen.Browser(repoId())
        start()
        val list = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        fun assertShown(name: String) {
            val bounds = list.fetchSemanticsNode().boundsInRoot
            val row = rule.onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertTrue("$name $row hors de $bounds", row.height > 10f && row.top >= bounds.top && row.bottom <= bounds.bottom)
        }
        repeat(40) {
            key(Key.DirectionDown)
            assertShown("n%03d.txt".format(it))
        }
        repeat(15) {
            key(Key.DirectionUp)
            assertShown("n%03d.txt".format(38 - it))
        }
        // liste déplacée loin au-dessus puis au-dessous de la sélection
        for ((delta, expected) in listOf(-100_000f to "n025.txt", 100_000f to "n026.txt")) {
            list.fetchSemanticsNode().config[SemanticsActions.ScrollBy].action!!.invoke(0f, delta)
            frames()
            key(Key.DirectionDown)
            assertShown(expected)
        }
    }
}
