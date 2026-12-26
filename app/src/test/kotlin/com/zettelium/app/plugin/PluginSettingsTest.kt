package com.zettelium.app.plugin

import com.zettelium.app.data.storage.RepoSettingsFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class PluginSettingsTest {
    private val optionsPlugin = """
        var Plugin = {
            name: "Modèle",
            options: [
                { key: "active", type: "choice", default: "b", label: { en: "Active", fr: "Actif" },
                  choices: [ { id: "a", label: "A" }, { id: "b", label: { en: "B", fr: "Bé" } } ] },
                { key: "tpl", type: "longtext", default: "x{{id}}", label: "Tpl" },
                { key: "flag", type: "bool", default: true, label: "Flag" }
            ],
            action: function (text, cursor, selection, choice, lang, noteName, options) {
                return options.active + "|" + options.tpl + "|" + options.flag;
            }
        };
    """.trimIndent()

    @Test
    fun `readOptions normalizes declared options in the requested language`() {
        val options = PluginHost.readOptions(optionsPlugin, "fr")
        assertEquals(listOf("active", "tpl", "flag"), options.map { it.key })
        assertEquals("Actif", options[0].label)
        assertEquals(listOf("a" to "A", "b" to "Bé"), options[0].choices)
        assertEquals("b", options[0].default)
        assertEquals(true, options[2].default)
    }

    @Test
    fun `action receives defaults, overridden by saved values`() {
        assertEquals(PluginOutcome.Replace("b|x{{id}}|true"), PluginHost.runAction(optionsPlugin, "", 0))
        val saved = mapOf("active" to "a", "tpl" to "y", "flag" to false, "active2" to "ignored")
        assertEquals(PluginOutcome.Replace("a|y|false"), PluginHost.runAction(optionsPlugin, "", 0, options = saved))
        assertEquals(PluginOutcome.Replace("b|x{{id}}|true"), PluginHost.runAction(optionsPlugin, "", 0, options = mapOf("active" to "zzz")))
    }

    @Test
    fun `settings round trip keeps other keys of zettelium json`() {
        val dir = Files.createTempDirectory("zet-plugin-settings").toFile()
        try {
            assertTrue(RepoSettingsFile.writeFavorites(dir, setOf("a.txt")))
            val settings = PluginSettings(listOf("s.js"), listOf("t1.js", "t2.js"), mapOf("t1.js" to mapOf("tpl" to "l1\nl2", "flag" to false)))
            assertTrue(PluginSettings.write(dir, settings))
            assertEquals(settings, PluginSettings.read(dir))
            assertEquals(setOf("a.txt"), RepoSettingsFile.readFavorites(dir))
            assertEquals(PluginSettings(listOf("s.js"), listOf("t2.js"), emptyMap()), PluginSettings.read(dir).without("t1.js"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `saving options keeps the values this plugin version does not declare`() {
        val settings = PluginSettings(options = mapOf("t.js" to mapOf("custom" to "mine", "active" to "a")))
        assertEquals(mapOf("custom" to "mine", "active" to "b"), settings.withOptions("t.js", mapOf("active" to "b")).options["t.js"])
    }

    @Test
    fun `missing or malformed settings give empty values`() {
        val dir = Files.createTempDirectory("zet-plugin-settings").toFile()
        try {
            assertEquals(PluginSettings(), PluginSettings.read(dir))
            File(dir, "zettelium.json").writeText("""{"plugins": {"startup": "x", "onCreate": [1, "ok.js"], "options": {"a.js": 3}}}""")
            assertEquals(PluginSettings(emptyList(), listOf("ok.js"), emptyMap()), PluginSettings.read(dir))
        } finally {
            dir.deleteRecursively()
        }
    }
}
