package com.zettelium.app.data.storage

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RepoSettingsFileTest {
    private fun tmp(): File = Files.createTempDirectory("zjson").toFile()

    @Test
    fun missingFileGivesNull() {
        assertNull(RepoSettingsFile.readFavorites(tmp()))
    }

    @Test
    fun roundTripKeepsUnknownKeysAndEscapes() {
        val root = tmp()
        File(root, RepoSettingsFile.NAME).writeText("""{"other": {"a": [1, 2.5, true, null]}, "favorites": ["x.txt"]}""")
        assertTrue(RepoSettingsFile.writeFavorites(root, setOf("b \"q\".txt", "dir/é.txt")))
        assertEquals(setOf("b \"q\".txt", "dir/é.txt"), RepoSettingsFile.readFavorites(root))
        assertTrue(File(root, RepoSettingsFile.NAME).readText().contains("\"other\""))
    }

    @Test
    fun corruptFileIsNotOverwritten() {
        val root = tmp()
        File(root, RepoSettingsFile.NAME).writeText("{ pas du json")
        assertNull(RepoSettingsFile.readFavorites(root))
        assertEquals(false, RepoSettingsFile.writeFavorites(root, setOf("a.txt")))
        assertEquals("{ pas du json", File(root, RepoSettingsFile.NAME).readText())
    }
}
