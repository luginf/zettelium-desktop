package com.zettelium.app.data.storage

import com.zettelium.app.data.Note
import com.zettelium.app.data.Repository
import com.zettelium.app.parser.Txt2TagsParser
import com.zettelium.app.parser.ZettelkastenLinks
import java.io.File
import java.text.Normalizer

// Repli casse/accents pour la recherche (réglage AppConfigState.searchAccentSensitive) : par
// défaut, ignore accents ET casse ("depart" trouve "départ") — voir même mécanisme côté web
// (`Browser.foldForSearch`).
private val DIACRITICS_REGEX = Regex("\\p{Mn}+")
fun foldForSearch(s: String, sensitive: Boolean): String {
    if (sensitive) return s
    return Normalizer.normalize(s, Normalizer.Form.NFD).replace(DIACRITICS_REGEX, "").lowercase()
}

/**
 * Extrait de contenu centré sur la première correspondance de [query] ([contextWords] mots
 * avant/après, ignore les sauts de ligne) — recherche par CONTENU uniquement, pour ne pas
 * afficher toute une ligne (potentiellement très longue) ni le titre de la note (sans
 * rapport avec l'endroit où le terme a été trouvé). `null` si aucune correspondance.
 * Toujours replié casse+accents pour LOCALISER la correspondance, même en mode "sensible" —
 * un repli plus permissif ne peut que trouver AU MOINS la même correspondance.
 */
fun contentExcerpt(content: String, query: String, contextWords: Int = 10): String? {
    val q = foldForSearch(query, sensitive = false)
    if (q.isBlank()) return null
    val folded = foldForSearch(content, sensitive = false)
    val idx = folded.indexOf(q)
    if (idx < 0) return null
    val matchEnd = idx + q.length
    val charMargin = 400
    val rawStart = (idx - charMargin).coerceAtLeast(0)
    val rawEnd = (matchEnd + charMargin).coerceAtMost(content.length)
    val beforeWords = content.substring(rawStart, idx).trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val afterWords = content.substring(matchEnd, rawEnd).trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val beforeTrimmed = beforeWords.takeLast(contextWords)
    val afterTrimmed = afterWords.take(contextWords)

    var snippet = listOf(beforeTrimmed.joinToString(" "), content.substring(idx, matchEnd).trim(), afterTrimmed.joinToString(" "))
        .filter { it.isNotEmpty() }
        .joinToString(" ")
        .replace(Regex("\\s+"), " ")
        .trim()
    if (rawStart > 0 || beforeWords.size > beforeTrimmed.size) snippet = "…$snippet"
    if (rawEnd < content.length || afterWords.size > afterTrimmed.size) snippet += "…"
    return snippet
}

/**
 * Index en mémoire (Map/liste Kotlin) — PAS de Room/SQLite (PLAN.md décision 3). Les
 * fichiers du dépôt restent la seule source de vérité ; cet index est une projection
 * reconstructible, jamais une donnée métier critique. Reconstruit incrémentalement par
 * comparaison de `lastModified` — même principe que `Indexer.kt` (Android) et `index.js`
 * (web).
 *
 * Une instance par dépôt suffit à l'usage réel (~360 fichiers vus en usage réel Android,
 * trivial à indexer en mémoire à chaque lancement sur un JVM desktop) — un seul objet ici
 * gère plusieurs dépôts, indexés indépendamment.
 *
 * Toutes les méthodes publiques sont synchronisées sur [lock] depuis le round "inventaire
 * d'UI comparable" (réindexation en arrière-plan au démarrage, `Main.kt`, sur
 * `Dispatchers.IO`) : avant ce round, `indexRepository` n'était jamais appelé que depuis des
 * `LaunchedEffect` (donc implicitement sérialisé sur le même dispatcher de composition) —
 * un appel concurrent depuis un thread `Dispatchers.IO` pendant qu'un écran en cours
 * d'ouverture réindexe aussi le MÊME `byRepo` (une simple `MutableMap`, pas thread-safe)
 * serait une vraie corruption de structure, pas juste un ralentissement.
 */
class Indexer {
    private val lock = Any()
    private val byRepo = mutableMapOf<String, MutableMap<String, Note>>()
    private var lastIdPattern: String? = null

    fun entries(repositoryId: String): List<Note> = synchronized(lock) { byRepo[repositoryId]?.values?.toList() ?: emptyList() }

    fun entriesAllRepos(): List<Note> = synchronized(lock) { byRepo.values.flatMap { it.values } }

    fun findByZkId(repositoryId: String, zkId: String): Note? =
        synchronized(lock) { byRepo[repositoryId]?.values?.firstOrNull { it.zkId == zkId } }

