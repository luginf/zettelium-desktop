package com.zettelium.app.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.zettelium.app.data.storage.AppConfig
import com.zettelium.app.data.storage.AppConfigState
import com.zettelium.app.i18n.tr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.nio.file.Files

class FilePickerTest {
    @get:Rule
    val rule = createComposeRule()

    private fun tree(): File = Files.createTempDirectory("picker").toFile().apply {
        listOf("Zoo", "été", "alpha", ".caché").forEach { File(this, it).mkdir() }
        listOf("b.png", "A.PNG", "note.txt").forEach { File(this, it).writeText("") }
    }

    @Test
    fun `folders first, filtered and sorted`() {
        val dir = tree()
        assertEquals(listOf("alpha", "été", "Zoo"), pickerEntries(dir, null, false)!!.map { it.name })
        assertEquals(listOf("alpha", "été", "Zoo", "A.PNG", "b.png"), pickerEntries(dir, setOf("png"), false)!!.map { it.name })
        assertEquals(4, pickerEntries(dir, null, true)!!.size)
        assertNull(pickerEntries(File(dir, "absent"), null, false))
    }

    @Test
    fun `usual folders and home paths`() {
        val home = File("/home/x")
        val text = "# commentaire\nXDG_DOWNLOAD_DIR=\"\$HOME/Téléchargements\"\nXDG_DESKTOP_DIR=\"\$HOME/Bureau\"\nXDG_MUSIC_DIR=\"/data/m\"\n"
        assertEquals(listOf(File(home, "Bureau"), File(home, "Téléchargements")), parseUserDirs(text, home))
        assertEquals(File(home, "notes"), expandHome("~/notes", home))
        assertEquals(File("/tmp/~a"), expandHome("/tmp/~a", home))
    }

    @Test
    fun `interface scale is bounded, rounded and saved`() {
        assertEquals(1.5f, normalizeUiScale(1.52f))
        assertEquals(UI_SCALE_MAX, normalizeUiScale(12f))
        assertEquals(1f, normalizeUiScale(Float.NaN))
        val dir = Files.createTempDirectory("cfg").toFile()
        AppConfig.save(AppConfigState(uiScale = 1.3f), dir)
        assertEquals(1.3f, AppConfig.load(dir).uiScale)
    }

    @Test(timeout = 30_000)
    fun `browse then choose a folder`() {
        val home = tree()
        val previous = System.getProperty("user.home")
        System.setProperty("user.home", home.path)
        try {
            var picked: File? = null
            rule.mainClock.autoAdvance = false
            rule.setContent { FilePickerDialog("Dossier", null, { picked = it }, {}) }
            fun settle() = repeat(10) { Thread.sleep(20); rule.mainClock.advanceTimeByFrame() }
            settle()
            rule.onNodeWithText("alpha").performClick()
            settle()
            rule.onNodeWithText(tr("picker.choose", "alpha")).performClick()
            assertEquals(File(home, "alpha"), picked)
        } finally {
            System.setProperty("user.home", previous)
        }
    }
}
