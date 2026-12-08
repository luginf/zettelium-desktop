package com.zettelium.app.data.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ImageAuditTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun write(path: String, text: String = "x") = File(tmp.root, path).apply { parentFile.mkdirs() }.also { it.writeText(text) }

    @Test
    fun `orphans are images no note mentions by link or by name`() {
        for (name in listOf("a.png", "photo été.png", "b.jpg", "orphan.gif", "media/o2.png", "mentioned.png", "backups/old.png", "plugins/p.png")) write(name)
        write("n1.txt", "[a.png] ![](<photo été.png>)")
        write("sub/n2.txt", "voir ../b.jpg")
        write("n3.txt", "j'ai mon mentioned.png dans un dossier")
        write("enc.txt", "<!-- BEGIN ENCRYPTED TEXT --\nqon-crypto: 2\n\nAAAA\n-- END ENCRYPTED TEXT -->")
        write("bin.txt", "a\u0000b")
        val result = ImageAudit.scan(tmp.root, listOf("txt"), false)!!
        assertEquals(listOf("media/o2.png", "orphan.gif"), result.orphans.map { it.path })
        assertEquals(1, result.encrypted)
        assertEquals(1, result.unreadable)
        val a = result.images.first { it.path == "a.png" }
        assertEquals(listOf("n1.txt"), result.usedBy(a))
        assertEquals(emptyList<String>(), result.usedBy(a, exceptNote = "n1.txt"))
        assertNull(result.images.firstOrNull { it.path.startsWith("backups/") || it.path.startsWith("plugins/") })
    }

    @Test
    fun `scan can be cancelled`() {
        write("n.txt", "[a.png]")
        assertNull(ImageAudit.scan(tmp.root, listOf("txt"), false, cancelled = { true }))
    }
}
