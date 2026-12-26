package com.zettelium.app.ui

import com.zettelium.app.data.storage.ageTintSettings
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.clickable
import com.zettelium.app.data.storage.FileRepositoryAccess
import java.io.File
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zettelium.app.data.Note
import com.zettelium.app.data.storage.NoteFavoritesStore
import com.zettelium.app.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Attente après la dernière frappe avant de lire les fichiers (recherche par contenu). */
private const val CONTENT_SEARCH_DELAY_MS = 250L

/** Modes de recherche — voir PLAN.md Phase 4, `../zettelium-android/.../ui/SearchScreen.kt`
 *  pour la logique de référence. */
enum class SearchMode(val labelKey: String, val fieldLabelKey: String) {
    NAME("search.modeName", "search.fieldName"),
    CONTENT("search.modeContent", "search.fieldContent"),
    TAG("search.modeTag", "search.fieldTag"),
    /** Notes sans ID Zettelkasten ; la saisie filtre seulement sur le nom de fichier. */
    NO_ID("search.modeNoId", "search.fieldName"),
}

/** Portée de la recherche — le dépôt courant, ou tous les dépôts enregistrés. */
enum class SearchScope(val labelKey: String) {
    THIS_REPOSITORY("search.scopeThis"),
    ALL_REPOSITORIES("search.scopeAll"),
}

/**
 * Écran de recherche à 3 modes (nom / contenu / #tag), scopée au dépôt courant par
 * défaut avec un sélecteur pour étendre à tous les dépôts enregistrés (n'apparaît que
 * s'il y a plus d'un dépôt ET un dépôt ambiant). [screen.repositoryId] `null` : recherche
 * ouverte depuis la page d'accueil, portée toujours "tous les dépôts", pas de sélecteur.
 *
 * Chaque mode ne lit que ce qu'il lui faut : NOM, la liste des fichiers (`listNoteNames`) ;
 * CONTENU, les fichiers eux-mêmes, dès qu'une requête est saisie, hors du thread d'interface ;
 * #TAG et SANS ID, l'index complet (`ensureIndexedAsync`), construit à l'entrée dans ces modes.
 */
