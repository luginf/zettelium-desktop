package com.zettelium.app.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class Txt2TagsTitleTest {
    @Test
    fun `fast title matches full parse`() {
        listOf(
            "", "= Titre =\ntexte", "intro **gras**\n\n== Ensuite ==", "premier\n\nsecond",
            "```\n= pas un titre =\n```\n= vrai =", "% commentaire\n- liste\n\ntexte [lien http://a.fr]",
            "\n\n# Markdown\nx", "ligne un\nligne deux\n\nautre",
        ).forEach {
            assertEquals(it, extractTitle(Txt2TagsParser.parse(it), "f"), Txt2TagsParser.title(it, "f"))
        }
    }
}
