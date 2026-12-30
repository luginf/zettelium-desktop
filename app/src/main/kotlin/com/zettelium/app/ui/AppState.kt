package com.zettelium.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zettelium.app.data.Repository
import com.zettelium.app.data.storage.AppConfig
import com.zettelium.app.data.storage.AppConfigState
import com.zettelium.app.data.storage.DurableConfigStore
import com.zettelium.app.data.storage.FileRepositoryAccess
import com.zettelium.app.data.storage.Indexer
import com.zettelium.app.data.storage.NoteFavoritesStore
import com.zettelium.app.data.storage.RepoSettingsFile
import com.zettelium.app.i18n.Strings
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Écran courant — équivalent minimal d'une navigation à pile, pas de librairie de navigation. */
sealed class Screen {
    data object RepositoryList : Screen()
    data class Browser(val repositoryId: String, val relativeDir: String = "") : Screen()
    data class Editor(val repositoryId: String, val relativePath: String, val initialSearchQuery: String? = null, val initialLine: Int = 0) : Screen()
    /** [repositoryId] `null` : recherche ouverte depuis la page d'accueil (pas de dépôt
     *  ambiant) — la portée est alors toujours "tous les dépôts" (Phase 4). [initialMode]/
     *  [initialQuery] : pré-remplissage venu d'un `#tag` cliqué en aperçu (gap Android round
     *  45 comblé, voir `EditorScreen.onOpenTag`) — `null` pour une recherche ouverte "à vide"
     *  (bouton loupe de la page d'accueil/du navigateur). */
    data class Search(val repositoryId: String?, val initialMode: SearchMode? = null, val initialQuery: String? = null) : Screen()
    data object Settings : Screen()
    data object Help : Screen()
    /** Gestion des thèmes de couleurs de l'éditeur (liste + éditeur) — round "inventaire
     *  d'UI comparable", demande explicite de l'utilisateur : port d'`EditorThemesScreen.kt`
     *  Android. */
    data object EditorThemes : Screen()
}

enum class SettingsPage { MAIN, EDITOR, SHORTCUTS }

/** Écran affiché au lancement ; accueil si la note ou le dépôt voulu n'existe plus. */
fun initialScreen(config: AppConfigState, isFile: (Repository, String) -> Boolean, isDirectory: (Repository) -> Boolean): Screen {
    fun repo(id: String?) = config.repositories.firstOrNull { it.id == id }
    return when (config.startupMode) {
        "home" -> null
        "last_repo" -> repo(config.lastRepositoryId ?: config.lastOpenedRepositoryId)
            ?.takeIf(isDirectory)?.let { Screen.Browser(it.id) }
        else -> repo(config.lastOpenedRepositoryId)?.let { r ->
            config.lastOpenedPath?.takeIf { isFile(r, it) }?.let { Screen.Editor(r.id, it, initialLine = config.lastOpenedLine) }
        }
    } ?: Screen.RepositoryList
}

/** Onglet de note ouvert (clé = dépôt + chemin relatif). */
data class EditorTab(val repositoryId: String, val path: String) {
    fun encode() = "$repositoryId\t$path"
    companion object {
        fun decode(s: String): EditorTab? = s.split("\t", limit = 2).takeIf { it.size == 2 }?.let { EditorTab(it[0], it[1]) }
        const val MAX = 10
    }
}

/**
 * État applicatif global — PAS de ViewModel/architecture Compose avancée (PLAN.md : "le
 * strict minimum d'UI Compose Desktop pour que ça COMPILE"). Une seule instance créée dans
 * `ZetteliumApp` via `remember`, tenant l'index en mémoire (jamais persisté), le registre de
 * dépôts (persisté via [AppConfig]) et l'écran courant.
 *
 * [configDir] injectable (défaut : le vrai `~/.config/zettelium`, comportement de production
 * inchangé) — un test de sémantique/UI (dump `SemanticsNode` d'un écran réel, voir
 * `EditorScreenSemanticsTest`) a besoin d'une instance RÉELLE pour un rendu fidèle, mais ne
 * doit jamais lire ni écraser la config d'un utilisateur réel : lui passer un dossier
 * temporaire isolé suffit, aucune autre modification n'était nécessaire.
 */
