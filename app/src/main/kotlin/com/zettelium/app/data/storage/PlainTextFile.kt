package com.zettelium.app.data.storage

import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Fichier hors dépôt : l'encodage, le BOM et les fins de ligne d'origine sont conservés. */
object PlainTextFile {
    data class Format(val latin1: Boolean = false, val bom: Boolean = false, val crlf: Boolean = false)

    fun read(file: File): Pair<String, Format> {
        val bytes = file.readBytes()
        var latin1 = false
        var text = try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: java.nio.charset.CharacterCodingException) {
            latin1 = true
            String(bytes, Charsets.ISO_8859_1)
        }
        val bom = text.startsWith('\uFEFF')
        if (bom) text = text.substring(1)
        val windows = text.windowed(2).count { it == "\r\n" }
        val crlf = windows > 0 && windows * 2 >= text.count { it == '\n' }
        if (crlf) text = text.replace("\r\n", "\n")
        return text to Format(latin1, bom, crlf)
    }

    /** Écriture atomique avec les permissions d'origine ; un lien symbolique reste un lien. */
    fun write(file: File, content: String, format: Format) {
        var text = if (format.crlf) content.replace("\n", "\r\n") else content
        if (format.bom) text = "\uFEFF$text"
        val latin1 = format.latin1 && Charsets.ISO_8859_1.newEncoder().canEncode(text)
        val bytes = text.toByteArray(if (latin1) Charsets.ISO_8859_1 else Charsets.UTF_8)
        val target = (if (file.exists()) file.canonicalFile else file.absoluteFile).toPath()
        if (Files.exists(target) && !Files.isWritable(target)) throw java.io.IOException("$target: read-only")
        val tmp = runCatching { Files.createTempFile(target.parent, ".zettelium-", ".tmp") }.getOrNull()
        if (tmp == null) {
            Files.write(target, bytes)
            return
        }
        try {
            Files.write(tmp, bytes)
            runCatching {
                Files.setPosixFilePermissions(
                    tmp,
                    if (Files.exists(target)) Files.getPosixFilePermissions(target)
                    else java.nio.file.attribute.PosixFilePermissions.fromString("rw-r--r--"),
                )
            }
            Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(tmp)
        }
    }
}
