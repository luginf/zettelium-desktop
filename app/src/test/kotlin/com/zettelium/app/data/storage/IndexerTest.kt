package com.zettelium.app.data.storage

import com.zettelium.app.data.Repository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.UUID

class IndexerTest {
    private val idPattern = "\\d{14}"

    private fun newRepo(root: File): Repository =
        Repository(id = UUID.randomUUID().toString(), rootPath = root.absolutePath, displayName = root.name)

    @Test
    fun `searchByContent finds notes containing the query, case-insensitively`() {
        val root = Files.createTempDirectory("indexer").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()
        File(root, "a.txt").writeText("Bonjour le monde")
        File(root, "b.txt").writeText("autre chose")
        indexer.indexRepository(repo, listOf("txt"), false, idPattern, forceFull = true)

        val results = indexer.searchByContent(listOf(repo), "MONDE")

        assertEquals(1, results.size)
        assertEquals("a.txt", results.first().first.fileName)
    }

    @Test
    fun `searchByContent returns empty list for blank query`() {
        val root = Files.createTempDirectory("indexer").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()
        File(root, "a.txt").writeText("contenu")
        indexer.indexRepository(repo, listOf("txt"), false, idPattern, forceFull = true)

        assertTrue(indexer.searchByContent(listOf(repo), "").isEmpty())
        assertTrue(indexer.searchByContent(listOf(repo), "   ").isEmpty())
    }

    @Test
    fun `searchByContent covers multiple repositories`() {
        val rootA = Files.createTempDirectory("indexerA").toFile()
        val rootB = Files.createTempDirectory("indexerB").toFile()
        val repoA = newRepo(rootA)
        val repoB = newRepo(rootB)
        val indexer = Indexer()
        File(rootA, "a.txt").writeText("clé partagée")
        File(rootB, "b.txt").writeText("clé partagée aussi")
        indexer.indexRepository(repoA, listOf("txt"), false, idPattern, forceFull = true)
        indexer.indexRepository(repoB, listOf("txt"), false, idPattern, forceFull = true)

        val results = indexer.searchByContent(listOf(repoA, repoB), "clé partagée")

        assertEquals(2, results.size)
    }

    @Test
    fun `tagCounts aggregates tags across notes, sorted by frequency then alphabetically`() {
        val root = Files.createTempDirectory("indexer").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()
        File(root, "a.txt").writeText("#alpha #beta")
        File(root, "b.txt").writeText("#alpha")
        File(root, "c.txt").writeText("#gamma")
        indexer.indexRepository(repo, listOf("txt"), false, idPattern, forceFull = true)

        val counts = indexer.tagCounts(listOf(repo))

        assertEquals(listOf("alpha" to 2, "beta" to 1, "gamma" to 1), counts)
    }

    @Test
    fun `indexRepository picks up title, zkId and tags from content`() {
        val root = Files.createTempDirectory("indexer").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()
        File(root, "note.txt").writeText("= Mon titre =\n20260101120000 #important\n")

        val entries = indexer.indexRepository(repo, listOf("txt"), false, idPattern, forceFull = true)

        assertEquals(1, entries.size)
        val note = entries.first()
        assertEquals("Mon titre", note.title)
        assertEquals("20260101120000", note.zkId)
        assertEquals(setOf("important"), note.tags)
    }

    @Test
    fun `foldForSearch strips accents and lowercases unless sensitive`() {
        assertEquals("depart", foldForSearch("Départ", sensitive = false))
        assertEquals("Départ", foldForSearch("Départ", sensitive = true))
    }

    @Test
    fun `searchWithoutId keeps only notes without a zettelkasten id`() {
        val root = Files.createTempDirectory("indexer").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()
        File(root, "20240101120000 avec id.txt").writeText("contenu")
        File(root, "sans id.txt").writeText("contenu")
        File(root, "autre sans.txt").writeText("contenu")
        indexer.indexRepository(repo, listOf("txt"), false, idPattern, forceFull = true)

        assertEquals(setOf("sans id.txt", "autre sans.txt"), indexer.searchWithoutId(repo.id).map { it.fileName }.toSet())
        assertEquals(listOf("autre sans.txt"), indexer.searchWithoutId(repo.id, "AUTRE").map { it.fileName })
    }

