package com.zettelium.app.ui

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material3.Switch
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
    var newNoteName by remember { mutableStateOf("") }
    var showNewNoteDialog by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var menuTargetPath by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<File?>(null) }
    var moveTarget by remember { mutableStateOf<File?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showOptionsDialog by remember { mutableStateOf(false) }
    var showOptionsColorPicker by remember { mutableStateOf(false) }
    var showOptionsRemoveConfirm by remember { mutableStateOf(false) }
    var isRepairingLinks by remember { mutableStateOf(false) }

    fun refresh() {
        children = FileRepositoryAccess.listChildren(currentDir, state.config.noteExtensions, state.config.allExtensions, state.config.noteSortOrder)
    }

    LaunchedEffect(screen.relativeDir, repo.id) {
        refresh()
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                if (screen.relativeDir.isEmpty()) {
                    state.screen = Screen.RepositoryList
                } else {
                    val parent = screen.relativeDir.substringBeforeLast('/', "")
                    state.screen = Screen.Browser(repo.id, parent)
                }
            }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = tr("browser.back"))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "${repo.displayName}${if (screen.relativeDir.isNotEmpty()) "/${screen.relativeDir}" else ""}",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            Box {
                IconButton(onClick = { showSortMenu = true }) {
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
            IconButton(onClick = { newNoteName = ""; showNewNoteDialog = true }) {
                Icon(Icons.Filled.NoteAdd, contentDescription = tr("browser.newNote"))
            }
            IconButton(onClick = { state.screen = Screen.Search(repo.id) }) {
                Icon(Icons.Filled.Search, contentDescription = tr("browser.search"))
            }
            // Bouton "options du dépôt" (round 5 fidélité — regroupe renommer/réparer les
            // liens/inclure l'extension dans les liens, comme le dialogue `RepositoryOptionsDialog`
            // d'Android, plutôt qu'une icône clé à molette isolée).
            IconButton(onClick = { showOptionsDialog = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = tr("browser.optionsDesc"))
            }
            IconButton(onClick = { refresh() }) {
                Icon(Icons.Filled.Refresh, contentDescription = tr("browser.refresh"))
            }
        }
        statusMessage?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(8.dp))

        Spacer(Modifier.height(8.dp))

        val listState = rememberLazyListState()
