package com.zettelium.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.data.Repository
import com.zettelium.app.data.storage.FileRepositoryAccess
import com.zettelium.app.i18n.tr
import java.io.File

/**
 * Sélecteur de destination pour déplacer une note — dépôt (si plusieurs enregistrés) +
 * navigation dans son arborescence de sous-dossiers, port fonctionnel de
 * `MoveNoteDialog.kt` Android (round 14 de son CLAUDE.md), mécanisme `Dialog` plutôt que
 * feuille modale (PLAN.md décision "Fenêtres modales"). Le déplacement lui-même
 * (`FileRepositoryAccess.moveNote`, copie + suppression) est appelé par `BrowserScreen`,
 * pas ici — ce composable ne fait que choisir la cible.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveNoteDialog(
    repositories: List<Repository>,
    currentRepositoryId: String,
    currentRelativeDir: String,
    onMove: (Repository, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedRepo by remember { mutableStateOf(repositories.first { it.id == currentRepositoryId }) }
    var relativeDir by remember(selectedRepo) { mutableStateOf("") }
    var repoMenuExpanded by remember { mutableStateOf(false) }

    val root = File(selectedRepo.rootPath)
    val currentDir = if (relativeDir.isEmpty()) root else File(root, relativeDir)
    val subDirs = remember(selectedRepo, relativeDir) {
        (currentDir.listFiles() ?: emptyArray())
            .filter { it.isDirectory && it.name != FileRepositoryAccess.BACKUPS_DIR_NAME && it.name != FileRepositoryAccess.PLUGINS_DIR_NAME }
            .sortedBy { it.name.lowercase() }
    }
    val isSameLocation = selectedRepo.id == currentRepositoryId && relativeDir == currentRelativeDir

val navigation = remember(selectedRepo, relativeDir) { ListNavigation() }
    val listState = rememberLazyListState()
    KeepSelectionVisible(navigation, listState)
    fun enter(dir: File) { relativeDir = if (relativeDir.isEmpty()) dir.name else "$relativeDir/${dir.name}" }
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.widthIn(min = 320.dp, max = 480.dp).dialogListKeys(
                navigation, subDirs.size,
                onBack = { if (relativeDir.isNotEmpty()) relativeDir = relativeDir.substringBeforeLast('/', "") },
            ) { enter(subDirs[it]) },
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(tr("browser.moveTitle"), style = MaterialTheme.typography.titleMedium)

                if (repositories.size > 1) {
                    ExposedDropdownMenuBox(
                        expanded = repoMenuExpanded,
                        onExpandedChange = { repoMenuExpanded = it },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) {
                        OutlinedTextField(
                            value = selectedRepo.displayName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(tr("browser.moveRepository")) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = repoMenuExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(),
                        )
                        DropdownMenu(expanded = repoMenuExpanded, onDismissRequest = { repoMenuExpanded = false }) {
                            repositories.forEach { repo ->
                                DropdownMenuItem(
                                    text = { Text(repo.displayName) },
                                    onClick = {
                                        repoMenuExpanded = false
                                        selectedRepo = repo
                                    },
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    IconButton(enabled = relativeDir.isNotEmpty(), onClick = {
                        relativeDir = relativeDir.substringBeforeLast('/', "")
                    }) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = tr("browser.moveUp"))
                    }
                    Text(
                        selectedRepo.displayName + if (relativeDir.isNotEmpty()) "/$relativeDir" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                }

                ScrollList(Modifier.fillMaxWidth().height(220.dp).padding(top = 4.dp), listState) {
                    itemsIndexed(subDirs, key = { _, d -> d.absolutePath }) { index, dir ->
                        ListItem(
                            leadingContent = { Icon(Icons.Filled.Folder, contentDescription = null) },
                            headlineContent = { Text(dir.name) },
                            colors = rowColors(index == navigation.selected),
                            modifier = Modifier.clickable { enter(dir) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text(tr("editor.cancel")) }
                    Spacer(Modifier.width(8.dp))
                    Button(enabled = !isSameLocation, onClick = { onMove(selectedRepo, relativeDir) }) {
                        Text(tr("browser.moveHere"))
                    }
                }
            }
        }
    }
}
