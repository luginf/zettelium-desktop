package com.zettelium.app.data.storage

import com.zettelium.app.crypto.NoteCrypto
import com.zettelium.app.parser.Attachments
import java.io.File

/**
 * Images d'un dépôt et notes qui les citent : pour effacer une image à la main et repérer les
 * images orphelines. Lit les fichiers (pas l'index). `backups/` et `plugins/` ne sont pas parcourus.
 */
object ImageAudit {
    /** [path] relatif à la racine du dépôt, avec `/`. */
    data class ImageInfo(val path: String, val sizeBytes: Long) {
        val name: String get() = path.substringAfterLast('/')
    }

    /**
     * [usage] : nom normalisé ([Attachments.normalizedName]) -> chemins des notes qui le citent.
     * [encrypted] : notes avec un bloc chiffré (ce qu'il contient n'est pas lu) ; [unreadable] : illisibles ou binaires.
     */
    class Result(val images: List<ImageInfo>, val usage: Map<String, List<String>>, val noteCount: Int, val encrypted: Int, val unreadable: Int) {
        /** Notes qui citent [image], hors [exceptNote]. */
        fun usedBy(image: ImageInfo, exceptNote: String? = null): List<String> =
            usage[Attachments.normalizedName(image.name)].orEmpty().filter { it != exceptNote }

        val orphans: List<ImageInfo> get() = images.filter { usage[Attachments.normalizedName(it.name)].isNullOrEmpty() }
    }

    /** `null` si [cancelled]. [progress] reçoit le nombre de notes lues. */
    fun scan(
        root: File,
        extensions: List<String>,
        allExtensions: Boolean,
        progress: (Int) -> Unit = {},
        cancelled: () -> Boolean = { false },
    ): Result? {
        val images = ArrayList<ImageInfo>()
        val notes = ArrayList<Pair<String, File>>()
        fun walk(dir: File, prefix: String) {
            val children = dir.listFiles() ?: return
            for (child in children) {
                if (child.isDirectory) {
                    if (child.name != FileRepositoryAccess.BACKUPS_DIR_NAME && child.name != FileRepositoryAccess.PLUGINS_DIR_NAME) {
                        walk(child, "$prefix${child.name}/")
                    }
                } else if (Attachments.isImageName(child.name)) {
                    images.add(ImageInfo(prefix + child.name, child.length()))
                } else if (FileRepositoryAccess.isRecognizedNote(child.name, extensions, allExtensions)) {
                    notes.add(prefix + child.name to child)
                }
            }
        }
        walk(root, "")
        val usage = HashMap<String, MutableList<String>>()
        var encrypted = 0
        var unreadable = 0
        for ((index, entry) in notes.withIndex()) {
            if (cancelled()) return null
            val (path, file) = entry
            val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
            if (text == null || Attachments.looksBinary(text)) {
                unreadable++
            } else {
                if (NoteCrypto.findEncryptedBlock(text) != null) encrypted++
                for (name in Attachments.mentionedImageNames(text)) usage.getOrPut(name) { ArrayList() }.add(path)
            }
            progress(index + 1)
        }
        return Result(images.sortedBy { it.path.lowercase() }, usage, notes.size, encrypted, unreadable)
    }
}
