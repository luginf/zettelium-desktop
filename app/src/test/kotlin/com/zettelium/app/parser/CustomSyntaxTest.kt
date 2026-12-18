package com.zettelium.app.parser

import com.zettelium.app.ui.computeSyntaxSpans
import com.zettelium.app.ui.SyntaxSpanKind
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomSyntaxTest {
    @AfterTest fun reset() = CustomSyntax.set(null)

    private val cfg = CustomSyntaxConfig(bold = "*", italic = "/", underline = "_", strike = "~", mono = "`", headingMarker = "#", headingPrefix = true, comment = ";")

    @Test
    fun singleCharStylesAndPrefixHeading() {
        CustomSyntax.set(cfg)
        val blocks = Txt2TagsParser.parse("## Titre\n\ntexte *gras* et /italique/ et ~barre~ ; 2*3*4\n")
        val heading = blocks.first() as Heading
        assertEquals(2, heading.level)
        val para = blocks.filterIsInstance<Paragraph>().first()
        assertTrue(para.inlines.any { it is Bold })
        assertTrue(para.inlines.any { it is Italic })
        assertTrue(para.inlines.any { it is Strike })
    }

    @Test
    fun txt2tagsHeadingIsPlainTextInCustomMode() {
        CustomSyntax.set(cfg)
        assertTrue(Txt2TagsParser.parse("== Titre ==\n").none { it is Heading })
        assertEquals(1, Txt2TagsToc.build("# a\ntexte\n## b\n").count { it.level == 1 })
    }

    @Test
    fun commentPrefixAndHighlight() {
        CustomSyntax.set(cfg)
        assertTrue(isCommentLine("; note", false))
        assertTrue(!isCommentLine("% note", false))
        val kinds = computeSyntaxSpans("# T\n; c\n*b*\n").map { it.kind }
        assertEquals(listOf(SyntaxSpanKind.HEADING, SyntaxSpanKind.COMMENT, SyntaxSpanKind.MARKUP), kinds)
    }

    @Test
    fun wrappedHeadingStyle() {
        CustomSyntax.set(cfg.copy(headingMarker = "=", headingPrefix = false, bold = "!!"))
        val blocks = Txt2TagsParser.parse("=== T ===\n\n!!x!!\n")
        assertEquals(3, (blocks.first() as Heading).level)
    }

    @Test
    fun invalidConfigFallsBackToDefaults() {
        assertNotNull(cfg.copy(italic = "*").validate())
        CustomSyntax.set(cfg.copy(italic = "*"))
        assertNull(CustomSyntax.active)
    }

    @Test
    fun encodeDecodeRoundTrip() {
        assertEquals(cfg, CustomSyntaxConfig.decode(cfg.encode()))
    }
}
