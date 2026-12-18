package com.zettelium.app.data.storage

import com.zettelium.app.parser.Attachments
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Accès disque d'un dépôt via `java.io.File` direct — PAS de SAF (spécifique Android, voir
 * PLAN.md décision 4 : un JVM desktop a un accès disque normal). `backups/` reste un
 * sous-dossier réservé, exclu de la navigation/l'indexation ; `plugins/` ne l'est plus
 * (dossier "neutre", navigable/éditable comme les autres — voir `PluginHost`).
 */
object FileRepositoryAccess {
    const val BACKUPS_DIR_NAME = "backups"
    const val PLUGINS_DIR_NAME = "plugins"

    private val RESERVED_DIR_NAMES = setOf(BACKUPS_DIR_NAME)

    data class ChildEntry(
        val file: File,
        val isDirectory: Boolean,
    )

    /** Une note est reconnue par son extension, sauf si [allExtensions] est activé. */
    fun isRecognizedNote(name: String, extensions: List<String>, allExtensions: Boolean): Boolean {
        // Une image n'est jamais une note, même avec « tous les fichiers ».
        if (Attachments.isImageName(name)) return false
        if (name == RepoSettingsFile.NAME) return false
        if (allExtensions) return true
        val dot = name.lastIndexOf('.')
        if (dot < 0) return false
        val ext = name.substring(dot + 1).lowercase()
        return extensions.any { it.equals(ext, ignoreCase = true) }
    }

    /**
     * Liste fichiers ET sous-dossiers d'UN niveau dans [dir] — dossiers réservés exclus,
     * fichiers filtrés par extension reconnue sauf [allExtensions]. Tri : dossiers d'abord
     * (toujours alphabétique entre eux, pas de notion de "dernière modification" pour un
     * dossier ici), puis les fichiers selon [sortOrder] (`"name"` alphabétique, `"modified"`
     * date de modification la plus récente en premier) — [sortOrder] correspond à
     * `AppConfigState.noteSortOrder` (réglage round 6, resté mort côté navigateur jusqu'au
     * round 4 : lu par `SettingsScreen` mais jamais consulté ici avant ce correctif).
     */
    fun listChildren(dir: File, extensions: List<String>, allExtensions: Boolean, sortOrder: String = "name", listImages: Boolean = false): List<ChildEntry> {
        val children = dir.listFiles() ?: return emptyList()
        val (dirs, files) = children
            .filter { child ->
                if (child.isDirectory) child.name !in RESERVED_DIR_NAMES
                else isRecognizedNote(child.name, extensions, allExtensions) || (listImages && Attachments.isImageName(child.name))
            }
            .partition { it.isDirectory }
        val sortedDirs = dirs.sortedBy { it.name.lowercase() }
        val sortedFiles = if (sortOrder == "modified") {
            files.sortedByDescending { it.lastModified() }
        } else {
            files.sortedBy { it.name.lowercase() }
        }
        return (sortedDirs + sortedFiles).map { ChildEntry(it, it.isDirectory) }
    }

    /**
     * Liste récursivement tous les fichiers reconnus comme notes sous [root], sous-dossiers
     * inclus, dossiers réservés exclus à tous les niveaux — utilisée par l'indexeur (la
     * recherche/les backlinks doivent couvrir tout l'arbre, même principe que les 2 autres
     * ports).
     */
    fun listNoteFilesRecursive(root: File, extensions: List<String>, allExtensions: Boolean): List<File> {
        val result = mutableListOf<File>()
        fun walk(dir: File) {
            val children = dir.listFiles() ?: return
            for (child in children) {
                if (child.isDirectory) {
                    if (child.name !in RESERVED_DIR_NAMES) walk(child)
                } else if (isRecognizedNote(child.name, extensions, allExtensions)) {
                    result.add(child)
                }
            }
        }
        walk(root)
        return result
    }

    /**
     * Nombre de notes par dossier, sous-dossiers compris : clé = chemin relatif (`""` racine,
     * `"a/b"`), valeur = total récursif. Noms seulement, aucun contenu lu ; images et
     * `backups/` exclus (mêmes règles que l'indexation).
     */
    fun countNotes(root: File, extensions: List<String>, allExtensions: Boolean): Map<String, Int> {
        val counts = HashMap<String, Int>()
        fun walk(dir: File, rel: String): Int {
            var n = 0
            for (child in dir.listFiles() ?: return 0) {
                if (child.isDirectory) {
                    if (child.name !in RESERVED_DIR_NAMES) {
                        n += walk(child, if (rel.isEmpty()) child.name else "$rel/${child.name}")
                    }
                } else if (isRecognizedNote(child.name, extensions, allExtensions)) n++
            }
            counts[rel] = n
            return n
        }
        walk(root, "")
        return counts
    }

