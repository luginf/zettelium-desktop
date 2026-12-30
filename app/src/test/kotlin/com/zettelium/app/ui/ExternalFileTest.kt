package com.zettelium.app.ui

import com.zettelium.app.data.Repository
import com.zettelium.app.data.storage.AppConfigState
import com.zettelium.app.data.storage.PlainTextFile
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ExternalFileTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun keepsEncodingBomLineEndingsPermissionsAndLinks() {
        val cases = listOf(
            "é\r\nb\r\n".toByteArray(Charsets.ISO_8859_1),
            "\uFEFFé\r\nb".toByteArray(),
            "é\nb\n".toByteArray(),
        )
        for (bytes in cases) {
            val file = tmp.newFile().apply { writeBytes(bytes) }
            Files.setPosixFilePermissions(file.toPath(), PosixFilePermissions.fromString("rw-r-----"))
            val link = File(tmp.root, "lien-${file.name}").toPath()
            Files.createSymbolicLink(link, file.toPath())
            val (text, format) = PlainTextFile.read(link.toFile())
            assertTrue(text.startsWith("é\nb"))
            PlainTextFile.write(link.toFile(), text, format)
            assertArrayEquals(bytes, file.readBytes())
            assertTrue(Files.isSymbolicLink(link))
            assertEquals("rw-r-----", PosixFilePermissions.toString(Files.getPosixFilePermissions(file.toPath())))
        }
    }

    @Test fun argumentOpensInItsRepositoryOrAlone() {
        val root = tmp.newFolder("repo")
        val note = File(root, "a.md").apply { writeText("x") }
        val other = tmp.newFile("seul été.t2t")
        val config = AppConfigState(repositories = listOf(Repository("r1", root.path, "repo", 0)), noteExtensions = listOf("md", "t2t"))
        assertEquals(Screen.Editor("r1", "a.md"), fileArgumentScreen(config, note))
        assertEquals(Screen.Editor(EXTERNAL_REPOSITORY_ID, "seul été.t2t"), fileArgumentScreen(config, other))
        assertEquals(EXTERNAL_REPOSITORY_ID, fileArgumentScreen(config, File(root, "absent.md")).repositoryId)
    }

    @Test fun externalFileLeavesNoTraceInItsFolderOrConfig() {
        val configDir = tmp.newFolder("config")
        val folder = tmp.newFolder("dehors")
        val file = File(folder, "x.md").apply { writeText("# T\n") }
        val state = ZetteliumAppState(configDir, file)
        assertEquals("markdown", state.markupFor(EXTERNAL_REPOSITORY_ID, "x.md"))
        state.ensureIndexed(state.repositoryById(EXTERNAL_REPOSITORY_ID)!!)
        assertEquals(listOf("x.md"), folder.list()!!.toList())
        assertTrue(configDir.listFiles()!!.none { it.readText().contains("dehors") })
    }
}
