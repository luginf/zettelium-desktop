package com.zettelium.app.ui

import com.zettelium.app.data.storage.AppConfig
import com.zettelium.app.data.storage.AppConfigState
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomFontsTest {
    private val tmp = Files.createTempDirectory("zk-fonts").toFile()

    private fun withTempDir(block: () -> Unit) {
        val saved = CustomFonts.dir
        CustomFonts.dir = File(tmp, "fonts")
        try { block() } finally { CustomFonts.dir = saved; tmp.deleteRecursively() }
    }

    @Test
    fun `rejects non font extension`() = withTempDir {
        val txt = File(tmp, "a.txt").apply { writeText("x") }
        assertNull(CustomFonts.import(txt))
    }

    @Test
    fun `rejects corrupt font file`() = withTempDir {
        val bad = File(tmp, "bad.ttf").apply { writeText("not a font") }
        assertNull(CustomFonts.import(bad))
        assertTrue(CustomFonts.list().isEmpty())
    }

    @Test
    fun `imports resolves and deletes a real font`() = withTempDir {
        val src = File("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf")
        val name = CustomFonts.import(src)
        assertEquals(src.name, name)
        assertEquals(listOf(src.name), CustomFonts.list())
        assertNotNull(resolveFontFamily(CustomFonts.familyName(src.name)))
        CustomFonts.delete(src.name)
        assertNull(resolveFontFamily(CustomFonts.familyName(src.name)))
    }

    @Test
    fun `unknown family resolves to null and generic labels resolve`() {
        assertNull(resolveFontFamily(""))
        assertNotNull(resolveFontFamily("Serif"))
    }

    @Test
    fun `preview settings round trip through config ini`() {
        val dir = Files.createTempDirectory("zk-cfg").toFile()
        val state = AppConfigState(previewFont = "custom:X.ttf", previewFontSize = 20f, previewHeadingScale = 1.5f, previewLineSpacing = 1.4f, previewMarginHorizontal = 40f)
        AppConfig.save(state, dir)
        val loaded = AppConfig.load(dir)
        assertEquals(state.previewFont, loaded.previewFont)
        assertEquals(20f, loaded.previewFontSize)
        assertEquals(1.5f, loaded.previewHeadingScale)
        assertEquals(1.4f, loaded.previewLineSpacing)
        assertEquals(40f, loaded.previewMarginHorizontal)
        dir.deleteRecursively()
    }
}
