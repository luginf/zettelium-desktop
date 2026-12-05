package com.zettelium.app.data.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO

class ImageFilesTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun jpeg(width: Int, height: Int, orientation: Int?): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val random = java.util.Random(1)
        for (x in 0 until width) for (y in 0 until height) image.setRGB(x, y, random.nextInt(0xFFFFFF))
        val out = ByteArrayOutputStream().also { ImageIO.write(image, "jpg", it) }.toByteArray()
        if (orientation == null) return out
        // APP1 minimal : en-tête TIFF petit-boutiste et une seule entrée, l'orientation.
        val exif = byteArrayOf(0xFF.toByte(), 0xE1.toByte(), 0, 34) + "Exif".toByteArray() + byteArrayOf(
            0, 0, 73, 73, 42, 0, 8, 0, 0, 0, 1, 0, 0x12, 1, 3, 0, 1, 0, 0, 0, orientation.toByte(), 0, 0, 0, 0, 0, 0, 0,
        )
        return out.copyOfRange(0, 2) + exif + out.copyOfRange(2, out.size)
    }

    @Test
    fun `shrink respects the limit and applies the EXIF orientation`() {
        val source = jpeg(400, 200, 6)
        assertEquals(6, ImageFiles.exifOrientation(source))
        val small = ImageFiles.shrink(source, png = false, maxBytes = 8_000)!!
        assertTrue(small.size <= 8_000)
        val image = ImageIO.read(ByteArrayInputStream(small))
        assertTrue(image.height > image.width)
    }

    @Test
    fun `shrink by longest side, dimensions follow EXIF`() {
        val source = jpeg(400, 200, 6)
        assertEquals(200 to 400, ImageFiles.dimensions(source))
        val small = ImageFiles.shrink(source, png = false, maxBytes = 0, maxSide = 100)!!
        val image = ImageIO.read(ByteArrayInputStream(small))
        assertEquals(50, image.width)
        assertEquals(100, image.height)
        assertEquals(null, ImageFiles.dimensions(byteArrayOf(1, 2, 3)))
    }

    @Test
    fun `import never overwrites, rename never replaces an existing file`() {
        val root = tmp.root
        assertEquals("../media/a-b.jpg", ImageFiles.import(root, "notes", true, byteArrayOf(1), "a b", "jpg", null))
        assertEquals("../media/a-b-2.jpg", ImageFiles.import(root, "notes", true, byteArrayOf(2), "a b", "jpg", null))
        assertEquals("id1.01.jpg", ImageFiles.import(root, "", false, byteArrayOf(3), "x", "jpg", "id1"))
        assertEquals(emptyMap<String, String>(), ImageFiles.renameFiles(root, mapOf("media/a-b.jpg" to "a-b-2.jpg")))
        assertEquals(1, ImageFiles.renameFiles(root, mapOf("media/a-b.jpg" to "z.jpg")).size)
        assertEquals(listOf<Byte>(1), File(root, "media/z.jpg").readBytes().toList())
    }

    @Test
    fun `images and binary files are unreadable, images are never notes`() {
        assertTrue(ImageFiles.isUnreadable(tmp.newFile("x.PNG")))
        assertTrue(ImageFiles.isUnreadable(tmp.newFile("x.bin").apply { writeBytes(byteArrayOf(65, 0)) }))
        assertTrue(!ImageFiles.isUnreadable(tmp.newFile("x.txt").apply { writeText("salut") }))
        assertTrue(!FileRepositoryAccess.isRecognizedNote("x.jpg", listOf("txt", "jpg"), allExtensions = true))
    }
}
