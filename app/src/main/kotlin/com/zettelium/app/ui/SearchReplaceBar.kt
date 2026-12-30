package com.zettelium.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.zettelium.app.i18n.tr

/** Barre de recherche de l'éditeur, avec la ligne de remplacement quand [showReplace]. */
@Composable
internal fun SearchReplaceBar(
    query: String,
    onQueryChange: (String) -> Unit,
    replacement: String,
    onReplacementChange: (String) -> Unit,
    showReplace: Boolean,
    focusRequest: Int,
    matchCount: Int,
    matchIndex: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onReplace: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
) {
    val searchFocus = remember { FocusRequester() }
    val replaceFocus = remember { FocusRequester() }
    // (Ré)ouverture : texte précédent sélectionné, la frappe le remplace.
    var field by remember { mutableStateOf(TextFieldValue(query)) }
    LaunchedEffect(focusRequest, showReplace) {
        field = field.copy(selection = TextRange(0, field.text.length))
        if (showReplace && field.text.isNotEmpty()) replaceFocus.requestFocus() else searchFocus.requestFocus()
    }
    // Échap ferme la barre ; Entrée agit sans quitter le champ ; Tab passe à l'autre champ.
    fun Modifier.keys(other: FocusRequester, onEnter: () -> Unit) = onPreviewKeyEvent {
        val down = it.type == KeyEventType.KeyDown
        when (it.key) {
            Key.Escape -> { if (down) onClose(); true }
            Key.Enter, Key.NumPadEnter -> { if (down) onEnter(); true }
            Key.Tab -> showReplace.also { both -> if (both && down) other.requestFocus() }
            else -> false
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = field,
                onValueChange = { field = it; onQueryChange(it.text) },
                label = { Text(tr("editor.searchPlaceholder")) },
                singleLine = true,
                modifier = Modifier.weight(1f).focusRequester(searchFocus).keys(replaceFocus, onNext),
            )
            Text(
                if (matchCount == 0) tr("editor.searchNoResults") else tr("editor.searchCount", matchIndex + 1, matchCount),
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            TipIconButton(tr("editor.searchPrev"), onClick = onPrev, enabled = matchCount > 0) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = tr("editor.searchPrev"))
            }
            TipIconButton(tr("editor.searchNext"), onClick = onNext, enabled = matchCount > 0) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr("editor.searchNext"))
            }
            TipIconButton(tr("editor.searchClose"), onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = tr("editor.searchClose"))
            }
        }
        if (showReplace) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = replacement,
                    onValueChange = onReplacementChange,
                    label = { Text(tr("editor.replaceWith")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).focusRequester(replaceFocus).keys(searchFocus, onReplace),
                )
                TextButton(onClick = { onReplace(); replaceFocus.requestFocus() }, enabled = matchCount > 0) { Text(tr("editor.replaceOne")) }
                TextButton(onClick = { onReplaceAll(); replaceFocus.requestFocus() }, enabled = matchCount > 0) { Text(tr("editor.replaceAll")) }
            }
        }
    }
}