/** Dépôt fictif, jamais enregistré, d'un fichier ouvert en argument hors de tout dépôt. */
const val EXTERNAL_REPOSITORY_ID = "external"

/** Écran d'un fichier passé en argument : note d'un dépôt connu s'il en est une, sinon éditeur seul. */
fun fileArgumentScreen(config: AppConfigState, file: File): Screen.Editor {
    val path = file.canonicalFile
    if (path.isFile && path.extension.lowercase() in config.noteExtensions.map { it.lowercase().removePrefix(".") }) {
        config.repositories.sortedByDescending { it.rootPath.length }.forEach { repo ->
            val root = File(repo.rootPath).canonicalFile
            if (path.startsWith(root)) {
                val relative = path.relativeTo(root).invariantSeparatorsPath
                if (relative.split('/').none { it.startsWith(".") || it == "backups" || it == "plugins" }) {
                    return Screen.Editor(repo.id, relative)
                }
            }
        }
    }
    return Screen.Editor(EXTERNAL_REPOSITORY_ID, file.absoluteFile.name)
}

class ZetteliumAppState(private val configDir: File = AppConfig.configDir(), openFile: File? = null) {
    val indexer = Indexer()

    var config: AppConfigState by mutableStateOf(AppConfig.load(configDir))
        private set

    private val screenState = mutableStateOf<Screen>(Screen.RepositoryList)
    var screen: Screen
        get() = screenState.value
        set(value) {
            screenState.value = value
            applyCustomSyntax()
        }

    /** Dossier du fichier externe ouvert, aperçu propre à ce fichier (non persisté). */
    var externalRoot: File? = null
        private set
    var externalPreview by mutableStateOf(false)
    var distractionFree by mutableStateOf(false)
    /** Posé par un enregistrement qui échoue : la fermeture de la fenêtre est alors abandonnée. */
    var saveFailed = false

    /** Balisage d'un écran : un fichier externe suit son extension. */
    fun markupFor(repositoryId: String, path: String): String =
        if (repositoryId != EXTERNAL_REPOSITORY_ID) config.markupPreference
        else when (path.substringAfterLast('.', "").lowercase()) {
            "md", "markdown" -> "markdown"
            "t2t" -> "txt2tags"
            else -> config.markupPreference
        }
    /** Panneau de table des matières épinglé, masqué avec F11 (non persisté). */
    var tocHidden by mutableStateOf(false)

    /** Écran réaffiché par "retour" dans les Réglages (l'éditeur quand ils sont ouverts depuis
     *  son menu "⋮", sinon la liste des dépôts). */
    var settingsReturn: Screen = Screen.RepositoryList
    var settingsPage by mutableStateOf(SettingsPage.MAIN)
    var helpReturn: Screen = Screen.RepositoryList

    fun openSettings(from: Screen) {
        settingsReturn = from
        settingsPage = SettingsPage.MAIN
        screen = Screen.Settings
    }

    fun openHelp(from: Screen) {
        helpReturn = from
        screen = Screen.Help
    }

    /** Retient le dépôt affiché pour le démarrage "dernier dépôt". */
    fun rememberRepository(id: String) {
        if (config.lastRepositoryId == id) return
        config = config.copy(lastRepositoryId = id)
        AppConfig.save(config, configDir)
    }

    /**
     * Reflète `dirty` de l'éditeur actuellement monté (`null`/`false` sinon) — permet à
     * `Main.kt` de garder un garde-fou "enregistrer avant de quitter" au niveau de la
     * FENÊTRE (fermeture via le système d'exploitation), pas seulement le bouton retour
     * interne à l'appli (déjà géré localement dans `EditorScreen`). [saveCurrentEditor]
     * est enregistré/désenregistré par `EditorScreen` (`DisposableEffect`) tant qu'il est
     * monté — `null` si aucun éditeur n'est affiché ou s'il n'y a rien à enregistrer.
     */
    /** Message à lire puis fermer, affiché par-dessus l'écran en cours. */
    var notice: String? by mutableStateOf(null)

