package com.zettelium.app.ui

import com.zettelium.app.parser.Txt2TagsParser
import kotlin.test.Test
import kotlin.test.assertEquals

class PreviewSourceMapTest {
    private val source = "= Titre =\n\nPremier paragraphe avec du texte.\n\nSecond paragraphe ici.\n\n- item un\n- item deux\n\nDernier paragraphe."

    @Test
    fun `each block maps to the start of its source line`() {
        val blocks = Txt2TagsParser.parse(source, keepBlankLines = true)
        val expected = mapOf("Titre" to 0, "Premier" to source.indexOf("Premier"), "Second" to source.indexOf("Second"), "item un" to source.indexOf("- item un"), "Dernier" to source.indexOf("Dernier"))
        val found = blocks.indices.map { sourceOffsetOfBlock(source, blocks, it) }
        for (offset in expected.values) assert(offset in found) { "offset $offset not in $found" }
        assertEquals(0, sourceOffsetOfBlock(source, blocks, 0))
    }

    @Test
    fun `tabs are shown as arrows with the same length`() {
        val shown = showTabs(androidx.compose.ui.text.AnnotatedString("a\tb"), androidx.compose.ui.graphics.Color.Gray)
        assertEquals("a${TAB_GLYPH}b", shown.text)
    }
}
