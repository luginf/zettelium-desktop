package com.zettelium.app.data.storage

import com.zettelium.app.parser.Attachments
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlin.math.sqrt

/** Réduction, import et renommage des images d'un dépôt (même rôle que côté Android). */
object ImageFiles {

    /** Ni image ni autre binaire dans l'éditeur. */
    fun isUnreadable(file: File): Boolean {
        if (Attachments.isImageName(file.name)) return true
        if (!file.isFile) return false
        val head = file.inputStream().use { it.readNBytes(8000) }
        return head.contains(0.toByte())
    }

    /** Orientation EXIF d'un JPEG (1 à 8), 1 si absente ou illisible. */
    fun exifOrientation(b: ByteArray): Int = runCatching {
        fun u8(i: Int) = b[i].toInt() and 0xFF
        if (u8(0) != 0xFF || u8(1) != 0xD8) return 1
        var i = 2
        while (u8(i) == 0xFF && u8(i + 1) != 0xDA) {
            val length = (u8(i + 2) shl 8) or u8(i + 3)
            if (u8(i + 1) == 0xE1 && String(b, i + 4, 4, Charsets.US_ASCII) == "Exif") {
                val tiff = i + 10
                val little = u8(tiff) == 'I'.code
                fun u16(p: Int) = if (little) u8(p) or (u8(p + 1) shl 8) else (u8(p) shl 8) or u8(p + 1)
                fun u32(p: Int) = if (little) u16(p) or (u16(p + 2) shl 16) else (u16(p) shl 16) or u16(p + 2)
                val ifd = tiff + u32(tiff + 4)
                for (n in 0 until u16(ifd)) {
                    val entry = ifd + 2 + n * 12
                    if (u16(entry) == 0x0112) return u16(entry + 8)
                }
                return 1
            }
            i += 2 + length
        }
        1
    }.getOrDefault(1)

    private fun redraw(source: BufferedImage, width: Int, height: Int, alpha: Boolean, transform: AffineTransform): BufferedImage {
        val out = BufferedImage(width, height, if (alpha) BufferedImage.TYPE_INT_ARGB else BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g.drawImage(source, transform, null)
        g.dispose()
        return out
    }

    private fun orient(image: BufferedImage, orientation: Int, alpha: Boolean): BufferedImage {
        if (orientation !in 2..8) return image
        val w = image.width.toDouble()
        val h = image.height.toDouble()
        val m = when (orientation) {
            2 -> AffineTransform(-1.0, 0.0, 0.0, 1.0, w, 0.0)
            3 -> AffineTransform(-1.0, 0.0, 0.0, -1.0, w, h)
            4 -> AffineTransform(1.0, 0.0, 0.0, -1.0, 0.0, h)
            5 -> AffineTransform(0.0, 1.0, 1.0, 0.0, 0.0, 0.0)
            6 -> AffineTransform(0.0, 1.0, -1.0, 0.0, h, 0.0)
            7 -> AffineTransform(0.0, -1.0, -1.0, 0.0, h, w)
            else -> AffineTransform(0.0, -1.0, 1.0, 0.0, 0.0, w)
        }
        val swapped = orientation >= 5
        return redraw(image, if (swapped) image.height else image.width, if (swapped) image.width else image.height, alpha, m)
    }

    private fun encode(image: BufferedImage, png: Boolean): ByteArray {
        val out = ByteArrayOutputStream()
        if (png) {
            ImageIO.write(image, "png", out)
        } else {
            val writer = ImageIO.getImageWritersByFormatName("jpg").next()
            val param = writer.defaultWriteParam.apply {
                compressionMode = ImageWriteParam.MODE_EXPLICIT
                compressionQuality = 0.85f
            }
            ImageIO.createImageOutputStream(out).use { stream ->
                writer.output = stream
                writer.write(null, IIOImage(image, null, null), param)
            }
            writer.dispose()
        }
        return out.toByteArray()
    }

    /** Largeur et hauteur affichées (EXIF compris), sans décoder l'image ; `null` si illisible. */
    fun dimensions(bytes: ByteArray): Pair<Int, Int>? = runCatching {
        ImageIO.createImageInputStream(ByteArrayInputStream(bytes)).use { stream ->
            val reader = ImageIO.getImageReaders(stream).asSequence().firstOrNull() ?: return null
            try {
                reader.input = stream
                val w = reader.getWidth(0)
                val h = reader.getHeight(0)
                if (exifOrientation(bytes) >= 5) h to w else w to h
            } finally {
                reader.dispose()
            }
        }
    }.getOrNull()

    /**
     * Version d'au plus [maxBytes] (JPEG, ou PNG si [png]) ; `null` si impossible. Pas pour les GIF.
     * [maxSide] > 0 : grand côté ramené à [maxSide] pixels, un seul encodage, [maxBytes] ignoré.
     */
    fun shrink(bytes: ByteArray, png: Boolean, maxBytes: Int, maxSide: Int = 0): ByteArray? = runCatching {
        val read = ImageIO.read(ByteArrayInputStream(bytes)) ?: return null
        var image = redraw(read, read.width, read.height, png, AffineTransform())
        image = orient(image, exifOrientation(bytes), png)
        if (maxSide > 0) {
            val (width, height) = Attachments.fitSide(image.width, image.height, maxSide)
            if (width != image.width) {
                image = redraw(image, width, height, png, AffineTransform.getScaleInstance(width.toDouble() / image.width, height.toDouble() / image.height))
            }
            return encode(image, png)
        }
        repeat(10) {
            val encoded = encode(image, png)
            if (encoded.size <= maxBytes) return encoded
            val ratio = (sqrt(maxBytes.toDouble() / encoded.size) * 0.95).coerceAtMost(0.9)
            val width = (image.width * ratio).toInt().coerceAtLeast(1)
            val height = (image.height * ratio).toInt().coerceAtLeast(1)
            image = redraw(image, width, height, png, AffineTransform.getScaleInstance(width.toDouble() / image.width, height.toDouble() / image.height))
        }
        null
    }.getOrNull()

    fun folderFiles(root: File, folder: String): Set<String> =
        File(root, folder).listFiles()?.filter { it.isFile }?.mapTo(HashSet()) { it.name } ?: emptySet()

    /** Écrit l'image dans le dépôt et renvoie le chemin à mettre dans la note ; [idBase] non nul : `idBase.NN.ext`. */
    fun import(root: File, noteFolder: String, inMedia: Boolean, bytes: ByteArray, stem: String, ext: String, idBase: String?): String {
        val folder = if (inMedia) Attachments.MEDIA_DIR else noteFolder
        val dir = File(root, folder).apply { mkdirs() }
        val taken = dir.list()?.mapTo(HashSet()) { it.lowercase() } ?: HashSet<String>()
        val name = if (idBase != null) Attachments.indexedName(idBase, ext, taken) else Attachments.freeName(stem, ext, taken)
        val target = File(dir, name)
        check(target.createNewFile()) { "existe déjà : $target" }
        target.writeBytes(bytes)
        return Attachments.relativePath(noteFolder, folder, name)
    }

    /** Renomme sans jamais écraser ([renames] : chemin relatif au dépôt -> nouveau nom) ; renvoie ceux faits. */
    fun renameFiles(root: File, renames: Map<String, String>): Map<String, String> = renames.filter { (path, newName) ->
        val source = File(root, path)
        val target = File(source.parentFile, newName)
        source.isFile && target.parentFile == source.parentFile && !target.exists() && source.renameTo(target)
    }
}
