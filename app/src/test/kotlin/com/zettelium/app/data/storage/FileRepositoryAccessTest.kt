package com.zettelium.app.data.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Tests JVM purs sur de vrais fichiers temporaires (`Files.createTempDirectory`) — même
 * discipline que `LinkRepairTest`/`IndexerTest` pour toute logique touchant `java.io.File`.
 * Couvre les opérations de fichier ajoutées round 4 (audit de fidélité vs Android : renommer/
 * déplacer/dupliquer/supprimer une note, absentes jusque-là côté desktop).
 */
class FileRepositoryAccessTest {

    @Test
    fun `writeNote creates a new file with the given content`() {
        val root = Files.createTempDirectory("write").toFile()
        val file = File(root, "note.txt")

        FileRepositoryAccess.writeNote(file, "hello")

        assertEquals("hello", file.readText())
    }

    @Test
    fun `writeNote replaces existing content without leaving a temp file behind`() {
        val root = Files.createTempDirectory("write").toFile()
        val file = File(root, "note.txt").apply { writeText("old content") }

        FileRepositoryAccess.writeNote(file, "new content")

        assertEquals("new content", file.readText())
        assertEquals(listOf("note.txt"), root.list()?.toList())
    }

    @Test
    fun `renameNote renames within the same directory and adds the extension if missing`() {
        val root = Files.createTempDirectory("rename").toFile()
        val file = File(root, "old.txt").apply { writeText("contenu") }

        val renamed = FileRepositoryAccess.renameNote(file, "new", listOf("txt"))

        assertEquals("new.txt", renamed?.name)
        assertTrue(renamed!!.exists())
        assertFalse(file.exists())
        assertEquals("contenu", renamed.readText())
    }

    @Test
    fun `renameNote keeps an already-recognized extension as typed`() {
        val root = Files.createTempDirectory("rename").toFile()
        val file = File(root, "old.txt").apply { writeText("x") }

        val renamed = FileRepositoryAccess.renameNote(file, "new.md", listOf("txt", "md"))

        assertEquals("new.md", renamed?.name)
    }

    @Test
    fun `renameNote refuses to overwrite an existing file`() {
        val root = Files.createTempDirectory("rename").toFile()
        val file = File(root, "old.txt").apply { writeText("a") }
        File(root, "existing.txt").writeText("b")

        val renamed = FileRepositoryAccess.renameNote(file, "existing", listOf("txt"))

        assertNull(renamed)
        assertTrue(file.exists())
        assertEquals("b", File(root, "existing.txt").readText())
    }

    @Test
    fun `renameNote rejects a blank name`() {
        val root = Files.createTempDirectory("rename").toFile()
        val file = File(root, "old.txt").apply { writeText("a") }

        assertNull(FileRepositoryAccess.renameNote(file, "   ", listOf("txt")))
        assertTrue(file.exists())
    }

    @Test
    fun `deleteNote removes the file`() {
        val root = Files.createTempDirectory("delete").toFile()
        val file = File(root, "note.txt").apply { writeText("a") }

        assertTrue(FileRepositoryAccess.deleteNote(file))
        assertFalse(file.exists())
    }

    @Test
    fun `duplicateNote copies with a _copy suffix before the extension`() {
        val root = Files.createTempDirectory("dup").toFile()
        val file = File(root, "note.txt").apply { writeText("contenu") }

        val result = FileRepositoryAccess.duplicateNote(file) as FileRepositoryAccess.DuplicateResult.Duplicated

        assertEquals("note_copy.txt", result.file.name)
        assertEquals("contenu", result.file.readText())
        assertTrue(file.exists())
    }

    @Test
    fun `duplicateNote reports a collision instead of overwriting`() {
        val root = Files.createTempDirectory("dup").toFile()
        val file = File(root, "note.txt").apply { writeText("a") }
        File(root, "note_copy.txt").writeText("existing")

        val result = FileRepositoryAccess.duplicateNote(file)

        assertEquals(FileRepositoryAccess.DuplicateResult.AlreadyExists, result)
        assertEquals("existing", File(root, "note_copy.txt").readText())
    }

    @Test
    fun `moveNote copies to the target directory and removes the source`() {
        val root = Files.createTempDirectory("move").toFile()
        val file = File(root, "note.txt").apply { writeText("contenu") }
        val targetDir = File(root, "sub")

        val result = FileRepositoryAccess.moveNote(file, targetDir) as FileRepositoryAccess.MoveResult.Moved

        assertEquals("contenu", result.file.readText())
        assertFalse(file.exists())
    }

    @Test
    fun `moveNote fails when a file with the same name already exists at the destination`() {
        val root = Files.createTempDirectory("move").toFile()
        val file = File(root, "note.txt").apply { writeText("a") }
        val targetDir = File(root, "sub").apply { mkdirs() }
        File(targetDir, "note.txt").writeText("existing")

        val result = FileRepositoryAccess.moveNote(file, targetDir)

        assertEquals(FileRepositoryAccess.MoveResult.Failed, result)
        assertTrue(file.exists())
    }

    @Test
    fun `ensureExtension leaves a recognized extension untouched`() {
        assertEquals("a.txt", FileRepositoryAccess.ensureExtension("a.txt", listOf("txt", "md")))
    }

    @Test
    fun `ensureExtension appends the first configured extension when missing`() {
        assertEquals("a.txt", FileRepositoryAccess.ensureExtension("a", listOf("txt", "md")))
    }

    @Test
    fun `freeNoteName bumps the trailing number past existing notes`() {
        val dir = java.nio.file.Files.createTempDirectory("derived").toFile()
        assertEquals("a.b01", FileRepositoryAccess.freeNoteName(dir, "a.b01", listOf("txt")))
        java.io.File(dir, "a.b01.txt").writeText("")
        java.io.File(dir, "a.b02.txt").writeText("")
        assertEquals("a.b03", FileRepositoryAccess.freeNoteName(dir, "a.b01", listOf("txt")))
        assertEquals("a.b", FileRepositoryAccess.baseName("a.b.txt"))
    }

    @Test
    fun countNotesIsRecursiveAndSkipsImagesAndBackups() {
        val root = Files.createTempDirectory("count").toFile()
        java.io.File(root, "a/b").mkdirs()
        java.io.File(root, "backups").mkdirs()
        java.io.File(root, "c").mkdirs()
        listOf("r.md", "a/a1.md", "a/b/b1.md", "a/b/b2.txt", "a/pic.png", "a/x.bin", "backups/old.md")
            .forEach { java.io.File(root, it).writeText("") }
        val counts = FileRepositoryAccess.countNotes(root, listOf("md", "txt"), false)
        assertEquals(4, counts[""])
        assertEquals(3, counts["a"])
        assertEquals(2, counts["a/b"])
        assertEquals(0, counts["c"])
        assertEquals(null, counts["backups"])
        root.deleteRecursively()
    }
}
