package com.zettelium.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.zettelium.app.data.storage.AppConfigState
import com.zettelium.app.i18n.tr
import com.zettelium.app.parser.Attachments
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

/** Renommage demandé : [paths] relatifs au dépôt ; [mode] nul = à choisir ; [bulk] : toujours avec indice. */
data class ImageRenameRequest(val paths: List<String>, val mode: String? = null, val bulk: Boolean = false)

fun chooseImageFile(): File? {
    val chooser = JFileChooser().apply {
        fileFilter = FileNameExtensionFilter("JPG, PNG, GIF", "jpg", "jpeg", "png", "gif")
        isAcceptAllFileFilterUsed = false
    }
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
}

/** Choix du nom (si besoin) puis confirmation de la liste `ancien -> nouveau`. */
@Composable
fun ImageRenameDialog(
    request: ImageRenameRequest,
    plan: (paths: List<String>, mode: String, freeName: String, indexed: Boolean) -> Map<String, String>,
    onConfirm: (Map<String, String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var mode by remember { mutableStateOf(request.mode ?: "note") }
    var freeName by remember { mutableStateOf("") }
    // Une question par image (Oui / Non / Tous) ; « Tous » demande une dernière confirmation.
    // Les noms déjà acceptés ne bougent pas quand on passe une image suivante.
    var candidates by remember { mutableStateOf<List<String>?>(null) }
    var index by remember { mutableStateOf(0) }
    var accepted by remember { mutableStateOf(emptyList<String>()) }
    var all by remember { mutableStateOf(false) }
    var renames by remember { mutableStateOf(emptyMap<String, String>()) }
    fun replan(paths: List<String>) { renames = plan(paths, mode, freeName, request.bulk || mode != "free") }
    fun preview() {
        replan(request.paths)
        val found = renames.keys.toList()
        candidates = found
        if (found.isNotEmpty()) replan(found.take(1))
    }
    fun answer(yes: Boolean) {
        val list = candidates ?: return
        if (yes) accepted = accepted + list[index]
        if (index + 1 < list.size) {
            index++
            replan(accepted + list[index])
        } else if (accepted.isEmpty()) {
            onDismiss()
        } else {
            onConfirm(renames.filterKeys { it in accepted })
        }
    }
    LaunchedEffect(Unit) { if (request.mode != null && request.mode != "free") preview() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("image.renameTitle")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val list = candidates
                if (list != null) {
                    if (list.isEmpty()) {
                        Text(tr("image.renameNone"))
                    } else {
                        if (all) {
                            renames.forEach { (path, new) -> Text("${path.substringAfterLast('/')} → $new", Modifier.padding(vertical = 2.dp)) }
                        } else {
                            val path = list[index]
                            renames[path]?.let { new ->
                                val count = if (list.size > 1) " (${index + 1}/${list.size})" else ""
                                Text(tr("image.askOne", path.substringAfterLast('/'), new) + count)
                            }
                        }
                        Text(tr("image.renameLinks"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                    }
                } else {
                    if (request.mode == null) {
                        listOf("note" to "image.byNote", "id" to "image.byId", "free" to "image.free").forEach { (value, label) ->
                            Row(Modifier.fillMaxWidth().clickable { mode = value }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = mode == value, onClick = null)
                                Text(tr(label), Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                    if (mode == "free") {
                        OutlinedTextField(value = freeName, onValueChange = { freeName = it }, singleLine = true, label = { Text(tr("image.name")) })
                    }
                }
            }
        },
        confirmButton = {
            val list = candidates
            when {
                list == null -> TextButton(enabled = (mode != "free" || freeName.isNotBlank()), onClick = { preview() }) { Text(tr("image.next")) }
                list.isEmpty() -> Unit
                all -> TextButton(onClick = { onConfirm(renames) }) { Text(tr("image.renameConfirm")) }
                else -> Row {
                    TextButton(onClick = { answer(true) }) { Text(tr("image.yes")) }
                    TextButton(onClick = { answer(false) }) { Text(tr("image.no")) }
                    if (list.size > 1) {
                        TextButton(onClick = {
                            all = true
                            replan(accepted + list.drop(index))
                        }) { Text(tr("image.all")) }
                    }
                }
            }
        },
        // Pendant les questions, Échap / Retour ou un clic hors du dialogue annule tout.
        dismissButton = {
            if (candidates.isNullOrEmpty() || all) TextButton(onClick = onDismiss) { Text(tr("image.cancel")) }
        },
    )
}

/**
 * Image plus lourde que la limite : garder, ou réduire au choix sous [maxKb] Ko ou à un grand côté en
 * pixels ([dimensions] connues). `onResize(maxKb, maxSide)` : un seul des deux est > 0.
 */
@Composable
fun ImageTooBigDialog(
    sizeKb: Int,
    maxKb: Int,
    dimensions: Pair<Int, Int>?,
    canResize: Boolean,
    onResize: (maxKb: Int, maxSide: Int) -> Unit,
    onKeep: () -> Unit,
    onDismiss: () -> Unit,
) {
    val longest = dimensions?.let { maxOf(it.first, it.second) } ?: 0
    var byPixels by remember { mutableStateOf(false) }
    var kb by remember { mutableStateOf(maxKb.toString()) }
    var side by remember { mutableStateOf(Attachments.suggestedSide(longest).toString()) }
    val value = (if (byPixels) side else kb).toIntOrNull() ?: 0
    val useful = value > 0 && value < (if (byPixels) longest else sizeKb)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("image.tooBigTitle")) },
        text = {
            Column {
                Text(tr(if (canResize) "image.tooBig" else "image.tooBigGif", sizeKb, maxKb))
                dimensions?.let { (w, h) -> Text(tr("image.dimensions", w, h), Modifier.padding(top = 4.dp)) }
                if (canResize) {
                    @Composable
                    fun limit(pixels: Boolean, label: String, text: String, onText: (String) -> Unit) {
                        Row(Modifier.padding(top = 8.dp).clickable { byPixels = pixels }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = byPixels == pixels, onClick = { byPixels = pixels })
                            OutlinedTextField(
                                value = text,
                                onValueChange = { onText(it.filter(Char::isDigit).take(6)); byPixels = pixels },
                                label = { Text(tr(label)) },
                                singleLine = true,
                                modifier = Modifier.width(260.dp),
                            )
                        }
                    }
                    limit(false, "image.limitKb", kb) { kb = it }
                    if (longest > 0) limit(true, "image.limitPx", side) { side = it }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = onKeep) { Text(tr("image.keep")) }
                if (canResize) {
                    TextButton(enabled = useful, onClick = { if (byPixels) onResize(0, value) else onResize(value, 0) }) { Text(tr("image.resize")) }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("image.cancel")) } },
    )
}

