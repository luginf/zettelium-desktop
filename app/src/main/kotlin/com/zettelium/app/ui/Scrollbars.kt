package com.zettelium.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Ascenseurs (desktop uniquement) : à poser dans un `Box` à côté du contenu défilant. */
@Composable
fun BoxScope.ListScrollbar(state: LazyListState) {
    // matchParentSize : l'ascenseur ne doit pas agrandir un Box ajusté à son contenu (dialogues).
    Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
        VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.fillMaxHeight())
    }
}

@Composable
fun BoxScope.ContentScrollbar(state: ScrollState) {
    Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
        VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.fillMaxHeight())
    }
}

private val SCROLLBAR_GUTTER = 14.dp

/** `LazyColumn` avec son ascenseur. */
@Composable
fun ScrollList(modifier: Modifier, state: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) {
    Box(modifier) {
        LazyColumn(Modifier.fillMaxWidth().padding(end = SCROLLBAR_GUTTER), state = state, content = content)
        ListScrollbar(state)
    }
}

/** Colonne défilante avec son ascenseur ; [contentModifier] s'applique à l'intérieur du défilement. */
@Composable
fun ScrollColumn(modifier: Modifier, contentModifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val state = rememberScrollState()
    Box(modifier) {
        Column(Modifier.fillMaxWidth().verticalScroll(state).padding(end = SCROLLBAR_GUTTER).then(contentModifier), content = content)
        ContentScrollbar(state)
    }
}
