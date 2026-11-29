package com.zettelium.app.ui

import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zettelium.app.i18n.tr

/** Bande d'onglets en bas de l'éditeur (masquée avec un seul onglet). Clic = bascule, croix = fermeture, glisser = déplacer. */
@Composable
fun EditorTabBar(state: ZetteliumAppState, active: EditorTab?, showNew: Boolean) {
    val tabs = state.openTabs
    if (!state.config.tabsEnabled || tabs.isEmpty()) return
    val widths = remember { mutableStateMapOf<EditorTab, Int>() }
    var dragged by remember { mutableStateOf<EditorTab?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxWidth()) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .horizontalScroll(scroll),
    ) {
        tabs.forEach { tab ->
            key(tab) {
                val isActive = tab == active
                Box(Modifier.zIndex(if (dragged == tab) 1f else 0f).onSizeChanged { widths[tab] = it.width }) {
                    ContextMenuArea(items = {
                        listOf(
                            ContextMenuItem(tr("editor.tabCloseOthers")) {
                                // L'éditeur se ferme si l'onglet gardé n'est pas l'actif : même garde-fou que la croix.
                                val close = { state.closeOtherTabs(tab) }
                                if (active != null && !isActive) state.requestLeaveHook?.invoke(close) ?: close() else close()
                            },
                        )
                    }) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .graphicsLayer { translationX = if (dragged == tab) dragOffset else 0f }
                                .height(34.dp)
                                .background(if (isActive) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer)
                                .pointerInput(tab) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { dragged = tab; dragOffset = 0f },
                                        onDragEnd = {
                                            val order = state.openTabs
                                            val from = order.indexOf(tab)
                                            if (from >= 0) state.moveTab(tab, dropIndex(order.map { widths[it] ?: 0 }, from, dragOffset))
                                            dragged = null
                                        },
                                        onDragCancel = { dragged = null },
                                    ) { change, amount ->
                                        change.consume()
                                        dragOffset += amount
                                    }
                                }
                                .clickable(enabled = !isActive) {
                                    state.requestLeaveHook?.invoke { state.screen = state.editorScreenFor(tab.repositoryId, tab.path) }
                                        ?: run { state.screen = state.editorScreenFor(tab.repositoryId, tab.path) }
                                }
                                .padding(start = 12.dp),
                        ) {
                            Text(
                                tab.path.substringAfterLast('/'),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 200.dp),
                            )
                            Tip(tr("editor.tabClose")) { Box(
                                Modifier.size(28.dp).clickable {
                                    if (isActive) state.requestLeaveHook?.invoke { state.closeTab(tab) } ?: state.closeTab(tab)
                                    else state.closeTab(tab)
                                },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = tr("editor.tabClose"), modifier = Modifier.size(14.dp))
                            } }
                        }
                    }
                }
            }
        }
        if (showNew && active != null) {
            Tip(tr("editor.tabNew")) { Box(
                Modifier.height(34.dp).size(width = 40.dp, height = 34.dp).clickable {
                    state.requestLeaveHook?.invoke { state.screen = Screen.Browser(active.repositoryId) }
                        ?: run { state.screen = Screen.Browser(active.repositoryId) }
                },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Add, contentDescription = tr("editor.tabNew"), modifier = Modifier.size(18.dp))
            } }
        }
    }
    if (scroll.maxValue in 1 until Int.MAX_VALUE) {
        HorizontalScrollbar(
            rememberScrollbarAdapter(scroll),
            Modifier.align(Alignment.BottomStart).fillMaxWidth(),
            style = LocalScrollbarStyle.current.copy(thickness = 6.dp),
        )
    }
    }
}

/** Position d'arrivée de l'onglet [from] déplacé de [offset] pixels : nombre d'autres onglets dont le milieu précède le sien. */
fun dropIndex(widths: List<Int>, from: Int, offset: Float): Int {
    var x = 0f
    val centers = widths.map { w -> (x + w / 2f).also { x += w } }
    val moved = centers[from] + offset
    return centers.indices.count { it != from && centers[it] < moved }
}