/** Image listée dans le navigateur. */
@Composable
fun ImageViewerDialog(file: File, onDismiss: () -> Unit) {
    val bitmap = remember(file) { runCatching { org.jetbrains.skia.Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap() }.getOrNull() }
    if (bitmap == null) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    ZoomableImageDialog(bitmap, file.name, onDismiss)
}

@Composable
fun ImageSettings(config: AppConfigState, update: ((AppConfigState) -> AppConfigState) -> Unit) {
    var maxKb by remember { mutableStateOf(config.imageMaxKb.toString()) }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = config.listImages, onCheckedChange = { checked -> update { it.copy(listImages = checked) } })
        Text(tr("settings.listImages"))
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = config.editorImagePreview, onCheckedChange = { checked -> update { it.copy(editorImagePreview = checked) } })
        Text(tr("settings.editorImagePreview"))
    }
    @Composable
    fun choice(selected: Boolean, label: String, onClick: () -> Unit) {
        Row(Modifier.clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = onClick)
            Text(tr(label), Modifier.padding(end = 12.dp))
        }
    }
    Text(tr("settings.imageLocation"))
    choice(config.imageLocation != "media", "settings.imageLocationNote") { update { it.copy(imageLocation = "note") } }
    choice(config.imageLocation == "media", "settings.imageLocationMedia") { update { it.copy(imageLocation = "media") } }
    Text(tr("settings.imageNaming"))
    choice(config.imageNaming != "id", "settings.imageNamingOriginal") { update { it.copy(imageNaming = "original") } }
    choice(config.imageNaming == "id", "settings.imageNamingId") { update { it.copy(imageNaming = "id") } }
    OutlinedTextField(
        value = maxKb,
        onValueChange = { value ->
            maxKb = value.filter(Char::isDigit).take(6)
            update { it.copy(imageMaxKb = maxKb.toIntOrNull() ?: 0) }
        },
        label = { Text(tr("settings.imageMaxKb")) },
        singleLine = true,
        modifier = Modifier.width(320.dp),
    )
}