    @Test
    fun `searchByName ignores accents by default`() {
        val root = Files.createTempDirectory("indexer").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()
        File(root, "depart.txt").writeText("contenu")
        indexer.indexRepository(repo, listOf("txt"), false, idPattern, forceFull = true)

        assertEquals(1, indexer.searchByName(repo.id, "départ").size)
        assertEquals(1, indexer.searchByName(repo.id, "DEPART").size)
    }

    @Test
    fun `searchByName respects accent-sensitive mode`() {
        val root = Files.createTempDirectory("indexer").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()
        File(root, "depart.txt").writeText("contenu")
        indexer.indexRepository(repo, listOf("txt"), false, idPattern, forceFull = true)

        assertTrue(indexer.searchByName(repo.id, "départ", sensitive = true).isEmpty())
        assertEquals(1, indexer.searchByName(repo.id, "depart", sensitive = true).size)
    }

    @Test
    fun `searchByContent ignores accents by default`() {
        val root = Files.createTempDirectory("indexer").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()
        File(root, "a.txt").writeText("le départ est proche")
        indexer.indexRepository(repo, listOf("txt"), false, idPattern, forceFull = true)

        assertEquals(1, indexer.searchByContent(listOf(repo), "depart").size)
    }

    @Test
    fun `searchByName matches the file name only, never the title`() {
        val root = Files.createTempDirectory("indexer").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()
        File(root, "a.txt").writeText("= Un titre bien distinct =\ncontenu")
        indexer.indexRepository(repo, listOf("txt"), false, idPattern, forceFull = true)

        assertTrue(indexer.searchByName(repo.id, "titre").isEmpty())
        assertEquals(1, indexer.searchByName(repo.id, "a.txt").size)
    }

    @Test
    fun `contentExcerpt returns null when there is no match`() {
        assertEquals(null, contentExcerpt("le départ est proche", "arrivee"))
    }

    @Test
    fun `contentExcerpt centers on the match, folding accents and case`() {
        val excerpt = contentExcerpt("un deux trois quatre cinq DEPART six sept huit neuf", "depart")
        assertTrue(excerpt != null && excerpt.contains("DEPART") && excerpt.contains("cinq") && excerpt.contains("six"))
    }

    @Test
    fun `contentExcerpt keeps only contextWords on each side and marks truncation`() {
        val words = (1..30).joinToString(" ") { "mot$it" }
        val content = "$words CIBLE $words"
        val excerpt = contentExcerpt(content, "cible", contextWords = 10)!!
        assertTrue(excerpt.startsWith("…"))
        assertTrue(excerpt.endsWith("…"))
        assertTrue(excerpt.contains("mot21 mot22 mot23 mot24 mot25 mot26 mot27 mot28 mot29 mot30 CIBLE"))
        assertTrue(!excerpt.contains("mot20 "))
    }

    @Test
    fun `listNames lists notes without indexing them and keeps what is already known`() {
        val root = Files.createTempDirectory("indexer").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()
        File(root, "sub").mkdirs()
        File(root, "depart.txt").writeText("= Un titre =")
        File(root, "sub/autre.txt").writeText("bonjour")

        val names = indexer.listNames(repo, listOf("txt"), false)
        assertEquals(setOf("depart.txt", "sub/autre.txt"), names.map { it.path }.toSet())
        assertEquals("depart.txt", names.first { it.path == "depart.txt" }.title)
        assertTrue(indexer.entries(repo.id).isEmpty())
        assertEquals(listOf("depart.txt"), indexer.filterByName(names, "DÉP").map { it.path })

        indexer.indexNote(repo, File(root, "depart.txt"), idPattern)
        assertEquals("Un titre", indexer.listNames(repo, listOf("txt"), false).first { it.path == "depart.txt" }.title)
    }

    @Test
    fun `searchByContent works from a list of names and can be interrupted`() {
        val root = Files.createTempDirectory("indexer").toFile()
        val repo = newRepo(root)
        val indexer = Indexer()
        repeat(5) { File(root, "n$it.txt").writeText("bonjour $it") }
        val names = indexer.listNames(repo, listOf("txt"), false)

        assertEquals(listOf("n3.txt"), indexer.searchByContent(listOf(repo), "bonjour 3", notes = names).map { it.first.path })

        var read = 0
        val stopped = runCatching {
            indexer.searchByContent(listOf(repo), "bonjour", notes = names) { if (++read == 2) throw InterruptedException() }
        }
        assertTrue(stopped.exceptionOrNull() is InterruptedException)
        assertEquals(2, read)
    }
}
