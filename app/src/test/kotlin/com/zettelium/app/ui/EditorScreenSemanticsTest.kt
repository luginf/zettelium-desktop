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
 * Pilote d'un inventaire d'UI comparable entre Android/desktop/web (demande explicite de
 * l'utilisateur, pour fiabiliser le portage) : dump de l'arbre `SemanticsNode` de Compose —
 * la même API que celle utilisée pour l'accessibilité et les tests UI, déjà présente des
 * DEUX côtés Compose (Android/desktop), donc aucun nouveau formalisme à introduire. Écrit un
 * fichier texte lisible (`app/build/ui-inventory/desktop-EditorScreen.txt`) en plus d'une
 * assertion de non-régression minimale.
 *
 * [ZetteliumAppState] reçoit un `configDir` temporaire — gap de testabilité comblé ce round :
 * avant, TOUT usage de `ZetteliumAppState` lisait/écrivait le vrai `~/.config/zettelium` d'un
 * utilisateur (voir `AppState.kt`/`AppConfig.kt`), jamais acceptable dans un test.
 *
 * **Historique important avant de toucher à ce fichier** : dans l'environnement de
 * développement sandboxé (pas la machine de l'utilisateur), `waitForIdle()` a bloqué
 * indéfiniment à ~100% CPU — `jstack` a montré le thread AWT-EventQueue coincé `RUNNABLE`
 * dans un rendu Skia natif (`Canvas.drawPicture` → `_nDrawPicture`), jamais un simple calcul
 * de sémantique comme espéré. Cause non tranchée (peut-être l'accélération graphique
 * indisponible dans ce sandbox précis, peut-être un vrai bug de ce chemin de test) — voir
 * CLAUDE.md round 8. Le test a été temporairement désactivé (`@Ignore`) le temps de
 * demander à l'utilisateur de le lancer sur sa machine réelle avec un `timeout` de sécurité
 * (`@Test(timeout = ...)` ci-dessous, en complément — ne pas retirer) ; réactivé pour ce
 * test. Si ça bloque aussi chez lui, ne pas insister sur cette approche pour desktop sans
 * en reparler d'abord.
 */
class EditorScreenSemanticsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test(timeout = 30_000)
    fun `dump EditorScreen semantics tree`() {
        val configDir = Files.createTempDirectory("zettelium-config").toFile()
        val repoRoot = Files.createTempDirectory("zettelium-repo").toFile()
        val note = File(repoRoot, "note.txt").apply {
            writeText(
                """
                = Titre =
                Un paragraphe avec **gras** et //italique//.

                == Sous-titre ==
                - [ ] Une case à cocher
                - Un item de liste
                """.trimIndent(),
            )
        }

        val state = ZetteliumAppState(configDir = configDir)
        state.addRepository(repoRoot)
        val repoId = state.config.repositories.single().id
        val screen = Screen.Editor(repoId, note.name)

        // PAS `waitForIdle()` (voir commentaire de classe, round 8) : le curseur clignotant
        // du `BasicTextField` de l'éditeur reprogramme indéfiniment son propre effet
        // (`delay()` en boucle, par design — comportement normal d'une vraie appli, jamais
        // "inactif"). `waitForIdle()`/`autoAdvance` attend justement l'ABSENCE de tout
        // travail programmé, ce qui n'arrive donc jamais ici — piège connu des tests Compose
        // avec un champ de texte. Avancer manuellement quelques frames suffit : la sémantique
        // (texte, rôles, actions) est déjà stable après la composition/mise en page initiale,
        // bien avant que l'animation de curseur ne devienne pertinente pour cet inventaire.
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent { EditorScreen(state, screen) }
        repeat(5) { composeTestRule.mainClock.advanceTimeByFrame() }

        val root = composeTestRule.onRoot().fetchSemanticsNode()
        val dump = dumpSemanticsTree(root)
        val nodeCount = dump.lineSequence().count { it.isNotBlank() }

        val outputDir = File("build/ui-inventory").apply { mkdirs() }
        File(outputDir, "desktop-EditorScreen.txt").writeText(dump)

        // Garde-fou de non-régression : un changement qui viderait l'arbre de sémantique
        // (ex. un écran qui ne compose plus rien) romprait silencieusement toute comparaison
        // inter-plateformes future sans cette assertion.
        assertTrue("l'arbre de sémantique de EditorScreen ne devrait jamais être (quasi) vide", nodeCount > 5)
    }
}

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