Box(modifier = Modifier.fillMaxSize()) {
LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
            // Favoris en tête (dossiers d'abord, comme `listChildren`) ; tri stable.
            val shown = if (state.config.noteSortFavoritesFirst) {
                val (dirs, files) = children.partition { it.isDirectory }
                dirs + files.sortedByDescending {
                    NoteFavoritesStore.isFavorite(state.config.favorites, repo.id, FileRepositoryAccess.relativePath(root, it.file))
                }
            } else children
            items(shown, key = { it.file.absolutePath }) { child ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable {
                            if (child.isDirectory) {
                                val childRel = FileRepositoryAccess.relativePath(root, child.file)
                                state.screen = Screen.Browser(repo.id, childRel)
                            } else {
                                val childRel = FileRepositoryAccess.relativePath(root, child.file)
                                state.openNoteInTab(repo.id, childRel)
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (child.isDirectory) Icons.Filled.Folder else Icons.Filled.Description,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(child.file.name)
                        if (!child.isDirectory) {
                            Text(
                                tr("browser.lastModified", dateFormat.format(Date(child.file.lastModified()))),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (!child.isDirectory) {
                        val childRel = FileRepositoryAccess.relativePath(root, child.file)
                        val favorite = NoteFavoritesStore.isFavorite(state.config.favorites, repo.id, childRel)
                        IconButton(onClick = { state.toggleFavorite(repo.id, childRel) }) {
                            Icon(
                                if (favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = tr(if (favorite) "browser.unfavorite" else "browser.favorite"),
                            )
                        }
                        Box {
                            IconButton(onClick = { menuTargetPath = child.file.absolutePath }) {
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
        val createNote = {
            val name = FileRepositoryAccess.ensureExtension(newNoteName.trim(), state.config.noteExtensions)
            val file = File(currentDir, name)
            if (newNoteName.isNotBlank() && !file.exists()) {
                FileRepositoryAccess.writeNote(file, "")
                showNewNoteDialog = false
                refresh()
                state.openNoteInTab(repo.id, FileRepositoryAccess.relativePath(root, file))
            } else if (newNoteName.isNotBlank()) {
                statusMessage = tr("browser.duplicateExists", name)
                showNewNoteDialog = false
            }
        }
        Dialog(onDismissRequest = { showNewNoteDialog = false }) {
            Card(modifier = Modifier.widthIn(min = 280.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(tr("browser.newNote"), style = MaterialTheme.typography.titleMedium)
                    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
                    OutlinedTextField(
                        value = newNoteName,
                        onValueChange = { newNoteName = it },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { createNote() }),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).focusRequester(focus),
                    )
                    androidx.compose.runtime.LaunchedEffect(Unit) { focus.requestFocus() }
                    Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showNewNoteDialog = false }) { Text(tr("editor.cancel")) }
                        TextButton(enabled = newNoteName.isNotBlank(), onClick = { createNote() }) { Text(tr("browser.create")) }
                    }
                }
            }
        }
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
                            val renamed = FileRepositoryAccess.renameNote(target, renameText, state.config.noteExtensions)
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

    if (showOptionsDialog) {
        RepositoryOptionsDialog(
            repositoryName = repo.displayName,
            includeExtensionInLinks = repo.includeExtensionInLinks,
            isRepairingLinks = isRepairingLinks,
            onRename = { state.renameRepository(repo.id, it) },
            onToggleIncludeExtension = { state.setIncludeExtensionInLinks(repo.id, it) },
            onRepairLinks = {
                isRepairingLinks = true
                coroutineScope.launch {
                    val repaired = withContext(Dispatchers.IO) {
                        state.ensureIndexed(repo)
                        LinkRepair.repairAllLinks(repo, state.indexer, state.config.idPattern)
                    }
                    isRepairingLinks = false
                    statusMessage = tr("browser.repairLinksDone", repaired)
                    refresh()
                }
            },
            onPickColor = {
                showOptionsDialog = false
                showOptionsColorPicker = true
            },
            onRequestRemove = {
                showOptionsDialog = false
                showOptionsRemoveConfirm = true
            },
            onDismiss = { showOptionsDialog = false },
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

/**
 * Options du dépôt (round 5 fidélité vs Android — porte `RepositoryOptionsDialog` d'Android,
 * `BrowserScreen.kt`) : renommer, réparer les liens Zettelkasten, et choisir si les liens
 * `[[cible|zkId]]` gardent l'extension de fichier. Regroupe ce qui était éparpillé côté
 * desktop (renommer seulement depuis `RepositoryPickerScreen`, réparer les liens comme icône
 * séparée, l'extension sans aucune UI) en un seul point d'entrée, comme Android.
 */
@Composable
private fun RepositoryOptionsDialog(
    repositoryName: String,
    includeExtensionInLinks: Boolean,
    isRepairingLinks: Boolean,
    onRename: (String) -> Unit,
    onToggleIncludeExtension: (Boolean) -> Unit,
    onRepairLinks: () -> Unit,
    onPickColor: () -> Unit,
    onRequestRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var nameInput by remember(repositoryName) { mutableStateOf(repositoryName) }
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.widthIn(min = 320.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(tr("browser.optionsTitle"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))

                Text(tr("browser.optionsRepoName"), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onRename(nameInput) }) {
                        Icon(Icons.Filled.Save, contentDescription = tr("browser.optionsRenameDesc"))
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isRepairingLinks, onClick = onRepairLinks)
                        .padding(vertical = 8.dp),
                ) {
                    if (isRepairingLinks) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Build, contentDescription = null)
                    }
                    Text(
                        tr(if (isRepairingLinks) "browser.optionsRepairing" else "browser.optionsRepairLinks"),
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr("browser.optionsIncludeExtension"))
                        Text(
                            tr("browser.optionsIncludeExtensionDesc"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = includeExtensionInLinks, onCheckedChange = onToggleIncludeExtension)
                }

                // "Couleur du dépôt"/"Retirer le dépôt" — round "inventaire d'UI comparable",
                // demande explicite de l'utilisateur : unifié avec Android/web, jusqu'ici
                // accessibles seulement depuis l'écran liste des dépôts.
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onPickColor).padding(vertical = 8.dp),
                ) {
                    Icon(Icons.Filled.Palette, contentDescription = null)
                    Text(tr("repo.colorDesc"), modifier = Modifier.padding(start = 12.dp))
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onRequestRemove).padding(vertical = 8.dp),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Text(tr("repo.remove"), modifier = Modifier.padding(start = 12.dp))
                }

                Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("common.close"))
                    }
                }
            }
        }
    }
}
