package com.zettelium.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.i18n.tr
import java.io.File
import java.text.DateFormat
import java.util.Date

/**
 * Liste des sauvegardes horodatées d'une note — équivalent fonctionnel de
 * `BackupRestoreSheet.kt` Android (round 17 de son CLAUDE.md), `Dialog` plutôt que
 * `ModalBottomSheet` (PLAN.md). Tap = charge le contenu choisi (l'appelant, `EditorScreen`,
 * l'applique comme une frappe normale — dirty/undo/sauvegarde manuelle, jamais une
 * écrasement direct du fichier, même précaution qu'Android).
 */
@Composable
fun BackupRestoreDialog(backups: List<File>, onRestore: (File) -> Unit, onDismiss: () -> Unit) {
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
val navigation = remember { ListNavigation() }
    val listState = rememberLazyListState()
    KeepSelectionVisible(navigation, listState)
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.widthIn(min = 320.dp, max = 480.dp).dialogListKeys(navigation, backups.size) { onRestore(backups[it]) }) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(tr("editor.backupRestoreTitle"), style = MaterialTheme.typography.titleMedium)
                if (backups.isEmpty()) {
                    Text(tr("editor.backupRestoreEmpty"), modifier = Modifier.padding(top = 12.dp))
                } else {
                    ScrollList(Modifier.fillMaxWidth().height(240.dp).padding(top = 8.dp), listState) {
                        itemsIndexed(backups, key = { _, b -> b.absolutePath }) { index, backup ->
                            ListItem(
                                headlineContent = { Text(dateFormat.format(Date(backup.lastModified()))) },
                                supportingContent = { Text(backup.name) },
                                colors = rowColors(index == navigation.selected),
                                modifier = Modifier.clickable { onRestore(backup) },
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(tr("editor.backupRestoreCancel")) }
                }
            }
        }
    }
}
