package com.zettelium.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.data.Note
import com.zettelium.app.i18n.tr

/** Sélecteur filtrable de note pour insérer un lien Zettelkasten. */
@Composable
internal fun LinkPickerDialog(entries: List<Note>, onPick: (Note) -> Unit, onDismiss: () -> Unit) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(entries, filter) {
        val q = filter.lowercase()
        if (q.isBlank()) entries else entries.filter { it.fileName.lowercase().contains(q) || (it.zkId?.contains(q) == true) }
    }
    val navigation = remember(filtered) { ListNavigation() }
    val listState = rememberLazyListState()
    KeepSelectionVisible(navigation, listState)
    val fieldFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { fieldFocus.requestFocus() }
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.widthIn(min = 320.dp, max = 480.dp).dialogListKeys(navigation, filtered.size, requestFocus = false) { onPick(filtered[it]) }) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(tr("editor.linkPickerTitle"), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    label = { Text(tr("editor.linkPickerFilter")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).focusRequester(fieldFocus),
                )
                if (filtered.isEmpty()) {
                    Text(tr("editor.linkPickerEmpty"), modifier = Modifier.padding(top = 12.dp))
                } else {
                    // `fill = false` : le bouton Annuler reste visible sous une longue liste.
                    ScrollList(Modifier.weight(1f, fill = false).fillMaxWidth().padding(top = 8.dp), listState) {
                        itemsIndexed(filtered, key = { _, n -> n.repositoryId + "/" + n.path }) { index, note ->
                            ListItem(
                                headlineContent = { Text(note.fileName) },
                                supportingContent = { note.zkId?.let { Text(it) } },
                                colors = rowColors(index == navigation.selected),
                                modifier = Modifier.clickable { onPick(note) },
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(tr("editor.linkPickerCancel")) }
                }
            }
        }
    }
}
