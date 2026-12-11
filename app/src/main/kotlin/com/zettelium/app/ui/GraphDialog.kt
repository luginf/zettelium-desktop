package com.zettelium.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.data.Repository
import com.zettelium.app.graph.GraphLayout
import com.zettelium.app.graph.LinkRef
import com.zettelium.app.graph.NoteGraph
import com.zettelium.app.graph.NoteRef
import com.zettelium.app.i18n.tr
import com.zettelium.app.data.storage.FileRepositoryAccess
import com.zettelium.app.parser.ZettelkastenLinks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot

private enum class GraphMode { GRAPH, TREE }

/**
 * Graphe local des liens `[[cible|id]]` autour d'une note (port de `GraphScreen.kt`
 * d'Android) : graphe (glisser = déplacer, molette = zoom, clic = ouvrir, double-clic ou
 * appui long = recentrer) ou arbre indenté, voisins à 1-3 liens.
 */
@Composable
fun GraphDialog(
    state: ZetteliumAppState,
    repo: Repository,
    centerPath: String,
    onOpenNote: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var graph by remember { mutableStateOf<NoteGraph?>(null) }
    LaunchedEffect(repo.id) {
        state.ensureIndexedAsync(repo)
        graph = withContext(Dispatchers.IO) {
            val root = File(repo.rootPath)
            val notes = state.indexer.entries(repo.id)
            val links = notes.flatMap { n ->
                val text = runCatching { FileRepositoryAccess.readNote(File(root, n.path)) }.getOrDefault("")
                ZettelkastenLinks.findLinks(text).map { LinkRef(n.path, it.zkId) }
            }
            NoteGraph.build(notes.map { NoteRef(it.path, it.fileName, it.title, it.zkId) }, links)
        }
    }
    var center by remember { mutableStateOf(centerPath) }
    var depth by remember { mutableIntStateOf(2) }
    var mode by remember { mutableStateOf(GraphMode.GRAPH) }

    Dialog(onDismissRequest = onDismiss) {
        Card(Modifier.fillMaxWidth().height(560.dp)) {
            Column(Modifier.fillMaxSize().padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("graph.title"), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onDismiss) { Text(tr("backlinks.close")) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(mode == GraphMode.GRAPH, { mode = GraphMode.GRAPH }, { Text(tr("graph.modeGraph")) })
                    FilterChip(mode == GraphMode.TREE, { mode = GraphMode.TREE }, { Text(tr("graph.modeTree")) })
                    Text(tr("graph.depth"), Modifier.padding(start = 12.dp))
                    for (d in 1..3) FilterChip(depth == d, { depth = d }, { Text("$d") })
                }
                val g = graph
                when {
                    g == null -> Unit
                    !g.contains(center) -> Text(tr("graph.unindexed"), Modifier.padding(16.dp))
                    else -> {
                        val sub = remember(g, center, depth) { g.neighborhood(center, depth) }
                        if (sub.nodes.size <= 1) {
                            Text(tr("graph.noLinks"), Modifier.padding(16.dp))
                        } else if (mode == GraphMode.GRAPH) {
                            GraphCanvas(
                                sub, center,
                                onOpen = { key -> sub.nodes[key]?.takeIf { !it.isGhost }?.let { onOpenNote(it.key) } },
                                onRecenter = { key -> if (sub.nodes[key]?.isGhost == false) center = key },
                            )
                        } else {
                            val rows = remember(sub, center, depth) { sub.tree(center, depth) }
                            LazyColumn(Modifier.fillMaxSize()) {
                                items(rows, key = { it.node.key }) { row ->
                                    val n = row.node
                                    Text(
                                        text = (if (row.depth > 0) "└ " else "") + n.title,
                                        fontStyle = if (n.isGhost) FontStyle.Italic else FontStyle.Normal,
                                        color = if (n.isGhost) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                            .clickable(enabled = !n.isGhost) { onOpenNote(n.key) }
                                            .padding(start = (8 + row.depth * 20).dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun GraphCanvas(graph: NoteGraph, center: String, onOpen: (String) -> Unit, onRecenter: (String) -> Unit) {
    // Centre en premier : GraphLayout le fixe à l'origine.
    val keys = remember(graph, center) { listOf(center) + graph.nodes.keys.filter { it != center } }
    var positions by remember(graph, center) { mutableStateOf<FloatArray?>(null) }
    LaunchedEffect(graph, center) {
        positions = withContext(Dispatchers.Default) {
            val index = keys.withIndex().associate { it.value to it.index }
            val edges = graph.edges.mapNotNull { e ->
                val a = index[e.from]; val b = index[e.to]
                if (a != null && b != null) a to b else null
            }
            GraphLayout.layout(keys.size, edges)
        }
    }
    val unit = 120f
    val nodeR = 9f
    var scale by remember(center, positions) { mutableFloatStateOf(1f) }
    var pan by remember(center, positions) { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    // Cadrage initial : tout le sous-graphe visible dès l'ouverture.
    LaunchedEffect(positions, size) {
        val p = positions ?: return@LaunchedEffect
        if (size == IntSize.Zero) return@LaunchedEffect
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        for (i in keys.indices) {
            minX = minOf(minX, p[2 * i]); maxX = maxOf(maxX, p[2 * i])
            minY = minOf(minY, p[2 * i + 1]); maxY = maxOf(maxY, p[2 * i + 1])
        }
        val bw = ((maxX - minX) * unit).coerceAtLeast(1f); val bh = ((maxY - minY) * unit).coerceAtLeast(1f)
        scale = minOf(1.5f, maxOf(0.3f, minOf((size.width - 140f) / bw, (size.height - 100f) / bh)))
        pan = Offset(-((minX + maxX) / 2) * unit * scale, -((minY + maxY) / 2) * unit * scale)
    }
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val labelStyle = remember(colors.onSurface) { TextStyle(color = colors.onSurface, fontSize = 12.sp) }

    fun nodeAt(i: Int, p: FloatArray): Offset = Offset(size.width / 2f, size.height / 2f) + pan + Offset(p[2 * i], p[2 * i + 1]) * (unit * scale)
    fun hit(at: Offset): String? {
        val p = positions ?: return null
        var best: String? = null; var bestD = nodeR * 2.2f
        for ((i, k) in keys.withIndex()) {
            val c = nodeAt(i, p)
            val d = hypot(c.x - at.x, c.y - at.y)
            if (d < bestD) { bestD = d; best = k }
        }
        return best
    }

    Canvas(
        Modifier.fillMaxSize()
            .pointerInput(positions) { detectDragGestures { _, drag -> pan += drag } }
            .pointerInput(positions) {
                detectTapGestures(
                    onTap = { hit(it)?.let(onOpen) },
                    onDoubleTap = { hit(it)?.let(onRecenter) },
                    onLongPress = { hit(it)?.let(onRecenter) },
                )
            }
            .onPointerEvent(PointerEventType.Scroll) { event ->
                val ch = event.changes.firstOrNull() ?: return@onPointerEvent
                val dy = ch.scrollDelta.y
                val ns = (scale * if (dy < 0) 1.15f else 1f / 1.15f).coerceIn(0.3f, 4f)
                val c = Offset(size.width / 2f, size.height / 2f)
                // Garde le point sous le curseur fixe pendant le zoom.
                pan = (ch.position - c) - ((ch.position - c) - pan) * (ns / scale)
                scale = ns
            },
    ) {
        size = IntSize(this.size.width.toInt(), this.size.height.toInt())
        val p = positions ?: return@Canvas
        val index = keys.withIndex().associate { it.value to it.index }
        for (e in graph.edges) {
            val a = index[e.from] ?: continue; val b = index[e.to] ?: continue
            val pa = nodeAt(a, p); val pb = nodeAt(b, p)
            drawLine(colors.outline, pa, pb, strokeWidth = 1.5f)
            val len = hypot(pb.x - pa.x, pb.y - pa.y).coerceAtLeast(1f)
            val ux = (pb.x - pa.x) / len; val uy = (pb.y - pa.y) / len
            val tip = Offset(pb.x - ux * nodeR, pb.y - uy * nodeR)
            drawLine(colors.outline, tip, Offset(tip.x - ux * 9f + uy * 5f, tip.y - uy * 9f - ux * 5f), strokeWidth = 1.5f)
            drawLine(colors.outline, tip, Offset(tip.x - ux * 9f - uy * 5f, tip.y - uy * 9f + ux * 5f), strokeWidth = 1.5f)
        }
        for ((i, k) in keys.withIndex()) {
            val node = graph.nodes.getValue(k)
            val c = nodeAt(i, p)
            val r = if (i == 0) nodeR * 1.5f else nodeR
            if (node.isGhost) {
                drawCircle(colors.error, r, c, style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))))
            } else {
                drawCircle(if (i == 0) colors.primary else colors.secondary, r, c)
            }
            val label = node.title.let { if (it.length > 22) it.take(21) + "…" else it }
            val layoutResult = measurer.measure(label, labelStyle)
            drawText(layoutResult, topLeft = Offset(c.x - layoutResult.size.width / 2f, c.y + r + 4f))
        }
    }
}
