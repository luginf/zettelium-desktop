package com.zettelium.app.data.storage

import com.zettelium.app.data.Note
import com.zettelium.app.data.Repository
import com.zettelium.app.parser.Attachments
import com.zettelium.app.parser.ZettelkastenLinks
import java.io.File

/**
 * Réparation des liens Zettelkasten `[[ancienneCible|zkId]]` obsolètes — port de
 * `LinkRepair.kt` (zettelium-android, round 16) déjà optimisé : un seul scan du contenu
 * PAR NOTE (les zkId réellement référencés dans cette note-là), pas
 * O(notes × zkId connus du dépôt) comme une première version naïve l'aurait fait (voir
 * CLAUDE.md Android, round 16, "probable cause réelle de la lenteur"). Repose sur l'index
 * déjà à jour ([Indexer], réindexé avant l'appel) pour la table zkId -> cible courante,
 * jamais l'inverse.
 */
object LinkRepair {

    /**
     * Scan complet d'un dépôt : réécrit tous les liens `[[ancienneCible|zkId]]` dont la
     * cible ne correspond plus au nom de fichier ACTUEL de la note portant [zkId].
     * Retourne le nombre de notes modifiées. [indexer] doit déjà connaître [repo] (déjà
     * indexé avant cet appel) — chaque note réparée est réindexée au fil de l'eau pour
     * rester cohérente avec le fichier réécrit.
     */
    fun repairAllLinks(repo: Repository, indexer: Indexer, idPattern: String): Int {
        val root = File(repo.rootPath)
        val notes = indexer.entries(repo.id)
        val currentTargetByZkId = notes.mapNotNull { note ->
            note.zkId?.let { it to ZettelkastenLinks.linkTarget(note.fileName, repo.includeExtensionInLinks) }
        }.toMap()
        var repairedCount = 0
        for (note in notes) {
            val file = File(root, note.path)
            val repaired = repairNote(repo, indexer, file, idPattern) { content ->
                // Un seul scan générique du contenu (les zkId réellement référencés dans
                // CETTE note), pas une compilation de regex + un scan complet par zkId
                // connu du dépôt entier.
                val referencedZkIds = ZettelkastenLinks.findLinks(content).map { it.zkId }.toSet()
                var newContent = content
                for (zkId in referencedZkIds) {
                    val target = currentTargetByZkId[zkId] ?: continue
                    newContent = ZettelkastenLinks.repairLinks(newContent, zkId, target)
                }
                newContent
            }
            if (repaired) repairedCount++
        }
        return repairedCount
    }

    /** Après renommage d'images : met à jour leurs liens dans les autres notes. Renvoie le nombre de notes modifiées. */
    fun repairImageLinks(
        repo: Repository,
        indexer: Indexer,
        renames: Map<String, String>,
        excludePath: String,
        extensions: List<String>,
        allExtensions: Boolean,
        idPattern: String,
    ): Int {
        val root = File(repo.rootPath)
        return FileRepositoryAccess.listNoteFilesRecursive(root, extensions, allExtensions).count { file ->
            val path = FileRepositoryAccess.relativePath(root, file)
            if (path == excludePath || ImageFiles.isUnreadable(file)) return@count false
            repairNote(repo, indexer, file, idPattern) { content ->
                Attachments.rewrite(content, path.substringBeforeLast('/', ""), renames)
            }
        }
    }

    /**
     * Notes du même dépôt qui référencent [zkId] avec une cible différente de
     * [currentTarget], réécrites — appelé à l'ouverture d'une note (rattrape un
     * renommage fait hors de l'app depuis la dernière indexation). [excludePath] évite de
     * toucher le fichier actuellement ouvert dans l'éditeur (contenu potentiellement non
     * enregistré). Retourne le nombre de notes modifiées.
     */
    fun repairBacklinksFor(
        repo: Repository,
        indexer: Indexer,
        zkId: String,
        currentTarget: String,
        excludePath: String,
        idPattern: String,
    ): Int {
        val root = File(repo.rootPath)
        var repairedCount = 0
        for (note in indexer.entries(repo.id)) {
            if (note.path == excludePath) continue
            val file = File(root, note.path)
            val repaired = repairNote(repo, indexer, file, idPattern) { content ->
                ZettelkastenLinks.repairLinks(content, zkId, currentTarget)
            }
            if (repaired) repairedCount++
        }
        return repairedCount
    }

    /** Notes qui référencent [zkId] via `[[cible|zkId]]` — [excludePath] (typiquement la
     *  note actuellement ouverte) exclu. Lecture seule, pas de réparation. */
    fun findBacklinks(repo: Repository, indexer: Indexer, zkId: String, excludePath: String?): List<Note> {
        val root = File(repo.rootPath)
        return indexer.entries(repo.id).filter { note ->
            if (note.path == excludePath) return@filter false
            val content = runCatching { FileRepositoryAccess.readNote(File(root, note.path)) }.getOrDefault("")
            ZettelkastenLinks.findLinks(content).any { it.zkId == zkId }
        }
    }

    /** Lit, transforme, et — si le contenu a changé — réécrit + réindexe une note. Retourne `true` si modifiée. */
    private fun repairNote(
        repo: Repository,
        indexer: Indexer,
        file: File,
        idPattern: String,
        transform: (String) -> String,
    ): Boolean = runCatching {
        if (!file.exists()) return@runCatching false
        val content = FileRepositoryAccess.readNote(file)
        val repaired = transform(content)
        if (repaired == content) return@runCatching false
        FileRepositoryAccess.writeNote(file, repaired)
        indexer.indexNote(repo, file, idPattern)
        true
    }.getOrDefault(false)
}