@Composable
fun SearchScreen(state: ZetteliumAppState, screen: Screen.Search) {
    var mode by remember { mutableStateOf(screen.initialMode ?: SearchMode.NAME) }
    var scope by remember {
        mutableStateOf(if (screen.repositoryId == null) SearchScope.ALL_REPOSITORIES else SearchScope.THIS_REPOSITORY)
    }
    var query by remember { mutableStateOf(screen.initialQuery.orEmpty()) }
    var results by remember { mutableStateOf(emptyList<Note>()) }
    // Extrait de contenu par note (clé "repositoryId/path"), calculé UNIQUEMENT en mode
    // CONTENU — voir `Indexer.contentExcerpt`. Vide dans les autres modes.
    var contentExcerpts by remember { mutableStateOf(emptyMap<String, String>()) }
    var showTagBrowser by remember { mutableStateOf(false) }
    // Étoile : favoris seulement (requête vide = tous les favoris de la portée), comme Android.
    var sortFavoritesFirst by remember { mutableStateOf(false) }

    val repositories = state.config.repositories
    val scopedRepositories = if (scope == SearchScope.ALL_REPOSITORIES || screen.repositoryId == null) {
        repositories
    } else {
        listOfNotNull(state.repositoryById(screen.repositoryId))
    }

    var names by remember { mutableStateOf<List<Note>?>(null) }
    LaunchedEffect(screen.repositoryId, scope) {
        names = null
        names = state.listNoteNames(scopedRepositories)
    }
    // Tags et ID Zettelkasten ne sont connus qu'en lisant les notes : indexation dans ces modes seulement.
    val needsIndex = mode == SearchMode.TAG || mode == SearchMode.NO_ID
    var indexReady by remember { mutableStateOf(0) }
    LaunchedEffect(screen.repositoryId, scope, needsIndex) {
        if (!needsIndex) return@LaunchedEffect
        state.ensureIndexedAsync(*scopedRepositories.toTypedArray())
        indexReady++
    }
    var readingContent by remember { mutableStateOf(false) }
    val busy = names == null || readingContent || (needsIndex && state.indexingCount > 0)

    suspend fun runSearch() {
        val sensitive = state.config.searchAccentSensitive
        var excerpts = emptyMap<String, String>()
        val favorites = state.config.favorites
        val found = if (sortFavoritesFirst && query.isBlank()) {
            names.orEmpty()
        } else when (mode) {
            SearchMode.NAME -> state.indexer.filterByName(names.orEmpty(), query, sensitive)
            SearchMode.TAG -> scopedRepositories.flatMap { state.indexer.searchByTag(it.id, query, sensitive) }
            SearchMode.NO_ID -> scopedRepositories.flatMap { state.indexer.searchWithoutId(it.id, query, sensitive) }
            SearchMode.CONTENT -> {
                val files = names.orEmpty()
                val matches = if (query.isBlank()) emptyList() else {
                    delay(CONTENT_SEARCH_DELAY_MS)
                    withContext(Dispatchers.IO) {
                        val job = coroutineContext
                        state.indexer.searchByContent(scopedRepositories, query, sensitive, files) { job.ensureActive() }
                    }
                }
                excerpts = matches.mapNotNull { (note, excerpt) -> excerpt?.let { "${note.repositoryId}/${note.path}" to it } }.toMap()
                matches.map { it.first }
            }
        }.let { if (query.isBlank() && !sortFavoritesFirst && mode != SearchMode.CONTENT && mode != SearchMode.NO_ID) emptyList() else it }
        contentExcerpts = excerpts
        results = if (sortFavoritesFirst) {
            found.filter { NoteFavoritesStore.isFavorite(favorites, it.repositoryId, it.path) }
        } else {
            found
        }
    }

    LaunchedEffect(mode, scope, query, screen.repositoryId, sortFavoritesFirst, indexReady, names) {
        readingContent = mode == SearchMode.CONTENT && query.isNotBlank()
        runSearch()
        readingContent = false
    }

    // Champ de recherche actif à l'ouverture et après un changement de mode ou de portée.
    val queryFocus = remember { FocusRequester() }
    LaunchedEffect(mode, scope, sortFavoritesFirst) { queryFocus.requestFocus() }
    DisposableEffect(Unit) {
        state.focusSearchField = { queryFocus.requestFocus() }
        onDispose { state.focusSearchField = null }
    }

    val navigation = remember(results) { ListNavigation() }

    fun open(note: Note) {
        state.openNoteInTab(note.repositoryId, note.path, if (mode == SearchMode.CONTENT) query else null)
    }

    // Nom sans résultat : Entrée crée la note à la racine du dépôt (Ctrl+Maj+O ouvre ou crée).
    val createRepo = if (mode == SearchMode.NAME && query.isNotBlank() && results.isEmpty() && names != null) scopedRepositories.firstOrNull() else null
    fun createFromQuery() {
        val repo = createRepo ?: return
        val file = File(File(repo.rootPath), FileRepositoryAccess.ensureExtension(query.trim(), state.config.noteExtensions))
        if (!file.exists()) writeNewNote(state, repo, file)
        state.openNoteInTab(repo.id, FileRepositoryAccess.relativePath(File(repo.rootPath), file))
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (createRepo != null && event.type == KeyEventType.KeyDown && !event.isCtrlPressed && !event.isAltPressed &&
                    !event.isShiftPressed && (event.key == Key.Enter || event.key == Key.NumPadEnter)
                ) { createFromQuery(); true }
                else navigation.handle(event, results.size) { open(results[it]) }
            }
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                state.screen = if (screen.repositoryId != null) Screen.Browser(screen.repositoryId) else Screen.RepositoryList
            }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = tr("search.back"))
            }
            Spacer(Modifier.width(8.dp))
            Text(tr("search.title"), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            IconButton(onClick = { sortFavoritesFirst = !sortFavoritesFirst }) {
                Icon(
                    if (sortFavoritesFirst) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = tr("search.sortFavoritesFirst"),
                )
            }
            if (mode == SearchMode.TAG) {
                IconButton(onClick = { showTagBrowser = true }) {
                    Icon(Icons.Filled.Label, contentDescription = tr("search.browseTags"))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = 8.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SearchMode.entries.forEachIndexed { index, m ->
                SegmentedButton(
                    selected = mode == m,
                    onClick = { mode = m },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = SearchMode.entries.size),
                ) { Text(tr(m.labelKey)) }
            }
        }

        if (screen.repositoryId != null && repositories.size > 1) {
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SearchScope.entries.forEachIndexed { index, s ->
                    SegmentedButton(
                        selected = scope == s,
                        onClick = { scope = s },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = SearchScope.entries.size),
                    ) { Text(tr(s.labelKey)) }
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(tr(mode.fieldLabelKey)) },
            singleLine = true,
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Clear, contentDescription = tr("search.clear"))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).focusRequester(queryFocus),
        )

        if (query.isNotBlank() && results.isEmpty() && !busy) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Text(tr("search.noResults"))
            }
        } else {
            val listState = rememberLazyListState()
            KeepSelectionVisible(navigation, listState)
if (createRepo != null) {
            Text(tr("search.createHint", query.trim()), modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.primary)
        }
        Box(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
                itemsIndexed(results, key = { _, it -> it.repositoryId + "/" + it.path }) { index, note ->
                    val repoName = if (scope == SearchScope.ALL_REPOSITORIES || screen.repositoryId == null) {
                        state.repositoryById(note.repositoryId)?.displayName
                    } else null
                    ListItem(
                        headlineContent = {
                            Text(note.fileName, color = androidx.compose.material3.LocalContentColor.current.copy(alpha = NoteAge.alphaFor(note.lastModified, state.config.ageTintSettings())))
                        },
                        supportingContent = {
                            // Extrait de contenu autour de la correspondance en mode Contenu
                            // (jamais le titre, sans rapport avec l'endroit trouvé) ; titre si
                            // distinct du nom de fichier dans les autres modes.
                            val parts = buildList {
                                repoName?.let { add(it) }
                                if (note.folderPath.isNotEmpty()) add(note.folderPath)
                                if (mode == SearchMode.CONTENT) {
                                    contentExcerpts["${note.repositoryId}/${note.path}"]?.let { add(it) }
                                } else if (note.title != note.fileName) {
                                    add(note.title)
                                }
                            }
                            if (parts.isNotEmpty()) Text(parts.joinToString(" · "))
                        },
                        colors = if (index == navigation.selected) {
                            ListItemDefaults.colors(containerColor = rowSelectionColor())
                        } else if (NoteFavoritesStore.isFavorite(state.config.favorites, note.repositoryId, note.path)) {
                            ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
                        } else ListItemDefaults.colors(),
                        modifier = Modifier.clickable { open(note) },
                    )
                }
            }
ListScrollbar(listState)
}
        }
    }

    if (showTagBrowser) {
        val tagCounts = remember(scopedRepositories, indexReady) { state.indexer.tagCounts(scopedRepositories) }
        TagBrowserPanel(
            tagCounts = tagCounts,
            onSelect = { tag ->
                showTagBrowser = false
                query = tag
            },
            onDismiss = { showTagBrowser = false },
        )
    }
}
