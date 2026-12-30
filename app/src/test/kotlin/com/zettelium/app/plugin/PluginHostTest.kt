package com.zettelium.app.plugin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class PluginHostTest {
    private val uppercasePlugin = """
        var Plugin = {
            name: "Majuscules",
            action: function (text) { return text.toUpperCase(); }
        };
    """.trimIndent()

    @Test
    fun `runAction executes Plugin action on the given text`() {
        assertEquals(PluginOutcome.Replace("HELLO"), PluginHost.runAction(uppercasePlugin, "hello", 0))
    }

    @Test
    fun `runAction passes the cursor as the second argument`() {
        val source = """
            var Plugin = {
                name: "Cursor",
                action: function (text, cursor) { return text.slice(0, cursor) + "|" + text.slice(cursor); }
            };
        """.trimIndent()
        assertEquals(PluginOutcome.Replace("ab|cd"), PluginHost.runAction(source, "abcd", 2))
    }

    @Test
    fun `runAction returns null when Plugin action throws`() {
        val source = """
            var Plugin = {
                name: "Broken",
                action: function () { throw new Error("boom"); }
            };
        """.trimIndent()
        assertNull(PluginHost.runAction(source, "text", 0))
    }

    @Test
    fun `runAction returns null when Plugin is absent`() {
        assertNull(PluginHost.runAction("var NotAPlugin = {};", "text", 0))
    }

    @Test
    fun `readName reads Plugin name without running action`() {
        assertEquals("Majuscules", PluginHost.readName(uppercasePlugin))
    }

    @Test
    fun `readName returns null when Plugin name is absent or blank`() {
        assertNull(PluginHost.readName("var Plugin = { action: function (t) { return t; } };"))
        assertNull(PluginHost.readName("var Plugin = { name: '   ', action: function (t) { return t; } };"))
    }

    @Test
    fun `runAction passes selection and choice as third and fourth arguments`() {
        val source = """
            var Plugin = {
                name: "Echo",
                action: function (text, cursor, selection, choice) { return selection + ":" + choice; }
            };
        """.trimIndent()
        assertEquals(PluginOutcome.Replace("sel:b"), PluginHost.runAction(source, "text", 0, "sel", "b"))
    }

    @Test
    fun `runAction maps a message object to Message`() {
        val source = """var Plugin = { action: function () { return { message: "rien" }; } };"""
        assertEquals(PluginOutcome.Message("rien"), PluginHost.runAction(source, "", 0))
    }

    @Test
    fun `runAction maps a display object to Display`() {
        val source = """
            var Plugin = { action: function () {
                return { display: { kind: "bars", title: "T", caption: "a\nb", modules: ["1011"] } };
            } };
        """.trimIndent()
        assertEquals(PluginOutcome.Display(true, "T", "a b", listOf("1011")), PluginHost.runAction(source, "", 0))
    }

    @Test
    fun `runAction returns null for an object without message or display`() {
        assertNull(PluginHost.runAction("""var Plugin = { action: function () { return { x: 1 }; } };""", "", 0))
    }

    @Test
    fun `readChoices lists declared choices`() {
        val source = """var Plugin = { choices: [{ id: "a", label: "Alpha" }, { id: "b" }], action: function () { return null; } };"""
        assertEquals(listOf(PluginChoice("a", "Alpha"), PluginChoice("b", "b")), PluginHost.readChoices(source))
    }

    @Test
    fun `readChoices is empty without choices`() {
        assertEquals(emptyList<PluginChoice>(), PluginHost.readChoices(uppercasePlugin))
        assertEquals(emptyList<PluginChoice>(), PluginHost.readChoices("not javascript ("))
    }

    @Test
    fun `parsePluginOutput rejects malformed display payloads`() {
        assertNull(parsePluginOutput("D\nmatrix\ntitle"))
        assertNull(parsePluginOutput("D\nmatrix\nt\nc\nabc"))
        assertNull(parsePluginOutput("X\nwhatever"))
        assertNull(parsePluginOutput(null))
    }

    private fun examplePlugin(): String {
        val file = File("../../zettelium-plugins/plugins/barcodes.js")
        assumeTrue(file.exists())
        return file.readText()
    }

    @Test
    fun `choicesFor filters and orders choices from options`() {
        val source = examplePlugin()
        val ids = { o: Map<String, Any?> -> PluginHost.readChoices(source, "fr", o).map { it.id } }
        assertEquals(listOf("qr", "code128", "ean13"), ids(emptyMap()))
        assertEquals(listOf("ean13", "code128"), ids(mapOf("default" to "ean13", "show_qr" to false)))
    }

    @Test
    fun `scope is read with the name, defaulting to note`() {
        val read = { body: String -> PluginHost.readInfo("var Plugin = { name: 'N', $body action: function (t) { return t; } };").scope }
        assertEquals("note", read(""))
        assertEquals("note", read("scope: 'planet',"))
        assertEquals("global", read("scope: 'global',"))
        assertEquals("repository", read("scope: 'repository',"))
        assertEquals("selection", read("scope: 'selection',"))
        assertEquals("note", PluginHost.readInfo("not javascript (").scope)
    }

    @Test
    fun `scope matrix`() {
        val allowed = { scope: String -> listOf("note", "repository", "global").map { pluginScopeAllows(scope, it) } }
        assertEquals(listOf(true, false, false), allowed("note"))
        assertEquals(listOf(true, true, false), allowed("repository"))
        assertEquals(listOf(true, true, true), allowed("global"))
        assertEquals(listOf(false, false, false), allowed("selection"))
        assertEquals(true, pluginScopeAllows("selection", "note", hasSelection = true))
        assertEquals(false, pluginScopeAllows("selection", "repository", hasSelection = true))
    }

    @Test
    fun `options button only for plugins that declare options`() {
        val dir = File("../../zettelium-plugins/plugins")
        assumeTrue(dir.isDirectory)
        val names = listOf("abc-music.js", "barcodes.js", "todays-date.js")
        assertEquals(listOf(false, true, true), com.zettelium.app.ui.readPluginEntries(names.map { File(dir, it) }).map { it.hasOptions })
    }

    @Test
    fun `code-barres example offers QR, Code 128 and EAN-13 choices`() {
        assertEquals(
            listOf(PluginChoice("qr", "QR code"), PluginChoice("code128", "Code 128"), PluginChoice("ean13", "EAN-13")),
            PluginHost.readChoices(examplePlugin()),
        )
    }

    @Test
    fun `code-barres example renders a QR code for the selection`() {
        val outcome = PluginHost.runAction(examplePlugin(), "bonjour monde", 0, "bonjour", "qr")
        assertTrue(outcome is PluginOutcome.Display)
        outcome as PluginOutcome.Display
        assertEquals(false, outcome.bars)
        assertEquals(21, outcome.modules.size)
        assertTrue(outcome.modules.all { it.length == 21 })
        assertEquals("bonjour", outcome.caption)
    }

    @Test
    fun `code-barres example renders Code 128 bars for the selection`() {
        val outcome = PluginHost.runAction(examplePlugin(), "abc", 0, "abc", "code128") as PluginOutcome.Display
        assertEquals(true, outcome.bars)
        assertEquals(1, outcome.modules.size)
        // Start B (11) + 3 symboles + contrôle (11 chacun) + arrêt (13)
        assertEquals(11 * 5 + 13, outcome.modules[0].length)
    }

    @Test
    fun `code-barres example renders EAN-13 with its three guards`() {
        val outcome = PluginHost.runAction(examplePlugin(), "", 0, "590123412345", "ean13") as PluginOutcome.Display
        assertEquals(true, outcome.bars)
        assertEquals("5 901234 123457", outcome.caption)
        val modules = outcome.modules[0]
        assertEquals(95, modules.length)
        assertEquals("101", modules.substring(0, 3))
        assertEquals("01010", modules.substring(45, 50))
        assertEquals("101", modules.substring(92))
        // 2e rang : seules les barres de garde (début, milieu, fin) sont marquées.
        assertEquals(2, outcome.modules.size)
        assertEquals("101" + "0".repeat(42) + "01010" + "0".repeat(42) + "101", outcome.modules[1])
        val bad = PluginHost.runAction(examplePlugin(), "", 0, "5901234123458", "ean13", "en")
        assertEquals(PluginOutcome.Message("EAN-13: invalid check digit (expected 7)."), bad)
    }

    @Test
    fun `code-barres example asks for a selection`() {
        val outcome = PluginHost.runAction(examplePlugin(), "abc", 0, "", "qr")
        assertTrue(outcome is PluginOutcome.Message)
    }

    private val localizedPlugin = """
        var Plugin = {
            name: { en: "Barcodes", fr: "Code-barres" },
            choices: [{ id: "a", label: { en: "Alpha", fr: "Alfa" } }],
            action: function (text, cursor, selection, choice, lang) { return lang; }
        };
    """.trimIndent()

    @Test
    fun `name and choices are localized with an english fallback`() {
        assertEquals("Code-barres", PluginHost.readName(localizedPlugin, "fr"))
        assertEquals("Barcodes", PluginHost.readName(localizedPlugin, "en"))
        assertEquals("Barcodes", PluginHost.readName(localizedPlugin, "de"))
        assertEquals(listOf(PluginChoice("a", "Alfa")), PluginHost.readChoices(localizedPlugin, "fr"))
        assertEquals(listOf(PluginChoice("a", "Alpha")), PluginHost.readChoices(localizedPlugin, "es"))
    }

    @Test
    fun `runAction passes the language as fifth argument`() {
        assertEquals(PluginOutcome.Replace("fr"), PluginHost.runAction(localizedPlugin, "", 0, "", "", "fr"))
    }

    @Test
    fun `code-barres example is named in english and french`() {
        assertEquals("Barcodes", PluginHost.readName(examplePlugin(), "en"))
        assertEquals("Code-barres", PluginHost.readName(examplePlugin(), "fr"))
        val en = PluginHost.runAction(examplePlugin(), "abc", 0, "", "qr", "en") as PluginOutcome.Message
        val fr = PluginHost.runAction(examplePlugin(), "abc", 0, "", "qr", "fr") as PluginOutcome.Message
        assertEquals("Select or copy some text first.", en.text)
        assertEquals("Sélectionnez du texte ou copiez-le d'abord.", fr.text)
    }

    @Test
    fun `stripPluginCursorMarker repositions the cursor at the marker`() {
        val (text, cursor) = stripPluginCursorMarker("== title ==\n{{cursor}}body", 0)
        assertEquals("== title ==\nbody", text)
        assertEquals(12, cursor)
    }

    @Test
    fun `stripPluginCursorMarker falls back when the marker is absent`() {
        val (text, cursor) = stripPluginCursorMarker("plain text", 3)
        assertEquals("plain text", text)
        assertEquals(3, cursor)
    }

    @Test
    fun `runAction returns an Html outcome for display kind html`() {
        val source = """
            var Plugin = {
                name: "Page",
                action: function () { return { display: { kind: "html", title: "T\nitle", html: "<p>a</p>\n<p>b</p>" } }; }
            };
        """.trimIndent()
        assertEquals(PluginOutcome.Html("T itle", "<p>a</p>\n<p>b</p>"), PluginHost.runAction(source, "", 0))
    }

    @Test
    fun `pluginHtmlDocument carries the no-network CSP`() {
        val doc = pluginHtmlDocument("A<B", "<p>x</p>")
        assertTrue(doc.contains("default-src 'none'"))
        assertTrue(doc.contains("<title>A&lt;B</title>"))
        assertTrue(doc.contains("<p>x</p>"))
    }

    @Test
    fun `abc-music example renders an html page`() {
        val file = File("../../zettelium-plugins/plugins/abc-music.js")
        assumeTrue(file.exists())
        val outcome = PluginHost.runAction(file.readText(), "X:1\nT:Test\nK:C\nCDEF|", 0, "", "", "en")
        assertTrue("got $outcome", outcome is PluginOutcome.Html)
    }

    @Test
    fun `references template follows the editor markup unless a template is chosen`() {
        val file = File("../../zettelium-plugins/plugins/reference-template.js")
        assumeTrue(file.exists())
        fun run(markup: String, options: Map<String, Any?> = emptyMap()) =
            (PluginHost.runAction(file.readText(), "", 0, options = options, markup = markup) as PluginOutcome.Replace).text
        assertTrue(run("txt2tags").startsWith("== R"))
        assertTrue(run("markdown").startsWith("## R"))
        assertTrue(run("custom").startsWith("== R"))
        assertTrue(run("markdown", mapOf("active" to "txt2tags")).startsWith("== R"))
        assertEquals("mine", run("markdown", mapOf("active" to "custom", "custom" to "mine")))
    }

    private fun derivedNote(noteName: String): PluginOutcome? {
        val file = File("../../zettelium-plugins/plugins/derived-note.js")
        assumeTrue(file.exists())
        return PluginHost.runAction(file.readText(), "", 0, noteName = noteName)
    }

    @Test
    fun `derived note keeps the prefix and selects the last part`() {
        assertEquals(PluginOutcome.NewNote("maison.bricolage.plomberie01", 17), derivedNote("maison.bricolage.plomberie"))
        assertEquals(PluginOutcome.NewNote("plomberie01", 0), derivedNote("plomberie"))
    }

    @Test
    fun `new note name cannot be a path`() {
        assertNull(parsePluginOutput("N\n0\n../x"))
        assertNull(parsePluginOutput("N\n0\na/b"))
    }

    private fun realTimer(name: String, choice: String, selection: String = ""): PluginOutcome? {
        val file = File("../../zettelium-plugins/plugins/$name")
        assumeTrue(file.exists())
        return PluginHost.runAction(file.readText(), "", 0, selection, choice, "fr")
    }

    @Test
    fun `pomodoro and timer plugins start a timer`() {
        val pomodoro = (realTimer("pomodoro.js", "25") as PluginOutcome.Timer).spec
        assertTrue(pomodoro.repeat)
        assertEquals(8, pomodoro.phases.size)
        assertEquals(TimerPhase(1500, "Travail 1/4"), pomodoro.phases[0])
        assertEquals(TimerPhase(900, "Pause longue"), pomodoro.phases[7])
        val stopwatch = (realTimer("timer.js", "stopwatch") as PluginOutcome.Timer).spec
        assertEquals(TimerSpec("Chronomètre", emptyList(), false), stopwatch)
        assertEquals(listOf(TimerPhase(150, "Minuteur")), (realTimer("timer.js", "selection", "2:30") as PluginOutcome.Timer).spec.phases)
        assertTrue(realTimer("timer.js", "selection", "abc") is PluginOutcome.Message)
    }
}
