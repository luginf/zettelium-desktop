package com.zettelium.app.ui

import androidx.compose.material.icons.filled.Image
import com.zettelium.app.data.storage.ageTintSettings
import com.zettelium.app.parser.Attachments
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.background
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.type
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.data.storage.FileRepositoryAccess
import com.zettelium.app.data.storage.LinkRepair
import com.zettelium.app.data.storage.NoteFavoritesStore
import com.zettelium.app.i18n.tr
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Navigateur de fichiers d'un dépôt — liste plate d'UN niveau (`FileRepositoryAccess
 * .listChildren`), navigation dans les sous-dossiers, ouverture d'une note dans l'éditeur.
 * Étendu round 4 (audit de fidélité vs Android) : renommer/déplacer/dupliquer/supprimer une
 * note (menu "⋮" par ligne — Android utilise un clic long, sans équivalent desktop direct ;
 * un bouton dédié par ligne est le mécanisme desktop idiomatique le plus proche), tri
 * appliqué (`AppConfigState.noteSortOrder` était lu par `SettingsScreen` mais jamais consulté
 * ici avant ce round — un réglage mort), date de dernière modification affichée (comme
 * Android depuis son round 8/9).
 */
@Composable
fun BrowserScreen(state: ZetteliumAppState, screen: Screen.Browser) {
    val repo = state.repositoryById(screen.repositoryId)
    if (repo == null) {
        state.screen = Screen.RepositoryList
        return
    }
    val root = File(repo.rootPath)
    val currentDir = if (screen.relativeDir.isEmpty()) root else File(root, screen.relativeDir)
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    val coroutineScope = rememberCoroutineScope()
    var children by remember { mutableStateOf(emptyList<FileRepositoryAccess.ChildEntry>()) }
    var showNewNoteDialog by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var menuTargetPath by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<File?>(null) }
    var imageShown by remember { mutableStateOf<File?>(null) }
    imageShown?.let { ImageViewerDialog(it) { imageShown = null } }
    var moveTarget by remember { mutableStateOf<File?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showRepoRename by remember { mutableStateOf(false) }
    var showOptionsColorPicker by remember { mutableStateOf(false) }
    var showOptionsRemoveConfirm by remember { mutableStateOf(false) }
    var isRepairingLinks by remember { mutableStateOf(false) }

    fun refresh() {
        children = FileRepositoryAccess.listChildren(currentDir, state.config.noteExtensions, state.config.allExtensions, state.config.noteSortOrder, state.config.listImages)
    }

    LaunchedEffect(screen.relativeDir, repo.id) {
        state.reloadFavorites(repo.id)
        refresh()
    }
    LaunchedEffect(repo.id, children) { state.refreshFolderCounts(repo) }

    // Favoris en tête (dossiers d'abord, comme `listChildren`) ; tri stable.
    val shown = if (state.config.noteSortFavoritesFirst) {
        val (dirs, files) = children.partition { it.isDirectory }
        dirs + files.sortedByDescending {
            NoteFavoritesStore.isFavorite(state.config.favorites, repo.id, FileRepositoryAccess.relativePath(root, it.file))
        }
    } else children

    fun open(child: FileRepositoryAccess.ChildEntry) {
        if (child.isDirectory) {
            state.screen = Screen.Browser(repo.id, FileRepositoryAccess.relativePath(root, child.file))
        } else if (Attachments.isImageName(child.file.name)) {
            imageShown = child.file
        } else {
            state.openNoteInTab(repo.id, FileRepositoryAccess.relativePath(root, child.file))
        }
    }

    fun goUp() {
        state.screen = if (screen.relativeDir.isEmpty()) Screen.RepositoryList
        else Screen.Browser(repo.id, screen.relativeDir.substringBeforeLast('/', ""))
    }

    val navigation = remember(repo.id, screen.relativeDir) { ListNavigation() }
    val currentShown by rememberUpdatedState(shown)
    DisposableEffect(navigation) {
        state.listKeyHandler = { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.Backspace && !event.isCtrlPressed && !event.isAltPressed) {
                goUp()
                true
            }
            else navigation.handle(event, currentShown.size) { open(currentShown[it]) }
        }
        onDispose { state.listKeyHandler = null }
    }

    var showImageManager by remember { mutableStateOf(false) }
    if (showImageManager) {
        ImageManagerDialog(
            root = File(repo.rootPath), extensions = state.config.noteExtensions, allExtensions = state.config.allExtensions,
            note = null, onNoteImageDeleted = {}, onChanged = { refresh() }, onClose = { showImageManager = false },
        )
    }

    fun repairLinks() {
        isRepairingLinks = true
        statusMessage = tr("browser.optionsRepairing")
        coroutineScope.launch {
            val repaired = withContext(Dispatchers.IO) {
                state.ensureIndexed(repo)
                LinkRepair.repairAllLinks(repo, state.indexer, state.config.idPattern)
            }
            isRepairingLinks = false
            statusMessage = tr("browser.repairLinksDone", repaired)
            refresh()
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TipIconButton(tr("browser.back"), onClick = { goUp() }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = tr("browser.back"))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "${repo.displayName}${if (screen.relativeDir.isNotEmpty()) "/${screen.relativeDir}" else ""}",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            Box {
                TipIconButton(tr("browser.sort"), onClick = { showSortMenu = true }) {
                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = tr("browser.sort"))
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(tr("browser.sortName")) },
                        leadingIcon = {
                            if (state.config.noteSortOrder == "name") Icon(Icons.Filled.Check, contentDescription = null)
                        },
                        onClick = {
                            state.updateConfig { it.copy(noteSortOrder = "name") }
                            showSortMenu = false
                            refresh()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("browser.sortModified")) },
                        leadingIcon = {
                            if (state.config.noteSortOrder == "modified") Icon(Icons.Filled.Check, contentDescription = null)
                        },
                        onClick = {
                            state.updateConfig { it.copy(noteSortOrder = "modified") }
                            showSortMenu = false
                            refresh()
                        },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(tr("browser.sortFavoritesFirst")) },
                        leadingIcon = {
                            if (state.config.noteSortFavoritesFirst) Icon(Icons.Filled.Check, contentDescription = null)
                        },
                        onClick = {
                            state.updateConfig { it.copy(noteSortFavoritesFirst = !it.noteSortFavoritesFirst) }
                            showSortMenu = false
                        },
                    )
                }
            }
            TipIconButton(tr("browser.newNote"), onClick = { showNewNoteDialog = true }) {
                Icon(Icons.Filled.NoteAdd, contentDescription = tr("browser.newNote"))
            }
            TipIconButton(tr("browser.search"), onClick = { state.screen = Screen.Search(repo.id) }) {
                Icon(Icons.Filled.Search, contentDescription = tr("browser.search"))
            }
            Box {
                TipIconButton(tr("browser.optionsDesc"), onClick = { showOptionsMenu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = tr("browser.optionsDesc"))
                }
                DropdownMenu(expanded = showOptionsMenu, onDismissRequest = { showOptionsMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(tr("browser.optionsRename")) },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = { showOptionsMenu = false; showRepoRename = true },
                    )
                    DropdownMenuItem(
                        text = { Text(tr(if (isRepairingLinks) "browser.optionsRepairing" else "browser.optionsRepairLinks")) },
                        leadingIcon = { Icon(Icons.Filled.Build, contentDescription = null) },
                        enabled = !isRepairingLinks,
                        onClick = { showOptionsMenu = false; repairLinks() },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("browser.manageImages")) },
                        leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                        onClick = { showOptionsMenu = false; showImageManager = true },
                    )
                    // Le menu reste ouvert : la case montre le nouvel état.
                    DropdownMenuItem(
                        text = { Text(tr("browser.optionsIncludeExtension")) },
                        leadingIcon = {
                            Icon(
                                if (repo.includeExtensionInLinks) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                                contentDescription = null,
                            )
                        },
                        onClick = { state.setIncludeExtensionInLinks(repo.id, !repo.includeExtensionInLinks) },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("repo.colorDesc")) },
                        leadingIcon = { Icon(Icons.Filled.Palette, contentDescription = null) },
                        onClick = { showOptionsMenu = false; showOptionsColorPicker = true },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(tr("editor.plugins")) },
                        leadingIcon = { Icon(Icons.Filled.Build, contentDescription = null) },
                        onClick = { showOptionsMenu = false; state.showPlugins = true },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("editor.settings")) },
                        leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        onClick = { showOptionsMenu = false; state.openSettings(screen) },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("help.title")) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null) },
                        onClick = { showOptionsMenu = false; state.openHelp(screen) },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(tr("repo.remove")) },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                        onClick = { showOptionsMenu = false; showOptionsRemoveConfirm = true },
                    )
                }
            }
            TipIconButton(tr("browser.refresh"), onClick = { state.reloadFavorites(repo.id); refresh() }) {
                Icon(Icons.Filled.Refresh, contentDescription = tr("browser.refresh"))
            }
        }
        statusMessage?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(8.dp))

        Spacer(Modifier.height(8.dp))

        val listState = rememberLazyListState()
        KeepSelectionVisible(navigation, listState)
