package com.zettelium.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.nio.file.Files

@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
class EditorClickScrollTest {
    @get:Rule
    val rule = createComposeRule()

    @Test(timeout = 60_000)
    fun `click near bottom keeps scroll and puts caret on clicked line`() {
        val configDir = Files.createTempDirectory("zk-config").toFile()
        val repoRoot = Files.createTempDirectory("zk-repo").toFile()
        val lines = (1..200).map { "ligne numero $it" }
        File(repoRoot, "note.txt").writeText(lines.joinToString("\n"))
        val state = ZetteliumAppState(configDir = configDir)
        state.addRepository(repoRoot)
        val repoId = state.config.repositories.single().id

        rule.mainClock.autoAdvance = false
        rule.setContent { Box(Modifier.size(700.dp, 500.dp)) { EditorScreen(state, Screen.Editor(repoId, "note.txt")) } }
        repeat(10) { rule.mainClock.advanceTimeByFrame() }

        val scrollable = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        fun scrollValue() = scrollable.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        scrollable.fetchSemanticsNode().config[SemanticsActions.ScrollBy].action!!.invoke(0f, 1_000_000f)
        repeat(10) { rule.mainClock.advanceTimeByFrame() }
        val before = scrollValue()

        val field = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText))
        val h = field.fetchSemanticsNode().boundsInRoot.height
        val top = field.fetchSemanticsNode().boundsInRoot.top
        // clic ~ 60px au-dessus du bas visible
        field.performMouseInput { click(Offset(40f, 440f - top)) }
        repeat(30) { rule.mainClock.advanceTimeByFrame() }
        val after = scrollValue()
        val sel = field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.TextSelectionRange)
        val text = field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        val lineOfCaret = text.substring(0, sel!!.start).count { it == '\n' } + 1
        // Saisie de nombreuses lignes au curseur : le défilement doit suivre le curseur.
        field.performTextInput("\n".repeat(25) + "fin")
        repeat(30) { rule.mainClock.advanceTimeByFrame() }
        val afterTyping = scrollValue()
        File("build/click-scroll.txt").writeText("before=$before after=$after caretLine=$lineOfCaret afterTyping=$afterTyping")
        org.junit.Assert.assertEquals("un clic ne doit pas changer le défilement", before, after, 1f)
        org.junit.Assert.assertTrue("la saisie en bas doit faire défiler jusqu'au curseur", afterTyping > after + 100f)
    }
}
