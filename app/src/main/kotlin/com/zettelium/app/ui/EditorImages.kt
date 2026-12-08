package com.zettelium.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.zettelium.app.parser.Attachments
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

// Images affichées dans l'éditeur sous une ligne réduite à un lien d'image (réglage
// `editor_image_preview`). Le texte n'est pas modifié : le `\n` qui suit la ligne devient un
// paragraphe à part, haut comme l'image, et l'image est dessinée dans cet espace, par-dessus le champ.
// Une ligne d'image en toute fin de note (sans `\n`) n'a pas d'aperçu.

/** Image d'une ligne, à la taille affichée. */
class EditorImage(val line: Attachments.ImageLine, val bitmap: ImageBitmap, val widthPx: Int, val heightPx: Int)

private val GAP = 4.dp
private val MAX_HEIGHT = 240.dp

/** Image du dépôt désignée par [path] depuis la note de [noteFolder] ; `null` si absente ou illisible. */
fun loadRepoImage(root: File, noteFolder: String, path: String): ImageBitmap? = runCatching {
    val file = File(root, Attachments.resolve(noteFolder, path) ?: return null)
    if (!file.isFile) return null
    org.jetbrains.skia.Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap()
}.getOrNull()

/** Images des lignes de [text], chargées hors du fil principal ; une image absente ne prend pas de place. */
@Composable
fun rememberEditorImages(enabled: Boolean, text: String, root: File, noteFolder: String, maxWidthPx: Int): List<EditorImage> {
    val lines = remember(enabled, text) { if (enabled) Attachments.imageLines(text) else emptyList() }
    val paths = remember(lines) { lines.map { it.path }.distinct() }
    val cache = remember(root, noteFolder) { mutableStateMapOf<String, ImageBitmap>() }
    LaunchedEffect(paths) {
        for (path in paths) {
            if (path !in cache) withContext(Dispatchers.IO) { loadRepoImage(root, noteFolder, path) }?.let { cache[path] = it }
        }
    }
    if (maxWidthPx <= 0) return emptyList()
    val maxHeightPx = with(LocalDensity.current) { MAX_HEIGHT.roundToPx() }
    return lines.mapNotNull { line ->
        val bitmap = cache[line.path] ?: return@mapNotNull null
        val scale = minOf(1f, maxWidthPx.toFloat() / bitmap.width, maxHeightPx.toFloat() / bitmap.height)
        EditorImage(line, bitmap, (bitmap.width * scale).roundToInt().coerceAtLeast(1), (bitmap.height * scale).roundToInt().coerceAtLeast(1))
    }
}

/** Hauteur de la ligne vide réservée sous la ligne de [image] : l'image et ses marges. */
fun editorImageLineHeight(image: EditorImage, density: Density): TextUnit =
    // Le paragraphe d'un seul `\n` donne deux lignes vides : chacune prend la moitié.
    with(density) { ((image.heightPx + 2 * GAP.toPx()) / 2).toSp() }

/** Coloration de [base], plus l'espace réservé sous chaque ligne d'image. */
class EditorImageTransformation(
    private val base: VisualTransformation,
    private val spaces: List<Pair<Attachments.ImageLine, TextUnit>>,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val shown = base.filter(text)
        val styled = buildAnnotatedString {
            append(shown.text)
            for ((line, height) in spaces) {
                if (line.end >= text.length) continue
                addStyle(
                    ParagraphStyle(lineHeight = height, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Top, LineHeightStyle.Trim.None)),
                    line.end,
                    line.end + 1,
                )
            }
        }
        return TransformedText(styled, shown.offsetMapping)
    }
}

/** Images posées dans l'espace réservé sous leur ligne ; un clic ouvre [onOpen]. */
@Composable
fun EditorImagesOverlay(images: List<EditorImage>, layout: TextLayoutResult?, textLength: Int, onOpen: (EditorImage) -> Unit) {
    if (layout == null || layout.layoutInput.text.length != textLength) return
    // Le layout doit déjà porter l'espace réservé : juste après le chargement d'une image, il ne l'a pas encore.
    if (layout.layoutInput.text.paragraphStyles.size != images.count { it.line.end < textLength }) return
    val density = LocalDensity.current
    val gapPx = with(density) { GAP.roundToPx() }
    for (image in images) {
        if (image.line.end > textLength) continue
        if (image.line.end >= textLength) continue
        val top = layout.getLineBottom(layout.getLineForOffset(image.line.start)).roundToInt() + gapPx
        Image(
            bitmap = image.bitmap,
            contentDescription = image.line.path,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
                .offset { IntOffset(0, top) }
                .size(with(density) { image.widthPx.toDp() }, with(density) { image.heightPx.toDp() })
                .pointerHoverIcon(PointerIcon.Hand)
                .pointerInput(image.line.path) { detectTapGestures(onTap = { onOpen(image) }) },
        )
    }
}
