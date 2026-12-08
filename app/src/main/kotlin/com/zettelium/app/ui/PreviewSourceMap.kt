package com.zettelium.app.ui

import com.zettelium.app.parser.Block
import com.zettelium.app.parser.Bold
import com.zettelium.app.parser.CodeBlock
import com.zettelium.app.parser.Comment
import com.zettelium.app.parser.DefinitionList
import com.zettelium.app.parser.Heading
import com.zettelium.app.parser.Inline
import com.zettelium.app.parser.Italic
import com.zettelium.app.parser.Link
import com.zettelium.app.parser.ListNode
import com.zettelium.app.parser.Paragraph
import com.zettelium.app.parser.Strike
import com.zettelium.app.parser.Table
import com.zettelium.app.parser.Text
import com.zettelium.app.parser.Underline

/** Début de ligne du texte source du bloc [index] de l'aperçu (les blocs n'ont pas de position : recherche du début de leur texte, dans l'ordre). */
fun sourceOffsetOfBlock(source: String, blocks: List<Block>, index: Int): Int {
    var cursor = 0
    for (i in 0..index.coerceAtMost(blocks.lastIndex)) {
        val snippet = snippetOf(blocks[i])
        val at = if (snippet.isEmpty()) -1 else source.indexOf(snippet, cursor)
        if (at >= 0) {
            if (i == index) return source.lastIndexOf('\n', at - 1) + 1
            cursor = at + snippet.length
        } else if (i == index) {
            return source.lastIndexOf('\n', cursor - 1) + 1
        }
    }
    return cursor.coerceAtMost(source.length)
}

private fun snippetOf(block: Block): String = when (block) {
    is Heading -> firstText(block.inlines)
    is Paragraph -> firstText(block.inlines)
    is Comment -> block.lines.firstOrNull { it.isNotBlank() }?.trim().orEmpty().take(SNIPPET)
    is CodeBlock -> block.lines.firstOrNull { it.isNotBlank() }?.trim().orEmpty().take(SNIPPET)
    is ListNode -> block.items.firstOrNull()?.let { firstText(it.inlines) }.orEmpty()
    is DefinitionList -> block.items.firstOrNull()?.let { firstText(it.term) }.orEmpty()
    is Table -> block.rows.firstOrNull()?.cells?.firstOrNull()?.let { firstText(it.inlines) }.orEmpty()
    else -> ""
}

private const val SNIPPET = 24

/** Le plus long texte brut parmi les premiers éléments de la première ligne (un mot en gras seul est trop banal pour être retrouvé). */
private fun firstText(inlines: List<Inline>): String {
    val runs = mutableListOf<String>()
    fun collect(list: List<Inline>) {
        for (inline in list) {
            when (inline) {
                is Text -> runs += inline.text.substringBefore('\n').trim()
                is Bold -> collect(inline.children)
                is Italic -> collect(inline.children)
                is Underline -> collect(inline.children)
                is Strike -> collect(inline.children)
                is Link -> collect(inline.label)
                else -> {}
            }
            if (runs.sumOf { it.length } > 80) return
        }
    }
    collect(inlines)
    return runs.maxByOrNull { it.length }.orEmpty().take(SNIPPET)
}
