package com.zettelium.app.ui

import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.nio.file.Files

/**
 * Même famille que `EditorScreenSemanticsTest`/`BrowserScreenSemanticsTest` : dump
 * `SemanticsNode` de `SettingsScreen`, pour l'inventaire d'UI comparable Android/desktop/web
 * (demande explicite de l'utilisateur, round "autres écrans"). Pas de dépôt requis — l'écran
 * ne dépend que de `state.config`.
 */
class SettingsScreenSemanticsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test(timeout = 30_000)
    fun `dump SettingsScreen semantics tree`() {
        val configDir = Files.createTempDirectory("zettelium-config").toFile()
        val state = ZetteliumAppState(configDir = configDir)

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent { SettingsScreen(state) }
        repeat(5) { composeTestRule.mainClock.advanceTimeByFrame() }

        val root = composeTestRule.onRoot().fetchSemanticsNode()
        val dump = dumpSemanticsTree(root)
        val nodeCount = dump.lineSequence().count { it.isNotBlank() }

        val outputDir = java.io.File("build/ui-inventory").apply { mkdirs() }
        java.io.File(outputDir, "desktop-SettingsScreen.txt").writeText(dump)

        assertTrue("l'arbre de sémantique de SettingsScreen ne devrait jamais être (quasi) vide", nodeCount > 5)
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