    fun readNote(file: File): String = file.readText(Charsets.UTF_8)

    /**
     * Écriture durable (gap Android round 42 comblé, EN MIEUX qu'Android : `java.io.File`
     * direct n'a pas la contrainte SAF qui empêchait Android d'atteindre une vraie écriture
     * atomique — voir HISTORY.md Android round 42, "Nuance SAF importante"). Le contenu est
     * d'abord écrit intégralement dans un fichier temporaire NEUF du MÊME dossier (donc
     * nécessairement le même système de fichiers — condition requise par `ATOMIC_MOVE`),
     * jamais tronqué puisqu'il n'existe pas encore (zéro risque pour l'original pendant cette
     * étape), puis `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)` remplace le fichier cible
     * EN PLACE — sur un système de fichiers POSIX classique, ce renommage est une opération
     * atomique unique (jamais de fenêtre où le fichier serait tronqué/vide si le processus est
     * interrompu, contrairement à l'ancien `file.writeText` direct, qui ouvrait la cible en
     * troncature avant d'écrire).
     */
    fun writeNote(file: File, content: String) {
        file.parentFile?.mkdirs()
        val parent = file.parentFile ?: File(".")
        val tmp = File.createTempFile(".${file.name}-", ".tmp", parent)
        tmp.writeText(content, Charsets.UTF_8)
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            // Repli non-atomique (système de fichiers réseau/FUSE qui ne le supporte pas) —
            // `content` est déjà entièrement écrit sur disque (dans [tmp]) avant ce remplacement,
            // donc toujours strictement mieux que l'ancien `file.writeText` direct.
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /** Chemin relatif à [root], séparateurs normalisés en `/` (cohérent sur toute plateforme). */
    fun relativePath(root: File, file: File): String =
        root.toPath().relativize(file.toPath()).toString().replace(File.separatorChar, '/')

    fun folderPathOf(relativePath: String): String {
        val slash = relativePath.lastIndexOf('/')
        return if (slash < 0) "" else relativePath.substring(0, slash)
    }

    fun createBackup(root: File, note: File): File {
        val backupsDir = File(root, BACKUPS_DIR_NAME)
        backupsDir.mkdirs()
        val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss").format(java.util.Date())
        val dot = note.name.lastIndexOf('.')
        val base = if (dot >= 0) note.name.substring(0, dot) else note.name
        val ext = if (dot >= 0) note.name.substring(dot) else ""
        val backupFile = File(backupsDir, "${base}_$timestamp$ext")
        note.copyTo(backupFile, overwrite = false)
        return backupFile
    }

    fun listBackupsFor(root: File, note: File): List<File> {
        val backupsDir = File(root, BACKUPS_DIR_NAME)
        val dot = note.name.lastIndexOf('.')
        val base = if (dot >= 0) note.name.substring(0, dot) else note.name
        return (backupsDir.listFiles() ?: emptyArray())
            .filter { it.isFile && it.name.startsWith("${base}_") }
            .sortedByDescending { it.lastModified() }
    }

    /** Fichiers `.js` du sous-dossier `plugins/` de [root] (voir `PluginHost`). */
    // N'écrase jamais un fichier existant.
    fun installPlugin(root: File, fileName: String, source: String): Boolean = runCatching {
        val target = File(File(root, PLUGINS_DIR_NAME), fileName)
        if (target.exists()) return false
        writeNote(target, source)
        true
    }.getOrDefault(false)

    fun listPluginFiles(root: File): List<File> {
        val dir = File(root, PLUGINS_DIR_NAME)
        val files = dir.listFiles() ?: return emptyList()
        return files.filter { it.isFile && it.name.endsWith(".js", ignoreCase = true) }
            .sortedBy { it.name.lowercase() }
    }

    /** [name] sans son extension de fichier. */
    fun baseName(name: String): String = name.substringBeforeLast('.').ifEmpty { name }

    /** Premier nom libre à partir de [name], en incrémentant son numéro final (x01, x02...). */
    fun freeNoteName(dir: File, name: String, extensions: List<String>): String {
        val digits = name.takeLastWhile { it.isDigit() }
        if (digits.isEmpty() || digits.length > 9) return name
        val stem = name.dropLast(digits.length)
        var number = digits.toInt()
        var candidate = name
        while (File(dir, ensureExtension(candidate, extensions)).exists()) {
            candidate = stem + (++number).toString().padStart(digits.length, '0')
        }
        return candidate
    }

    /** Ajoute la première extension reconnue si [name] n'en porte déjà aucune de la liste —
     *  même logique qu'Android (`createNoteFile`/`renameNoteFile`, round 21) : la PREMIÈRE
     *  extension configurée, jamais `.txt` codé en dur. Partagée par la création (`BrowserScreen`)
     *  et le renommage (ci-dessous), pas dupliquée. */
    fun ensureExtension(name: String, extensions: List<String>): String {
        if (extensions.any { name.endsWith(".$it", ignoreCase = true) }) return name
        val ext = extensions.firstOrNull() ?: "txt"
        return "$name.$ext"
    }

    /**
     * Renomme [file] dans le MÊME dossier — `java.io.File.renameTo` suffit ici (pas de SAF,
     * pas d'URI à changer, contrairement à Android round 13) : l'opération est atomique sur
     * la plupart des systèmes de fichiers pour un renommage intra-dossier. `null` si le nom
     * trimé est vide, si le fichier cible existe déjà (jamais d'écrasement silencieux), ou si
     * `renameTo` échoue pour une raison quelconque (permissions, etc.).
     */
    fun renameNote(file: File, newName: String, extensions: List<String>): File? {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return null
        val finalName = ensureExtension(trimmed, extensions)
        val target = File(file.parentFile, finalName)
        if (target.exists()) return null
        return if (file.renameTo(target)) target else null
    }

    fun deleteNote(file: File): Boolean = file.delete()

    /** Résultat de [duplicateNote] — distingue une collision de nom (rien créé, message dédié,
     *  même précaution qu'Android round 14/26 : ne pas laisser un mécanisme bas niveau
     *  auto-suffixer silencieusement) d'un échec d'E/S réel. */
    sealed class DuplicateResult {
        data class Duplicated(val file: File) : DuplicateResult()
        data object AlreadyExists : DuplicateResult()
        data object Failed : DuplicateResult()
    }

    /** Duplique [file] dans le MÊME dossier sous `<base>_copy<ext>` (round 15/26 Android). */
    fun duplicateNote(file: File): DuplicateResult {
        val dot = file.name.lastIndexOf('.')
        val base = if (dot > 0) file.name.substring(0, dot) else file.name
        val ext = if (dot > 0) file.name.substring(dot) else ""
        val target = File(file.parentFile, "${base}_copy$ext")
        if (target.exists()) return DuplicateResult.AlreadyExists
        return runCatching {
            file.copyTo(target)
            DuplicateResult.Duplicated(target)
        }.getOrDefault(DuplicateResult.Failed)
    }

    /** Résultat de [moveNote] — distingue un succès complet d'une copie réussie mais source
     *  non supprimée (la note existe alors en double), même distinction qu'Android round 16
     *  (`MoveOutcome.COPIED_BUT_SOURCE_KEPT`), même si beaucoup plus rare avec `java.io.File`
     *  qu'avec deux arbres SAF potentiellement sur des `DocumentsProvider` distincts. */
    sealed class MoveResult {
        data class Moved(val file: File) : MoveResult()
        data class CopiedButSourceKept(val file: File) : MoveResult()
        data object Failed : MoveResult()
    }

    /**
     * Déplace [file] vers [targetDir] (sous-dossier du même dépôt OU racine/sous-dossier d'un
     * AUTRE dépôt) — copie puis suppression de la source, PAS `File.renameTo` seul : ce
     * dernier peut échouer silencieusement (renvoie juste `false`) entre deux systèmes de
     * fichiers distincts (ex. deux dépôts sur des points de montage différents), alors que
     * copier le contenu puis supprimer la source fonctionne uniformément — même raisonnement
     * qu'Android (`moveNote`, copie SAF plutôt que `DocumentsContract.moveDocument`), gardé
     * pour rester fidèle à sa logique même si la contrainte SAF elle-même ne s'applique pas
     * ici. La source n'est supprimée qu'après une copie réussie (jamais de perte).
     */
    fun moveNote(file: File, targetDir: File): MoveResult {
        targetDir.mkdirs()
        val target = File(targetDir, file.name)
        if (target.exists()) return MoveResult.Failed
        return runCatching {
            file.copyTo(target)
            if (file.delete()) MoveResult.Moved(target) else MoveResult.CopiedButSourceKept(target)
        }.getOrDefault(MoveResult.Failed)
    }
}