Box(modifier = Modifier.fillMaxSize()) {
LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
            itemsIndexed(shown, key = { _, it -> it.file.absolutePath }) { index, child ->
                val isFavoriteRow = !child.isDirectory &&
                    NoteFavoritesStore.isFavorite(state.config.favorites, repo.id, FileRepositoryAccess.relativePath(root, child.file))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (index == navigation.selected) rowSelectionColor()
                            else if (isFavoriteRow) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            else Color.Transparent,
                        )
                        .padding(vertical = 6.dp)
                        .clickable { open(child) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (child.isDirectory) Icons.Filled.Folder
                        else if (Attachments.isImageName(child.file.name)) Icons.Filled.Image else Icons.Filled.Description,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            child.file.name,
                            color = if (child.isDirectory) Color.Unspecified
                            else LocalContentColor.current.copy(alpha = NoteAge.alphaFor(child.file.lastModified(), state.config.ageTintSettings())),
                        )
                        if (!child.isDirectory) {
                            Text(
                                tr("browser.lastModified", dateFormat.format(Date(child.file.lastModified()))),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (child.isDirectory) {
                        state.folderCount(repo.id, FileRepositoryAccess.relativePath(root, child.file))?.let { n ->
                            Tip(tr("browser.folderCountTooltip", n)) {
                                Text(n.toString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                    }
                    if (!child.isDirectory && !Attachments.isImageName(child.file.name)) {
                        val childRel = FileRepositoryAccess.relativePath(root, child.file)
                        val favorite = NoteFavoritesStore.isFavorite(state.config.favorites, repo.id, childRel)
                        TipIconButton(tr(if (favorite) "browser.unfavorite" else "browser.favorite"), onClick = { state.toggleFavorite(repo.id, childRel) }) {
                            Icon(
                                if (favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = tr(if (favorite) "browser.unfavorite" else "browser.favorite"),
                            )
                        }
                        Box {
                            TipIconButton(tr("browser.moreActions"), onClick = { menuTargetPath = child.file.absolutePath }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = tr("browser.moreActions"))
                            }
                            DropdownMenu(
                                expanded = menuTargetPath == child.file.absolutePath,
                                onDismissRequest = { menuTargetPath = null },
                            ) {
                                DropdownMenuItem(text = { Text(tr("browser.rename")) }, onClick = {
                                    menuTargetPath = null
                                    renameTarget = child.file
                                    renameText = child.file.nameWithoutExtension
                                })
                                DropdownMenuItem(text = { Text(tr("browser.move")) }, onClick = {
                                    menuTargetPath = null
                                    moveTarget = child.file
                                })
                                DropdownMenuItem(text = { Text(tr("browser.duplicate")) }, onClick = {
                                    menuTargetPath = null
                                    when (val result = FileRepositoryAccess.duplicateNote(child.file)) {
                                        is FileRepositoryAccess.DuplicateResult.Duplicated -> {
                                            state.onNoteDuplicated(repo, result.file)
                                            statusMessage = tr("browser.duplicateDone", result.file.name)
                                            refresh()
                                        }
                                        FileRepositoryAccess.DuplicateResult.AlreadyExists ->
                                            statusMessage = tr("browser.duplicateExists", "${child.file.nameWithoutExtension}_copy")
                                        FileRepositoryAccess.DuplicateResult.Failed ->
                                            statusMessage = tr("browser.duplicateFailed")
                                    }
                                })
                                DropdownMenuItem(text = { Text(tr("browser.delete")) }, onClick = {
                                    menuTargetPath = null
                                    deleteTarget = child.file
                                })
                            }
                        }
                    }
                }
            }
            if (children.isEmpty()) {
                item {
                    TextButton(onClick = {}) { Text(tr("browser.empty")) }
                }
            }
        }
ListScrollbar(listState)
}
    }

    if (showNewNoteDialog) {
        NewNoteDialog(
            initial = TextFieldValue(""),
            onCreate = { typed ->
                val name = FileRepositoryAccess.ensureExtension(typed, state.config.noteExtensions)
                val file = File(currentDir, name)
                showNewNoteDialog = false
                if (!file.exists()) {
                    writeNewNote(state, repo, file)
                    refresh()
                    state.openNoteInTab(repo.id, FileRepositoryAccess.relativePath(root, file))
                } else {
                    statusMessage = tr("browser.duplicateExists", name)
                }
            },
            onDismiss = { showNewNoteDialog = false },
        )
    }

    renameTarget?.let { target ->
        Dialog(onDismissRequest = { renameTarget = null }) {
            Card(modifier = Modifier.widthIn(min = 280.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(tr("browser.renameTitle"), style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        label = { Text(tr("browser.renameLabel")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                    Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { renameTarget = null }) { Text(tr("editor.cancel")) }
                        TextButton(onClick = {
                            val oldRelPath = FileRepositoryAccess.relativePath(root, target)
                            val typed = renameText.trim()
                            val keepsExtension = typed.isEmpty() || target.extension.isEmpty() ||
                                state.config.noteExtensions.any { typed.endsWith(".$it", ignoreCase = true) }
                            val renamed = if (keepsExtension) FileRepositoryAccess.renameNote(target, typed, state.config.noteExtensions)
                                else FileRepositoryAccess.renameNote(target, "$typed.${target.extension}", listOf(target.extension))
                            if (renamed != null) {
                                state.onNoteRenamed(repo, oldRelPath, renamed)
                                refresh()
                                renameTarget = null
                            } else {
                                statusMessage = tr("browser.renameFailed")
                            }
                        }) { Text(tr("common.ok")) }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(tr("browser.deleteConfirmTitle")) },
            text = { Text(tr("browser.deleteConfirmMessage", target.name)) },
            confirmButton = {
                TextButton(onClick = {
                    val relPath = FileRepositoryAccess.relativePath(root, target)
                    if (FileRepositoryAccess.deleteNote(target)) {
                        state.onNoteDeleted(repo, relPath)
                        refresh()
                    }
                    deleteTarget = null
                }) { Text(tr("common.delete")) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(tr("editor.cancel")) }
            },
        )
    }

    moveTarget?.let { target ->
        MoveNoteDialog(
            repositories = state.config.repositories.sortedBy { it.order },
            currentRepositoryId = repo.id,
            currentRelativeDir = screen.relativeDir,
            onMove = { targetRepo, targetRelativeDir ->
                val oldRelPath = FileRepositoryAccess.relativePath(root, target)
                val targetDir = if (targetRelativeDir.isEmpty()) File(targetRepo.rootPath) else File(targetRepo.rootPath, targetRelativeDir)
                when (val result = FileRepositoryAccess.moveNote(target, targetDir)) {
                    is FileRepositoryAccess.MoveResult.Moved -> {
                        state.onNoteMoved(repo, oldRelPath, targetRepo, result.file, sourceRemoved = true)
                        statusMessage = tr("browser.moveDone")
                        refresh()
                        moveTarget = null
                    }
                    is FileRepositoryAccess.MoveResult.CopiedButSourceKept -> {
                        state.onNoteMoved(repo, oldRelPath, targetRepo, result.file, sourceRemoved = false)
                        statusMessage = tr("browser.movePartial")
                        refresh()
                        moveTarget = null
                    }
                    FileRepositoryAccess.MoveResult.Failed -> statusMessage = tr("browser.moveFailed")
                }
            },
            onDismiss = { moveTarget = null },
        )
    }

    if (showRepoRename) {
        RenameRepositoryDialog(
            currentName = repo.displayName,
            onRename = { state.renameRepository(repo.id, it); showRepoRename = false },
            onDismiss = { showRepoRename = false },
        )
    }

    if (showOptionsColorPicker) {
        RepositoryColorPickerDialog(
            current = repo.colorTag,
            onPick = {
                state.setColorTag(repo.id, it)
                showOptionsColorPicker = false
            },
            onDismiss = { showOptionsColorPicker = false },
        )
    }

    if (showOptionsRemoveConfirm) {
        AlertDialog(
            onDismissRequest = { showOptionsRemoveConfirm = false },
            title = { Text(tr("repo.removeConfirmTitle")) },
            text = { Text(tr("repo.removeConfirmMessage", repo.displayName)) },
            confirmButton = {
                TextButton(onClick = {
                    showOptionsRemoveConfirm = false
                    // `state.removeRepository` navigue déjà hors de cet écran si c'est le
                    // dépôt affiché (voir `AppState.removeRepository`) — rien d'autre à faire.
                    state.removeRepository(repo.id)
                }) { Text(tr("repo.remove")) }
            },
            dismissButton = {
                TextButton(onClick = { showOptionsRemoveConfirm = false }) { Text(tr("editor.cancel")) }
            },
        )
    }
}

@Composable
private fun RenameRepositoryDialog(currentName: String, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(currentName) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("browser.optionsRename")) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(tr("browser.optionsRepoName")) },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { if (name.isNotBlank()) onRename(name) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onRename(name) }) { Text(tr("common.ok")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("editor.cancel")) } },
    )
}
