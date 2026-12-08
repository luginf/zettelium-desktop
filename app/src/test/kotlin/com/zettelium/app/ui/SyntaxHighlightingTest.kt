package com.zettelium.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyntaxHighlightingTest {

    @Test
    fun `bare code fence hides markup inside`() {
        val text = "```\n**not bold**\n```\n"
        val spans = computeSyntaxSpans(text)
        assertTrue(spans.none { it.kind == SyntaxSpanKind.MARKUP })
    }

    @Test
    fun `code fence with a language identifier hides markup inside`() {
        val text = "```kotlin\n**not bold**\n```\n"
        val spans = computeSyntaxSpans(text)
        assertTrue(spans.none { it.kind == SyntaxSpanKind.MARKUP })
    }

    @Test
    fun `heading and comment lines inside a code block get no span at all`() {
        val text = "```\n= not a heading =\n% not a comment\n```\n"
        val spans = computeSyntaxSpans(text)
        assertTrue(spans.none { it.kind == SyntaxSpanKind.HEADING })
        assertTrue(spans.none { it.kind == SyntaxSpanKind.COMMENT })
    }

    @Test
    fun `markup outside a code block is still styled normally`() {
        val text = "**bold**\n"
        val spans = computeSyntaxSpans(text)
        assertEquals(1, spans.count { it.kind == SyntaxSpanKind.MARKUP })
        assertEquals(0, spans.first { it.kind == SyntaxSpanKind.MARKUP }.start)
        assertEquals(8, spans.first { it.kind == SyntaxSpanKind.MARKUP }.end)
    }

    @Test
    fun `markup resumes being interpreted after the code block closes`() {
        val text = "```\ncode\n```\n**bold**\n"
        val spans = computeSyntaxSpans(text)
        assertEquals(1, spans.count { it.kind == SyntaxSpanKind.MARKUP })
    }

    @Test
    fun `a code block never closed stays opaque until EOF`() {
        val text = "```\n**never bold**\nstill inside\n"
        val spans = computeSyntaxSpans(text)
        assertTrue(spans.none { it.kind == SyntaxSpanKind.MARKUP })
    }

    @Test
    fun `one-line code form gets no span`() {
        val text = "``` code with **fake markup** ``` \n"
        val spans = computeSyntaxSpans(text)
        assertTrue(spans.none { it.kind == SyntaxSpanKind.MARKUP })
    }

    @Test
    fun `raw and tagged block delimiters also suppress interpretation`() {
        val rawText = "\"\"\"\n**not bold**\n\"\"\"\n"
        val taggedText = "'''\n**not bold**\n'''\n"
        assertTrue(computeSyntaxSpans(rawText).none { it.kind == SyntaxSpanKind.MARKUP })
        assertTrue(computeSyntaxSpans(taggedText).none { it.kind == SyntaxSpanKind.MARKUP })
    }

    @Test
    fun `heading line is detected with its level`() {
        val spans = computeSyntaxSpans("== Titre ==\n")
        val heading = spans.single { it.kind == SyntaxSpanKind.HEADING }
        assertEquals(2, heading.level)
    }

    @Test
    fun `comment line is detected`() {
        val spans = computeSyntaxSpans("% commentaire\ntexte normal\n")
        assertEquals(1, spans.count { it.kind == SyntaxSpanKind.COMMENT })
    }

    @Test
    fun `maxHeadingSizeProportion is 1 when there is no heading`() {
        assertEquals(1f, maxHeadingSizeProportion("just plain text\n"))
    }

    @Test
    fun `maxHeadingSizeProportion picks the largest level-1 proportion over a smaller level-3 heading`() {
        // Régression : un titre de niveau 1 (le plus gros, `1.5em`) doit dominer un titre de
        // niveau 3 (`1.2em`) présent plus loin dans le même texte — voir doc de
        // `maxHeadingSizeProportion` pour le bug de rendu que ce plancher corrige.
        val text = "=== Sous-titre ===\n= Titre principal =\n"
        assertEquals(1.5f, maxHeadingSizeProportion(text))
    }

    @Test
    fun `large note window keeps headings but limits markup to the window`() {
        val text = "= Titre =\n**a**\n" + "x\n".repeat(50) + "**b**\n"
        val c = androidx.compose.ui.graphics.Color.Red
        val styled = buildHighlightedAnnotatedString(text, c, c, c, limitToWindow = true, window = 0..20)
        val spans = styled.spanStyles
        assertTrue(spans.any { it.start == 0 })
        assertTrue(spans.any { it.start == text.indexOf("**a**") })
        assertTrue(spans.none { it.start == text.indexOf("**b**") })
    }
}