    /** Minuteur lancé par un greffon ({timer: ...}), un seul à la fois, survit au changement de note. */
    var pluginTimer: com.zettelium.app.plugin.RunningTimer? by mutableStateOf(null)
    var timerNow: Long by mutableStateOf(0L)
    var timerFlashUntil: Long by mutableStateOf(0L)

    var hasUnsavedChanges: Boolean by mutableStateOf(false)
    var saveCurrentEditor: (() -> Unit)? = null

    /** Enregistré par l'éditeur monté : exécute l'action après le garde-fou "modifications non enregistrées". */
    var requestLeaveHook: ((() -> Unit) -> Unit)? = null

    /** Actions clavier de l'éditeur monté ; `false` si l'action n'est pas disponible. */
    var editorShortcuts: ((ShortcutAction) -> Boolean)? = null

    /** Flèches/Entrée de l'écran liste affiché (voir `KeyboardTarget`). */
    var listKeyHandler: ((androidx.compose.ui.input.key.KeyEvent) -> Boolean)? = null

    /** Écran Recherche monté : redonne le focus à son champ. */
    var focusSearchField: (() -> Unit)? = null

    /** Non nul pendant la saisie d'un raccourci dans les réglages (`null` reçu = annulation). */
    var shortcutCapture: ((KeyChord?) -> Unit)? by mutableStateOf(null)

    /** Liste des greffons demandée hors de l'éditeur (ou sur un fichier externe), voir [GlobalPlugins]. */
    var showPlugins by mutableStateOf(false)

    /** Vrai tant que [GlobalPlugins] affiche quelque chose (l'éditeur Swing doit alors s'effacer). */
    var pluginOverlay by mutableStateOf(false)

    fun runShortcut(chord: KeyChord): Boolean {
        if (distractionFree && chord == KeyChord(androidx.compose.ui.input.key.Key.Escape.keyCode)) {
            distractionFree = false
            return true
        }
        val action = Shortcuts.actionFor(config.shortcuts, chord) ?: return false
        val leave = requestLeaveHook
        when (action) {
            ShortcutAction.SAVE -> saveCurrentEditor?.invoke()
            ShortcutAction.CLOSE_TAB -> {
                val s = screen as? Screen.Editor ?: return false
                leave?.invoke { closeTab(EditorTab(s.repositoryId, s.relativePath)) } ?: return false
            }
            ShortcutAction.NEXT_TAB -> leave?.invoke { cycleTab(1) } ?: return false
            ShortcutAction.PREVIOUS_TAB -> leave?.invoke { cycleTab(-1) } ?: return false
            ShortcutAction.QUICK_OPEN -> {
                val repoId = when (val s = screen) {
                    is Screen.Editor -> s.repositoryId.takeIf { it != EXTERNAL_REPOSITORY_ID }
                    is Screen.Browser -> s.repositoryId
                    is Screen.Search -> return false
                    else -> null
                }
                val open = { screen = Screen.Search(repoId, SearchMode.NAME) }
                if (screen is Screen.Editor) leave?.invoke(open) ?: return false else open()
            }
            // Dans une note : recherche dans la note ; ailleurs : recherche de fichiers.
            ShortcutAction.SEARCH -> when (val s = screen) {
                is Screen.Editor -> return editorShortcuts?.invoke(action) ?: false
                is Screen.Browser -> screen = Screen.Search(s.repositoryId)
                is Screen.RepositoryList -> screen = Screen.Search(null)
                is Screen.Search -> focusSearchField?.invoke()
                else -> return false
            }
            ShortcutAction.PLUGINS -> {
                val s = screen as? Screen.Editor
                if (s != null && s.repositoryId != EXTERNAL_REPOSITORY_ID) return editorShortcuts?.invoke(action) ?: false
                showPlugins = true
            }
            else -> return editorShortcuts?.invoke(action) ?: false
        }
        return true
    }