    /**
     * (Ré)indexe [repo]. Sans [forceFull], ne reparse que les fichiers dont `lastModified`
     * a changé depuis la dernière passe (ou qui sont nouveaux) ; les fichiers disparus du
     * disque sont retirés de l'index. Force une passe complète si le motif d'ID a changé
     * depuis le dernier appel (même précaution que les deux autres ports — round 12/12bis
     * Android : un changement de motif doit forcer une réindexation complète, sinon les
     * notes déjà indexées gardent un `zkId` figé à l'ancienne valeur).
     */
    /**
     * `buildEntry` (I/O + parsing, potentiellement coûteux sur un gros dépôt) tourne
     * délibérément HORS de [lock] — seules les lectures/écritures de `byRepo`/`existing`
     * elles-mêmes sont synchronisées (rapides, de l'ordre de la microseconde). Une
     * réindexation d'arrière-plan longue (`Main.kt`, démarrage) ne doit jamais faire
     * attendre un `entries()`/`searchByName()` appelé depuis la composition pendant tout
     * son déroulement — seulement pendant ses brefs accès à la map partagée.
     */
    fun indexRepository(
        repo: Repository,
        extensions: List<String>,
        allExtensions: Boolean,
        idPattern: String,
        forceFull: Boolean = false,
    ): List<Note> {
        val mustForceFull = synchronized(lock) {
            val v = forceFull || (lastIdPattern != null && lastIdPattern != idPattern)
            lastIdPattern = idPattern
            v
        }
        val root = File(repo.rootPath)
        val existing = synchronized(lock) { byRepo.getOrPut(repo.id) { mutableMapOf() } }
        if (mustForceFull) synchronized(lock) { existing.clear() }

        val idRegex = compileIdRegex(idPattern)
        val files = FileRepositoryAccess.listNoteFilesRecursive(root, extensions, allExtensions)
        val seenPaths = mutableSetOf<String>()

        for (file in files) {
            val path = FileRepositoryAccess.relativePath(root, file)
            seenPaths.add(path)
            val mtime = file.lastModified()
            val current = synchronized(lock) { existing[path] }
            if (current != null && current.lastModified == mtime) continue
            val entry = buildEntry(repo.id, root, file, path, idRegex)
            synchronized(lock) { existing[path] = entry }
        }
        return synchronized(lock) {
            existing.keys.retainAll(seenPaths)
            existing.values.toList()
        }
    }

    /**
     * Notes de [repo] d'après les seuls noms de fichiers : aucun contenu lu, rien n'est ajouté à
     * l'index. Une note déjà indexée garde ses titre, ID et tags connus. Suffit à la recherche
     * par nom, et donne la liste des fichiers à lire à la recherche par contenu.
     */
    fun listNames(repo: Repository, extensions: List<String>, allExtensions: Boolean): List<Note> {
        val root = File(repo.rootPath)
        val known = entries(repo.id).associateBy { it.path }
        return FileRepositoryAccess.listNoteFilesRecursive(root, extensions, allExtensions).map { file ->
            val path = FileRepositoryAccess.relativePath(root, file)
            known[path]?.copy(lastModified = file.lastModified()) ?: Note(
                repositoryId = repo.id,
                path = path,
                fileName = file.name,
                folderPath = FileRepositoryAccess.folderPathOf(path),
                title = file.name,
                zkId = null,
                lastModified = file.lastModified(),
            )
        }
    }

    fun indexNote(repo: Repository, file: File, idPattern: String): Note {
        val root = File(repo.rootPath)
        val path = FileRepositoryAccess.relativePath(root, file)
        val entry = buildEntry(repo.id, root, file, path, compileIdRegex(idPattern))
        synchronized(lock) { byRepo.getOrPut(repo.id) { mutableMapOf() }[path] = entry }
        return entry
    }

    fun removeNote(repositoryId: String, path: String) {
        synchronized(lock) { byRepo[repositoryId]?.remove(path) }
    }

    fun removeRepository(repositoryId: String) {
        synchronized(lock) { byRepo.remove(repositoryId) }
    }

    /** Recherche par nom (insensible à la casse, sous-chaîne). */
    // Le nom seul, jamais le titre (première ligne/titre détecté) — un résultat "Nom" doit
    // correspondre au nom de fichier, pas à un contenu sans rapport avec ce qui a été tapé.
    fun searchByName(repositoryId: String?, query: String, sensitive: Boolean = false): List<Note> =
        filterByName(if (repositoryId != null) entries(repositoryId) else entriesAllRepos(), query, sensitive)

