package com.zettelium.app.ui

import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Même famille que `EditorScreenSemanticsTest` (round 8/8bis) : dump `SemanticsNode` de
 * `BrowserScreen`, pour l'inventaire d'UI comparable Android/desktop/web (demande explicite
 * de l'utilisateur, round "autres écrans"). Dépôt de test peuplé de deux notes (pas vide)
 * pour que le dump reflète une vraie liste, pas l'état "aucune note".
 */
class BrowserScreenSemanticsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test(timeout = 30_000)
    fun `dump BrowserScreen semantics tree`() {
        val configDir = Files.createTempDirectory("zettelium-config").toFile()
        val repoRoot = Files.createTempDirectory("zettelium-repo").toFile()
        File(repoRoot, "note.txt").writeText("= Titre =\nContenu.")
        File(repoRoot, "autre.txt").writeText("= Autre =\nAutre contenu.")

        val state = ZetteliumAppState(configDir = configDir)
        state.addRepository(repoRoot)
        val repoId = state.config.repositories.single().id
        val screen = Screen.Browser(repoId)

        // Pas de `waitForIdle()` — voir `EditorScreenSemanticsTest` (round 8/8bis) : cette
        // appli anime en continu (curseur clignotant côté éditeur ; ici pas de champ de
        // texte vivant mais la même précaution est gardée par cohérence/sécurité).
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent { BrowserScreen(state, screen) }
        repeat(5) { composeTestRule.mainClock.advanceTimeByFrame() }

        val root = composeTestRule.onRoot().fetchSemanticsNode()
        val dump = dumpSemanticsTree(root)
        val nodeCount = dump.lineSequence().count { it.isNotBlank() }

        val outputDir = File("build/ui-inventory").apply { mkdirs() }
        File(outputDir, "desktop-BrowserScreen.txt").writeText(dump)

        assertTrue("l'arbre de sémantique de BrowserScreen ne devrait jamais être (quasi) vide", nodeCount > 5)
    }
}

// Dupliqué depuis `EditorScreenSemanticsTest` (fonctions top-level `private`, donc non
// partageables entre fichiers de test sans extraction — convention déjà établie côté
// zettelium-android, suivie ici par cohérence).
private fun dumpSemanticsTree(root: SemanticsNode): String {
    val sb = StringBuilder()
    appendSemanticsNode(root, "", sb)
    return sb.toString()
}

private fun appendSemanticsNode(node: SemanticsNode, indent: String, sb: StringBuilder) {
    val props = node.config.joinToString(", ") { (key, value) ->
        val rendered = when (value) {
            is AccessibilityAction<*> -> "<action${value.label?.let { label -> ": $label" } ?: ""}>"
            is AnnotatedString -> "\"${value.text}\""
            else -> value.toString().let { if (it.length > 60) it.take(60) + "…" else it }
        }
        "${key.name}=$rendered"
    }
    sb.appendLine("$indent- [${node.id}] $props")
    node.children.forEach { appendSemanticsNode(it, "$indent  ", sb) }
}