    fun moveTab(tab: EditorTab, toIndex: Int) {
        val tabs = openTabs.toMutableList()
        if (!tabs.remove(tab)) return
        tabs.add(toIndex.coerceIn(0, tabs.size), tab)
        if (tabs != openTabs) saveTabs(tabs)
    }

    fun closeOtherTabs(keep: EditorTab) {
        if (keep !in openTabs) return
        saveTabs(listOf(keep))
        val active = (screen as? Screen.Editor)?.let { EditorTab(it.repositoryId, it.relativePath) }
        if (active != null && active != keep) screen = editorScreenFor(keep.repositoryId, keep.path)
    }

    init {
        Strings.setLanguage(config.appLanguage)
        applyCustomSyntax()
        pruneTabs()
        reloadAllFavorites()
        if (openFile != null) externalRoot = openFile.absoluteFile.parentFile
        screen = openFile?.let { fileArgumentScreen(config, it) } ?: initialScreen(
            config,
            isFile = { repo, path -> File(File(repo.rootPath), path).isFile },
            isDirectory = { File(it.rootPath).isDirectory },
        )
    }

    val openTabs: List<EditorTab> get() = config.openTabs.mapNotNull { EditorTab.decode(it) }

    private fun saveTabs(tabs: List<EditorTab>) {
        config = config.copy(openTabs = tabs.map { it.encode() })
        AppConfig.save(config, configDir)
    }

    private fun pruneTabs() {
        val alive = openTabs.filter { t -> repositoryById(t.repositoryId)?.let { File(File(it.rootPath), t.path).isFile } == true }
        if (alive.size != config.openTabs.size) saveTabs(alive)
    }

    /** Ajoute [tab] aux onglets s'il n'y est pas (évince le plus ancien autre onglet au-delà de [EditorTab.MAX]). */
    fun ensureTab(repositoryId: String, path: String) {
        val tab = EditorTab(repositoryId, path)
        val tabs = openTabs
        if (!config.tabsEnabled) {
            if (tabs != listOf(tab)) saveTabs(listOf(tab))
            return
        }
        if (tab in tabs) return
        val next = (tabs + tab).toMutableList()
        while (next.size > EditorTab.MAX) next.remove(next.first { it != tab })
        saveTabs(next)
    }

    /** Ouvre (ou active) une note dans son propre onglet. */
    fun openNoteInTab(repositoryId: String, path: String, initialSearchQuery: String? = null) {
        ensureTab(repositoryId, path)
        screen = editorScreenFor(repositoryId, path, initialSearchQuery)
    }

    /** Suivi de lien/backlink/renommage : l'onglet courant est remplacé par la note cible. */
    fun replaceCurrentTab(repositoryId: String, path: String) {
        val current = (screen as? Screen.Editor)?.let { EditorTab(it.repositoryId, it.relativePath) }
        val target = EditorTab(repositoryId, path)
        val tabs = openTabs.toMutableList()
        val index = tabs.indexOf(current)
        if (index >= 0) {
            if (target in tabs && target != current) tabs.removeAt(index) else tabs[index] = target
            saveTabs(tabs)
        } else ensureTab(repositoryId, path)
        screen = editorScreenFor(repositoryId, path)
    }

    fun closeTab(tab: EditorTab) {
        val tabs = openTabs
        val index = tabs.indexOf(tab)
        if (index < 0) return
        val rest = tabs - tab
        saveTabs(rest)
        val active = (screen as? Screen.Editor)?.let { EditorTab(it.repositoryId, it.relativePath) }
        if (active != tab) return
        val next = rest.getOrNull(index.coerceAtMost(rest.lastIndex))
        screen = if (next != null) editorScreenFor(next.repositoryId, next.path) else Screen.Browser(tab.repositoryId)
    }

