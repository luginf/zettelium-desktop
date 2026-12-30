package com.zettelium.app.ui

import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.data.Repository
import com.zettelium.app.i18n.tr
import java.io.File

/**
 * Écran liste des dépôts — ajout via un sélecteur de dossier natif Swing
 * (`JFileChooser(DIRECTORIES_ONLY)`, PLAN.md décision 4 : le plus simple et déjà disponible
 * sans dépendance supplémentaire, pas besoin d'AWT/Swing avancé), suppression, ouverture.
 */
@Composable
fun RepositoryPickerScreen(state: ZetteliumAppState) {
    // Couleur de dépôt réglable + renommage du dépôt — gap d'audit round 4 comblé :
    // `Repository.colorTag`/`ZetteliumAppState.setColorTag`/`renameRepository` existaient déjà
    // (le premier depuis le round 3) sans aucun point d'entrée UI.
    var colorPickerFor by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<Repository?>(null) }
    var renameText by remember { mutableStateOf("") }
    // Confirmation avant retrait (gap Android round 43 comblé) : un tap malencontreux sur
    // l'icône ne retirait auparavant le dépôt de la liste sans AUCUNE confirmation.
    var showFolderPicker by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<Repository?>(null) }
    val repositories = state.config.repositories.sortedBy { it.order }
    val navigation = remember { ListNavigation() }
    LaunchedEffect(state.config.repositories.map { it.id }) {
        state.config.repositories.forEach { state.refreshFolderCounts(it) }
    }
    DisposableEffect(Unit) {
        state.listKeyHandler = { event ->
            val shown = state.config.repositories.sortedBy { it.order }
            navigation.handle(event, shown.size) { state.screen = Screen.Browser(shown[it].id) }
        }
        onDispose { state.listKeyHandler = null }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tr("repo.title"), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { state.screen = Screen.Search(null) }) {
                    Icon(Icons.Filled.Search, contentDescription = tr("repo.search"))
                }
                TipIconButton(tr("editor.plugins"), onClick = { state.showPlugins = true }) {
                    Icon(Icons.Filled.Build, contentDescription = tr("editor.plugins"))
                }
                TipIconButton(tr("help.title"), onClick = { state.openHelp(Screen.RepositoryList) }) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = tr("help.title"))
                }
                TipIconButton(tr("repo.settings"), onClick = { state.openSettings(Screen.RepositoryList) }) {
                    Icon(Icons.Filled.Settings, contentDescription = tr("repo.settings"))
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { showFolderPicker = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(tr("repo.add"), maxLines = 1, softWrap = false)
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        if (state.config.repositories.isEmpty()) {
            Text(tr("repo.empty"))
        } else {
            val listState = rememberLazyListState()
            KeepSelectionVisible(navigation, listState)
            ScrollList(Modifier.fillMaxSize(), listState) {
                itemsIndexed(repositories) { index, repo ->
                    // Couleur/retrait consolidés dans un menu "⋮" (round "inventaire d'UI
                    // comparable", demande explicite de l'utilisateur) — mécanisme unifié avec
                    // Android (`RepositoryPickerScreen.kt`, même 2 entrées). Renommer reste une
                    // icône séparée, toujours visible : Android n'a pas d'équivalent à cet
                    // endroit (seulement depuis "Options du dépôt"), pas de raison de le
                    // dégrader ici.
                    var menuExpanded by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (index == navigation.selected) rowSelectionColor() else Color.Transparent)
                            .padding(vertical = 4.dp)
                            .clickable { state.screen = Screen.Browser(repo.id) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val colorHex = repo.colorTag
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(colorHex?.let { runCatching { Color(parseHexColor(it)) }.getOrNull() } ?: Color.Transparent)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Filled.Folder, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(repo.displayName, style = MaterialTheme.typography.bodyLarge)
                            Text(repo.rootPath, style = MaterialTheme.typography.bodySmall)
                        }
                        state.folderCount(repo.id, "")?.let { n ->
                            Tip(tr("browser.folderCountTooltip", n)) {
                                Text(n.toString(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        IconButton(onClick = {
                            renameTarget = repo
                            renameText = repo.displayName
                        }) {
                            Icon(Icons.Filled.Edit, contentDescription = tr("browser.rename"))
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = tr("repo.menuDesc"))
                            }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text(tr("repo.colorDesc")) },
                                    onClick = {
                                        menuExpanded = false
                                        colorPickerFor = repo.id
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("repo.remove")) },
                                    onClick = {
                                        menuExpanded = false
                                        removeTarget = repo
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    colorPickerFor?.let { id ->
        val current = state.config.repositories.firstOrNull { it.id == id }?.colorTag
        RepositoryColorPickerDialog(
            current = current,
            onPick = { state.setColorTag(id, it) },
            onDismiss = { colorPickerFor = null },
        )
    }

    removeTarget?.let { repo ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text(tr("repo.removeConfirmTitle")) },
            text = { Text(tr("repo.removeConfirmMessage", repo.displayName)) },
            confirmButton = {
                TextButton(onClick = {
                    state.removeRepository(repo.id)
                    removeTarget = null
                }) { Text(tr("repo.remove")) }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) { Text(tr("editor.cancel")) }
            },
        )
    }

    if (showFolderPicker) {
        FilePickerDialog(
            title = tr("repo.pickDialogTitle"),
            extensions = null,
            onPick = { showFolderPicker = false; state.addRepository(it) },
            onDismiss = { showFolderPicker = false },
        )
    }

    renameTarget?.let { repo ->
        Dialog(onDismissRequest = { renameTarget = null }) {
            Card(modifier = Modifier.width(320.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(tr("browser.repositoryRenameTitle"), style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                    Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { renameTarget = null }) { Text(tr("editor.cancel")) }
                        TextButton(onClick = {
                            state.renameRepository(repo.id, renameText)
                            renameTarget = null
                        }) { Text(tr("common.ok")) }
                    }
                }
            }
        }
    }
}

/** Petit utilitaire local — `#RRGGBB` -> Int ARGB, sans dépendre d'`android.graphics.Color`. */
private fun parseHexColor(hex: String): Int {
    val cleaned = hex.removePrefix("#")
    val rgb = cleaned.toLong(16).toInt()
    return (0xFF shl 24) or rgb
}
