package com.zettelium.app.data.storage

import com.zettelium.app.data.Repository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.UUID

/**
 * Tests JVM purs sur de vrais fichiers temporaires (`Files.createTempDirectory`) — même
 * discipline que le reste du projet pour toute logique touchant `java.io.File`, pas de
 * fixtures purement en mémoire pour ce module qui manipule explicitement le disque.
 */
class LinkRepairTest {
    private val idPattern = "\\d{14}"

    private fun newRepo(root: File): Repository =
        Repository(id = UUID.randomUUID().toString(), rootPath = root.absolutePath, displayName = root.name)

    @Test
    fun `repairAllLinks rewrites a stale link target after a rename`() {
        val root = Files.createTempDirectory("linkrepair").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()

        File(root, "cible-renommee.txt").writeText("titre\n20260101120000\n")
        File(root, "source.txt").writeText("voir [[ancien-nom|20260101120000]]\n")
        indexer.indexRepository(repo, listOf("txt"), false, idPattern, forceFull = true)

        val repaired = LinkRepair.repairAllLinks(repo, indexer, idPattern)

        assertEquals(1, repaired)
        assertEquals(
            // `Repository.includeExtensionInLinks` par défaut `false` -> l'extension est
            // retirée de la cible réparée (`ZettelkastenLinks.linkTarget`).
            "voir [[cible-renommee|20260101120000]]\n",
            File(root, "source.txt").readText(),
        )
    }

    @Test
    fun `repairAllLinks leaves already-correct links untouched`() {
        val root = Files.createTempDirectory("linkrepair").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()

        File(root, "cible.txt").writeText("20260101120000\n")
        File(root, "source.txt").writeText("voir [[cible|20260101120000]]\n")
        indexer.indexRepository(repo, listOf("txt"), false, idPattern, forceFull = true)

        val repaired = LinkRepair.repairAllLinks(repo, indexer, idPattern)

        assertEquals(0, repaired)
    }

    @Test
    fun `findBacklinks finds notes referencing a zkId, excluding a given path`() {
        val root = Files.createTempDirectory("linkrepair").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()

        File(root, "cible.txt").writeText("20260101120000\n")
        File(root, "backlinker.txt").writeText("voir [[cible.txt|20260101120000]]\n")
        File(root, "unrelated.txt").writeText("rien ici\n")
        indexer.indexRepository(repo, listOf("txt"), false, idPattern, forceFull = true)

        val backlinks = LinkRepair.findBacklinks(repo, indexer, "20260101120000", excludePath = "cible.txt")

        assertEquals(1, backlinks.size)
        assertEquals("backlinker.txt", backlinks.first().fileName)
    }

    @Test
    fun `repairBacklinksFor excludes the currently open note`() {
        val root = Files.createTempDirectory("linkrepair").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()

        File(root, "cible-renommee.txt").writeText("20260101120000\n")
        File(root, "open-note.txt").writeText("voir [[ancien-nom|20260101120000]]\n")
        indexer.indexRepository(repo, listOf("txt"), false, idPattern, forceFull = true)

        val repaired = LinkRepair.repairBacklinksFor(
            repo, indexer, "20260101120000", "cible-renommee.txt", excludePath = "open-note.txt", idPattern = idPattern,
        )

        assertEquals(0, repaired)
        assertTrue(File(root, "open-note.txt").readText().contains("ancien-nom"))
    }
}
