package com.zettelium.app.ui

import androidx.compose.ui.graphics.luminance
import com.zettelium.app.data.Repository
import com.zettelium.app.data.storage.AppConfig
import com.zettelium.app.data.storage.AppConfigState
import com.zettelium.app.i18n.Strings
import com.zettelium.app.plugin.PluginHost
import java.nio.file.Files
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupThemeHelpTest {
    private val config = AppConfigState(
        repositories = listOf(Repository(id = "r", rootPath = "/x", displayName = "x", order = 0)),
        lastOpenedRepositoryId = "r", lastOpenedPath = "a.txt", lastOpenedLine = 3, lastRepositoryId = "r",
    )

    private fun start(mode: String, exists: Boolean = true) =
        initialScreen(config.copy(startupMode = mode), { _, _ -> exists }, { exists })

    @Test
    fun `startup mode picks the note, the repository or home`() {
        assertEquals(Screen.Editor("r", "a.txt", initialLine = 3), start("last_note"))
        assertEquals(Screen.Browser("r"), start("last_repo"))
        assertEquals(Screen.RepositoryList, start("home"))
        assertEquals(Screen.RepositoryList, start("last_note", exists = false))
        assertEquals(Screen.RepositoryList, start("last_repo", exists = false))
    }

    @Test
    fun `startup mode and last repository survive a reload`() {
        val dir = Files.createTempDirectory("cfg").toFile()
        AppConfig.save(config.copy(startupMode = "last_repo"), dir)
        val loaded = AppConfig.load(dir)
        assertEquals("last_repo", loaded.startupMode)
        assertEquals("r", loaded.lastRepositoryId)
    }

    @Test
    fun `untouched old id defaults are upgraded, custom ones kept`() {
        val dir = Files.createTempDirectory("cfg").toFile()
        AppConfig.save(AppConfigState(idPattern = "\\d{14}", idGenerationFormat = "%Y%M%D%h%m%s"), dir)
        assertEquals(AppConfigState().idPattern, AppConfig.load(dir).idPattern)
        assertEquals(AppConfigState().idGenerationFormat, AppConfig.load(dir).idGenerationFormat)
        AppConfig.save(AppConfigState(idPattern = "\\d{14}", idGenerationFormat = "z%Y%M%D"), dir)
        assertEquals("\\d{14}", AppConfig.load(dir).idPattern)
    }

    @Test
    fun `every palette gives readable app colors`() {
        (EDITOR_COLOR_SCHEMES.values + ZETTELIUM_PALETTE).forEach { palette ->
            listOf(true, false).forEach { dark ->
                val colors = appColorScheme(palette, dark)
                assertTrue("$palette $dark", abs(colors.onSurface.luminance() - colors.surfaceContainerHighest.luminance()) > 0.12f)
                assertEquals(dark, colors.background.luminance() < 0.5f)
                val wanted = 4.5f
                listOf(colors.primary, colors.secondary).forEach {
                    assertTrue("$palette $dark ${contrast(it, colors.background)}", contrast(it, colors.background) >= wanted - 0.01f)
                }
                assertTrue(contrast(colors.onPrimary, colors.primary) >= wanted - 0.01f)
            }
        }
    }

    @Test
    fun `custom palette overrides a provided one of the same name`() {
        val custom = ZETTELIUM_PALETTE
        assertEquals(custom, resolvePalette("nord", mapOf("nord" to custom)))
        assertEquals(ZETTELIUM_PALETTE, resolvePalette("material", emptyMap()))
    }

    @Test
    fun `every language has the same keys and placeholders`() {
        fun load(code: String) = java.util.Properties().apply {
            Strings::class.java.getResourceAsStream("/i18n/Messages_$code.properties")!!.reader(Charsets.UTF_8).use { load(it) }
        }
        fun placeholders(value: String) = Regex("%\\d\\$[sd]|%s").findAll(value).map { it.value }.sorted().toList()
        val reference = load("fr")
        Strings.LANGUAGES.forEach { code ->
            val bundle = load(code)
            assertEquals(code, reference.stringPropertyNames(), bundle.stringPropertyNames())
            reference.stringPropertyNames().forEach {
                assertEquals("$code $it", placeholders(reference.getProperty(it)), placeholders(bundle.getProperty(it)))
            }
        }
    }

    @Test
    fun `plugin names fall back to english`() {
        val source = "var Plugin = { name: { fr: 'Nom', en: 'Name' }, action: function () {} };"
        assertEquals("Name", PluginHost.readName(source, "de"))
    }

    @Test
    fun `help has every shortcut placeholder filled`() {
        Strings.LANGUAGES.forEach { assertFalse(helpText(it, emptyMap()).contains("{{")) }
    }
}