    /** Onglet voisin de l'actif (Ctrl+Tab = +1, Ctrl+Maj+Tab = -1), circulaire. */
    fun cycleTab(delta: Int) {
        val tabs = openTabs
        val active = (screen as? Screen.Editor)?.let { EditorTab(it.repositoryId, it.relativePath) }
        val index = tabs.indexOf(active)
        if (tabs.size < 2 || index < 0) return
        val next = tabs[(index + delta).mod(tabs.size)]
        screen = editorScreenFor(next.repositoryId, next.path)
    }

    /** Mémorise la note ouverte et sa ligne (écriture locale seule, pas d'export durable). */
    // Dernière ligne vue par onglet (session courante), rendue au retour sur l'onglet.
    private val tabLines = mutableMapOf<EditorTab, Int>()

    fun editorScreenFor(repositoryId: String, path: String, initialSearchQuery: String? = null) =
        Screen.Editor(repositoryId, path, initialSearchQuery, tabLines[EditorTab(repositoryId, path)] ?: 0)

    fun setLastOpened(repositoryId: String, path: String, line: Int) {
        tabLines[EditorTab(repositoryId, path)] = line
        if (config.lastOpenedRepositoryId == repositoryId && config.lastOpenedPath == path && config.lastOpenedLine == line) return
        config = config.copy(lastOpenedRepositoryId = repositoryId, lastOpenedPath = path, lastOpenedLine = line)
        AppConfig.save(config, configDir)
    }

    fun repositoryById(id: String): Repository? =
        if (id == EXTERNAL_REPOSITORY_ID) externalRoot?.let { Repository(id = id, rootPath = it.path, displayName = it.name, order = 0) }
        else config.repositories.firstOrNull { it.id == id }

    /** (Ré)indexe [repo] avec les réglages courants — incrémental (cache par
     *  `lastModified`, voir `Indexer`), donc peu coûteux à appeler à chaque ouverture
     *  d'écran qui en a besoin (navigateur, recherche) plutôt que de le faire une seule
     *  fois et risquer un index périmé après une modification externe. */
    fun ensureIndexed(repo: Repository) {
        if (repo.id == EXTERNAL_REPOSITORY_ID) return
        // Un seul parcours à la fois par dépôt : le second attend, puis ne relit rien.
        synchronized(scanLocks.getOrPut(repo.id) { Any() }) {
            indexer.indexRepository(repo, config.noteExtensions, config.allExtensions, config.idPattern)
        }
    }

    private val scanLocks = ConcurrentHashMap<String, Any>()

    /** Nombre de parcours en cours (indicateur "indexation..."). */
    var indexingCount by mutableIntStateOf(0)
        private set

    /** Indexation à la demande, hors du thread d'interface. Rien n'est parcouru au lancement. */
    suspend fun ensureIndexedAsync(vararg repos: Repository) {
        indexingCount++
        try {
            withContext(Dispatchers.IO) { repos.forEach { ensureIndexed(it) } }
        } finally {
            indexingCount--
        }
    }

    /** Notes d'après leurs seuls noms, sans indexer (recherche par nom et par contenu). */
    suspend fun listNoteNames(repos: List<Repository>) = withContext(Dispatchers.IO) {
        repos.flatMap { indexer.listNames(it, config.noteExtensions, config.allExtensions) }
    }

    /** Nombre de notes par dépôt et dossier (sous-dossiers compris), clé = id du dépôt. */
    var folderCounts by mutableStateOf<Map<String, Map<String, Int>>>(emptyMap())
        private set

    suspend fun refreshFolderCounts(repo: Repository) {
        val counts = withContext(Dispatchers.IO) {
            FileRepositoryAccess.countNotes(File(repo.rootPath), config.noteExtensions, config.allExtensions)
        }
        folderCounts = folderCounts + (repo.id to counts)
    }

    fun folderCount(repositoryId: String, path: String): Int? = folderCounts[repositoryId]?.get(path)

    /** Met à jour les réglages globaux (extensions, motif/format d'ID, tri, thème,
     *  police, langue — Phase 6) et persiste. Répercute la langue sur [Strings]
     *  immédiatement (recompose toute chaîne traduite affichée, voir `Strings.tr`). */
    fun updateConfig(transform: (AppConfigState) -> AppConfigState) {
        config = transform(config)
        Strings.setLanguage(config.appLanguage)
        applyCustomSyntax()
        persist()
    }

