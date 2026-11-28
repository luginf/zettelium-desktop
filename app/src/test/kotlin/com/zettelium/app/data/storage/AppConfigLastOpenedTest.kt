package com.zettelium.app.data.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.file.Files

class AppConfigLastOpenedTest {
    @Test
    fun `last opened note and disabled plugins survive a save-load round trip`() {
        val dir = Files.createTempDirectory("zcfg").toFile()
        try {
            val state = AppConfigState(
                lastOpenedRepositoryId = "r1",
                lastOpenedPath = "sub/note.txt",
                lastOpenedLine = 42,
                disabledPlugins = setOf("a.js", "b.js"),
            )
            AppConfig.save(state, dir)
            val loaded = AppConfig.load(dir)
            assertEquals("r1", loaded.lastOpenedRepositoryId)
            assertEquals("sub/note.txt", loaded.lastOpenedPath)
            assertEquals(42, loaded.lastOpenedLine)
            assertEquals(setOf("a.js", "b.js"), loaded.disabledPlugins)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `defaults have no last opened note`() {
        assertNull(AppConfigState().lastOpenedPath)
    }
}
