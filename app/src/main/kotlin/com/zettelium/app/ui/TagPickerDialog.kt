package com.zettelium.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zettelium.app.data.storage.foldForSearch
import com.zettelium.app.i18n.tr

// Choix d'un tag existant (filtrable) ou saisie d'un nouveau.
@Composable
fun TagPickerDialog(tags: List<Pair<String, Int>>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val needle = foldForSearch(query.trim().trimStart('#'), false)
    val matches = tags.filter { needle in foldForSearch(it.first, false) }
    val newTag = EditorFormatting.cleanTagName(query)?.takeIf { name -> tags.none { it.first == name } }
    val picks = listOfNotNull(newTag) + matches.map { it.first }
    val navigation = remember(picks) { ListNavigation() }
    val listState = rememberLazyListState()
    KeepSelectionVisible(navigation, listState)
    val fieldFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { fieldFocus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("editor.insertTag")) },
        text = {
            Column(Modifier.dialogListKeys(navigation, picks.size, requestFocus = false) { onPick(picks[it]) }) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(tr("tags.pickerHint")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus),
                )
                ScrollList(Modifier.fillMaxWidth().height(260.dp).padding(top = 8.dp), listState) {
                    if (newTag != null) {
                        item { TagRow(tr("tags.pickerAdd", newTag), navigation.selected == 0) { onPick(newTag) } }
                    } else if (tags.isEmpty()) {
                        item { Text(tr("tags.pickerEmpty")) }
                    }
                    itemsIndexed(matches, key = { _, m -> m.first }) { i, (tag, count) ->
                        TagRow("#$tag ($count)", navigation.selected == i + (if (newTag != null) 1 else 0)) { onPick(tag) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("editor.backupRestoreCancel")) } },
    )
}

@Composable
private fun TagRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        Modifier.fillMaxWidth()
            .background(if (selected) rowSelectionColor() else Color.Transparent)
            .clickable(onClick = onClick).padding(vertical = 8.dp),
    )
}