    private fun applyCustomSyntax() {
        val note = screen as? Screen.Editor
        val markup = note?.let { markupFor(it.repositoryId, it.relativePath) } ?: config.markupPreference
        com.zettelium.app.parser.CustomSyntax.set(
            if (markup == "custom") com.zettelium.app.parser.CustomSyntaxConfig.decode(config.customSyntax) else null,
        )
    }

    fun addRepository(root: File) {
        val repo = Repository(
            id = UUID.randomUUID().toString(),
            rootPath = root.absolutePath,
            displayName = root.name,
            order = config.repositories.size,
        )
        config = config.copy(repositories = config.repositories + repo)
        persist()
    }

    fun removeRepository(id: String) {
        indexer.removeRepository(id)
        config = config.copy(repositories = config.repositories.filterNot { it.id == id })
        persist()
        saveTabs(openTabs.filterNot { it.repositoryId == id })
        val leavesRepo = when (val s = screen) {
            is Screen.Browser -> s.repositoryId == id
            is Screen.Editor -> s.repositoryId == id
            is Screen.Search -> s.repositoryId == id
            else -> false
        }
        if (leavesRepo) screen = Screen.RepositoryList
    }

    fun setColorTag(id: String, color: String?) {
        config = config.copy(
            repositories = config.repositories.map { if (it.id == id) it.copy(colorTag = color) else it },
        )
        persist()
    }

    /** Renomme le DÉPÔT (préférence d'affichage) — pas le dossier disque lui-même, même
     *  distinction qu'Android (`BrowserViewModel.renameRepository`, round 4 fidélité, gap
     *  comblé). Ignore un nom vide (`.trim()`). */
    fun renameRepository(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        config = config.copy(
            repositories = config.repositories.map { if (it.id == id) it.copy(displayName = trimmed) else it },
        )
        persist()
    }

    /** Si `true`, les liens `[[cible|zkId]]` réparés/insérés pour ce dépôt gardent
     *  l'extension de fichier — voir `Repository.includeExtensionInLinks`. Réglage par
     *  dépôt, câblé dans le dialogue "Options du dépôt" de `BrowserScreen` (round 5
     *  fidélité, même dialogue qu'Android `RepositoryOptionsDialog`). */
    fun setIncludeExtensionInLinks(id: String, enabled: Boolean) {
        config = config.copy(
            repositories = config.repositories.map { if (it.id == id) it.copy(includeExtensionInLinks = enabled) else it },
        )
        persist()
    }

    fun toggleFavorite(repositoryId: String, path: String) {
        reloadFavorites(repositoryId)
        config = config.copy(favorites = NoteFavoritesStore.toggle(config.favorites, repositoryId, path))
        persist()
        writeFavorites(repositoryId)
    }

    /** Favoris du dépôt d'après `zettelium.json` (source de vérité, partagée entre plateformes) ;
     *  sans fichier ou sans clé, les favoris locaux du dépôt y sont écrits. */
    fun reloadFavorites(repositoryId: String) {
        val repo = config.repositories.firstOrNull { it.id == repositoryId } ?: return
        val root = File(repo.rootPath)
        if (!root.isDirectory) return
        val prefix = "$repositoryId\t"
        val fromFile = RepoSettingsFile.readFavorites(root)
        if (fromFile == null) {
            if (config.favorites.any { it.startsWith(prefix) }) writeFavorites(repositoryId)
            return
        }
        val others = config.favorites.filterNot { it.startsWith(prefix) }.toSet()
        val updated = others + fromFile.map { NoteFavoritesStore.key(repositoryId, it) }
        if (updated != config.favorites) {
            config = config.copy(favorites = updated)
            AppConfig.save(config, configDir)
        }
    }

    fun reloadAllFavorites() = config.repositories.forEach { reloadFavorites(it.id) }