    /** Même recherche sur une liste donnée (voir [listNames]). */
    fun filterByName(pool: List<Note>, query: String, sensitive: Boolean = false): List<Note> {
        if (query.isBlank()) return pool
        val q = foldForSearch(query, sensitive)
        return pool.filter { foldForSearch(it.fileName, sensitive).contains(q) }
    }

    /** Notes sans ID Zettelkasten ; [nameQuery] (optionnel) filtre en plus sur le nom de fichier. */
    fun searchWithoutId(repositoryId: String?, nameQuery: String = "", sensitive: Boolean = false): List<Note> {
        val pool = (if (repositoryId != null) entries(repositoryId) else entriesAllRepos()).filter { it.zkId.isNullOrEmpty() }
        if (nameQuery.isBlank()) return pool
        val q = foldForSearch(nameQuery.trim(), sensitive)
        return pool.filter { foldForSearch(it.fileName, sensitive).contains(q) }
    }

    /** Recherche par tag — un `#` de tête dans la requête est ignoré (cohérent avec les 2 autres ports). */
    fun searchByTag(repositoryId: String?, query: String, sensitive: Boolean = false): List<Note> {
        val pool = if (repositoryId != null) entries(repositoryId) else entriesAllRepos()
        val q = foldForSearch(query.removePrefix("#"), sensitive)
        if (q.isBlank()) return pool
        return pool.filter { note -> note.tags.any { foldForSearch(it, sensitive).contains(q) } }
    }

    /**
     * Recherche PAR CONTENU — scan à la demande, pas de cache (PLAN.md Phase 4 : le texte
     * des notes n'est pas gardé en mémoire par cet index, seulement titre/zkId/tags/mtime).
     * [repositories] porte la racine de chaque dépôt à parcourir (nécessaire pour relire le
     * fichier réel derrière chaque `Note.path`, que l'index lui-même ne garde pas).
     */
    /** Renvoie chaque note trouvée avec un extrait de contexte autour de la correspondance
     *  ([contentExcerpt]) — jamais `null` faute de correspondance ici (l'extrait n'est
     *  calculé que pour des notes déjà retenues par le filtre `.contains` ci-dessous). */
    fun searchByContent(
        repositories: List<Repository>,
        query: String,
        sensitive: Boolean = false,
        /** Notes à lire ; par défaut celles de l'index, sinon une liste de noms ([listNames]). */
        notes: List<Note>? = null,
        /** Appelé avant chaque lecture ; lever une exception interrompt la recherche. */
        onEach: () -> Unit = {},
    ): List<Pair<Note, String?>> {
        if (query.isBlank()) return emptyList()
        val q = foldForSearch(query, sensitive)
        val result = mutableListOf<Pair<Note, String?>>()
        for (repo in repositories) {
            val root = File(repo.rootPath)
            for (note in notes?.filter { it.repositoryId == repo.id } ?: entries(repo.id)) {
                onEach()
                val content = runCatching { FileRepositoryAccess.readNote(File(root, note.path)) }.getOrDefault("")
                if (foldForSearch(content, sensitive).contains(q)) result.add(note to contentExcerpt(content, query))
            }
        }
        return result
    }

    /** Tags distincts (portée [repositories]) avec leur nombre d'occurrences, triés du plus
     *  fréquent au moins fréquent puis par ordre alphabétique — voir `TagBrowserPanel`. */
    fun tagCounts(repositories: List<Repository>): List<Pair<String, Int>> {
        val counts = mutableMapOf<String, Int>()
        for (repo in repositories) {
            for (note in entries(repo.id)) {
                for (tag in note.tags) counts[tag] = (counts[tag] ?: 0) + 1
            }
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }
    }

    private fun buildEntry(repositoryId: String, root: File, file: File, path: String, idRegex: Regex): Note {
        val content = runCatching { FileRepositoryAccess.readNote(file) }.getOrDefault("")
        val title = runCatching { Txt2TagsParser.title(content, file.name) }.getOrDefault(file.name)
        val zkId = ZettelkastenLinks.extractId(file.name, content, idRegex)
        val tags = TagExtractor.extract(content)
        return Note(
            repositoryId = repositoryId,
            path = path,
            fileName = file.name,
            folderPath = FileRepositoryAccess.folderPathOf(path),
            title = title,
            zkId = zkId,
            tags = tags,
            lastModified = file.lastModified(),
        )
    }

    private fun compileIdRegex(pattern: String): Regex =
        runCatching { Regex(pattern.trim()) }.getOrDefault(ZettelkastenLinks.DEFAULT_ID_REGEX)
}