    private fun writeFavorites(repositoryId: String) {
        val repo = config.repositories.firstOrNull { it.id == repositoryId } ?: return
        val prefix = "$repositoryId\t"
        val paths = config.favorites.filter { it.startsWith(prefix) }.map { it.removePrefix(prefix) }.toSet()
        val root = File(repo.rootPath)
        if (root.isDirectory && !(paths.isEmpty() && !File(root, RepoSettingsFile.NAME).exists())) {
            RepoSettingsFile.writeFavorites(root, paths)
        }
    }

    /**
     * Répercute un renommage/déplacement/suppression/duplication de note sur l'index et les
     * favoris — gap comblé round 4 (audit de fidélité, "aucune opération de fichier sur une
     * note"). Les fonctions disque elles-mêmes vivent dans `FileRepositoryAccess`
     * (`renameNote`/`deleteNote`/`duplicateNote`/`moveNote`) : ces méthodes-ci ne font QUE la
     * réconciliation d'état applicatif (index en mémoire + favoris), jamais d'E/S — appelées
     * par `BrowserScreen` juste après un appel réussi côté disque.
     */
    fun onNoteRenamed(repo: Repository, oldRelativePath: String, newFile: File) {
        indexer.removeNote(repo.id, oldRelativePath)
        indexer.indexNote(repo, newFile, config.idPattern)
        val newPath = FileRepositoryAccess.relativePath(File(repo.rootPath), newFile)
        saveTabs(openTabs.map { if (it == EditorTab(repo.id, oldRelativePath)) EditorTab(repo.id, newPath) else it })
        config = config.copy(
            favorites = NoteFavoritesStore.rekey(config.favorites, repo.id, oldRelativePath, repo.id, newPath),
        )
        persist()
        writeFavorites(repo.id)
    }

    fun onNoteDeleted(repo: Repository, relativePath: String) {
        indexer.removeNote(repo.id, relativePath)
        saveTabs(openTabs - EditorTab(repo.id, relativePath))
        config = config.copy(favorites = config.favorites - NoteFavoritesStore.key(repo.id, relativePath))
        persist()
        writeFavorites(repo.id)
    }

    /** [sourceRemoved] : `false` pour un `MoveResult.CopiedButSourceKept` — la source existe
     *  encore sous son chemin d'origine, son éventuel favori doit y rester, pas être dupliqué
     *  sur la copie (même précaution qu'Android round 16/28). */
    fun onNoteMoved(sourceRepo: Repository, oldRelativePath: String, targetRepo: Repository, newFile: File, sourceRemoved: Boolean) {
        indexer.indexNote(targetRepo, newFile, config.idPattern)
        if (!sourceRemoved) return
        indexer.removeNote(sourceRepo.id, oldRelativePath)
        val newPath = FileRepositoryAccess.relativePath(File(targetRepo.rootPath), newFile)
        saveTabs(openTabs.map { if (it == EditorTab(sourceRepo.id, oldRelativePath)) EditorTab(targetRepo.id, newPath) else it })
        config = config.copy(
            favorites = NoteFavoritesStore.rekey(config.favorites, sourceRepo.id, oldRelativePath, targetRepo.id, newPath),
        )
        persist()
        writeFavorites(sourceRepo.id)
        if (targetRepo.id != sourceRepo.id) writeFavorites(targetRepo.id)
    }

    /** Une note dupliquée ne reprend PAS le favori de l'originale (décision Android round 28 :
     *  c'est une note distincte). */
    fun onNoteDuplicated(repo: Repository, newFile: File) {
        indexer.indexNote(repo, newFile, config.idPattern)
    }

    private fun persist() {
        AppConfig.save(config, configDir)
        // Export durable best-effort dans le dépôt primaire (PLAN.md décision 6) — silencieux
        // si aucun dépôt n'existe encore ou si le dossier n'est plus accessible.
        config.repositories.minByOrNull { it.order }?.let { primary ->
            DurableConfigStore.write(File(primary.rootPath), config)
        }
    }
}
