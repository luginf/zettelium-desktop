package com.zettelium.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.ClickableText
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.zettelium.app.i18n.tr
import com.zettelium.app.parser.BlankLines
import com.zettelium.app.parser.Block
import com.zettelium.app.parser.Bold
import com.zettelium.app.parser.CodeBlock
import com.zettelium.app.parser.Comment
import com.zettelium.app.parser.DefinitionList
import com.zettelium.app.parser.HashTag
import com.zettelium.app.parser.Heading
import com.zettelium.app.parser.HorizontalRule
import com.zettelium.app.parser.Image as T2tImage
import com.zettelium.app.parser.Inline
import com.zettelium.app.parser.Italic
import com.zettelium.app.parser.Link
import com.zettelium.app.parser.ListItem
import com.zettelium.app.parser.ListNode
import com.zettelium.app.parser.Mono
import com.zettelium.app.parser.Paragraph
import com.zettelium.app.parser.RawInline
import com.zettelium.app.parser.Strike
import com.zettelium.app.parser.Table
import com.zettelium.app.parser.TaggedInline
import com.zettelium.app.parser.Text as T2tText
import com.zettelium.app.parser.Txt2TagsChecklist
import com.zettelium.app.parser.Underline
import com.zettelium.app.parser.ZkLink
import java.io.File

/**
 * Rendu preview natif Compose Desktop à partir de l'AST [Block]/[Inline] produit par
 * `parser/Txt2TagsParser.kt` (Phase 3, PLAN.md section 6). Port de
 * `../zettelium-android/.../ui/PreviewScreen.kt`, réécrit en Compose Desktop idiomatique :
 * `Text`/`Column`/`LazyColumn` standard, aucune dépendance Android (`android.net.Uri`,
 * `BitmapFactory`, `Context` remplacés par `java.io.File`/`org.jetbrains.skia.Image`).
 *
 * Images : un chemin relatif est résolu contre [baseDir] (le dossier de la note ouverte,
 * PAS la racine du dépôt — cohérent avec `../..`/`.` dans le texte) via
 * `org.jetbrains.skia.Image.makeFromEncoded` (déjà transitivement disponible via
 * `compose.desktop.currentOs`, aucune nouvelle dépendance). Décodage synchrone dans
 * `remember` (pas de coroutine/`LaunchedEffect`) : une image locale sur disque se décode en
 * quelques millisecondes, contrairement à Android où la même opération passe par
 * `ContentResolver`/SAF (I/O potentiellement plus coûteux, d'où le `withContext(Dispatchers.IO)`
 * de la version Android) — simplification volontaire, cohérente avec `java.io.File` direct
 * étant déjà LE mécanisme de stockage de ce port (PLAN.md décision 4). Échec de décodage
 * (fichier manquant/déplacé/invalide) : espace réservé textuel, comme côté Android.
 *
 * Simplifications assumées restantes (héritées d'Android, voir SKILLS.md) : les liens
 * txt2tags classiques (`[label url]`) sont stylés mais pas cliquables — seuls les liens
 * Zettelkasten `[[cible|zkId]]` le sont ([onOpenZkLink]).
 */
private const val ZK_LINK_TAG = "zk-link"
private const val HASH_TAG_TAG = "hash-tag"

private data class PreviewColors(
    val heading: Color,
    val link: Color,
    val comment: Color,
    val codeBackground: Color,
    val tableBorder: Color,
    val linkTitles: Map<String, String>,
)

/**
 * Palette optionnelle pour l'aperçu, reprise du thème de couleurs actif de l'éditeur
 * (même intention que côté Android : garder l'aperçu visuellement cohérent avec l'édition).
 * `null` = couleurs Material3 par défaut.
 */
data class PreviewTheme(
    val background: Color,
    val text: Color,
    val heading: Color,
    val link: Color,
    val comment: Color,
    val codeBackground: Color,
    val tableBorder: Color,
)

/**
 * Réglages de rendu de l'aperçu (Réglages > Aperçu), port de `PreviewStyle` Android. Les
 * défauts reproduisent le rendu d'origine ([fontFamilyName] vide = police par défaut,
 * [lineSpacing] 1,0 = interligne natif).
 */
data class PreviewStyle(
    val fontFamilyName: String = "",
    val fontSizeSp: Float = 14f,
    val headingScale: Float = 1.0f,
    val lineSpacing: Float = 1.0f,
    val marginHorizontalDp: Float = 16f,
    /** Retrait gauche ajouté aux blocs hors titres. */
    val textIndentDp: Float = 0f,
    /** Espace sous un titre, avant le texte qui suit. */
    val headingSpacingDp: Float = 8f,
)

private val LocalPreviewStyle = staticCompositionLocalOf { PreviewStyle() }
/** Appui maintenu sur un lien Zettelkasten (id) ; nul = seul le clic simple est géré. */
private val LocalZkLinkLongPress = staticCompositionLocalOf<((String) -> Unit)?> { null }

@Composable
fun PreviewContent(
    blocks: List<Block>,
    baseDir: File,
    onOpenZkLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    // Hissé par l'appelant, pas `remember` interne — voir `EditorScreen.navigateToToc`, qui
    // fait défiler jusqu'au bloc `Heading` correspondant à une entrée de TOC choisie.
    listState: LazyListState = rememberLazyListState(),
    theme: PreviewTheme? = null,
    checklistIndices: Map<ListItem, Int> = emptyMap(),
    onToggleChecklistItem: (Int) -> Unit = {},
    // `#tag` cliqué (gap Android round 45 comblé) — `{}` par défaut : les autres appelants de
    // `PreviewContent`/`InlineText` (aucun encore) n'ont pas besoin de le câbler explicitement.
    onOpenTag: (String) -> Unit = {},
    style: PreviewStyle = PreviewStyle(),
    onLongPressZkLink: ((String) -> Unit)? = null,
    // ID Zettelkasten -> titre de la note liée, affiché devant le lien.
    linkTitles: Map<String, String> = emptyMap(),
    // Contenu placé avant le texte, dans la zone qui défile (aide : logo).
    header: (@Composable () -> Unit)? = null,
) {
    val colors = PreviewColors(
        heading = theme?.heading ?: MaterialTheme.colorScheme.primary,
        link = theme?.link ?: MaterialTheme.colorScheme.secondary,
        comment = theme?.comment ?: MaterialTheme.colorScheme.onSurfaceVariant,
        codeBackground = theme?.codeBackground ?: MaterialTheme.colorScheme.surfaceVariant,
        tableBorder = theme?.tableBorder ?: MaterialTheme.colorScheme.outline,
        linkTitles = linkTitles,
    )
    val background = theme?.background ?: MaterialTheme.colorScheme.background
    val contentColor = theme?.text ?: MaterialTheme.colorScheme.onSurface
    val baseFontFamily = remember(style.fontFamilyName) { resolveFontFamily(style.fontFamilyName) }
    CompositionLocalProvider(LocalContentColor provides contentColor, LocalPreviewStyle provides style, LocalZkLinkLongPress provides onLongPressZkLink) {
        ProvideTextStyle(TextStyle(fontSize = style.fontSizeSp.sp, fontFamily = baseFontFamily)) {
            // `SelectionContainer` : sans lui, l'aperçu n'offre ni sélection ni copie de texte.
            SelectionContainer(modifier = modifier) {
                Box(modifier = Modifier.fillMaxSize()) {
LazyColumn(
                    modifier = Modifier.fillMaxSize().background(background),
                    state = listState,
                    contentPadding = PaddingValues(horizontal = style.marginHorizontalDp.dp, vertical = 16.dp),
                ) {
                    if (header != null) item { header() }
                    items(blocks) { block ->
                        if (block is Heading || style.textIndentDp == 0f) {
                            BlockView(block, colors, depth = 0, baseDir, onOpenZkLink, checklistIndices, onToggleChecklistItem, onOpenTag)
                        } else {
                            Box(Modifier.padding(start = style.textIndentDp.dp)) {
                                BlockView(block, colors, depth = 0, baseDir, onOpenZkLink, checklistIndices, onToggleChecklistItem, onOpenTag)
                            }
                        }
                    }
                }
ListScrollbar(listState)
}
            }
        }
    }
}

/** Décode un fichier image local — `null` silencieux si absent/invalide (voir doc de fichier). */
private fun loadImageBitmap(baseDir: File, path: String): ImageBitmap? = runCatching {
    val file = File(baseDir, com.zettelium.app.parser.Attachments.decode(path)).canonicalFile
    if (!file.isFile) return@runCatching null
    org.jetbrains.skia.Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap()
}.getOrNull()

@Composable
private fun PreviewImageView(baseDir: File, path: String, modifier: Modifier = Modifier) {
    val bitmap = remember(baseDir, path) { loadImageBitmap(baseDir, path) }
    bitmap?.let { PreviewBitmap(it, path, modifier) }
}

/** Image de l'aperçu ; un clic l'ouvre en plein écran (zoom). */
@Composable
private fun PreviewBitmap(bitmap: ImageBitmap, path: String, modifier: Modifier = Modifier) {
    var zoomed by remember { mutableStateOf(false) }
    // Taille d'origine au plus : une petite image n'est pas étirée sur toute la largeur.
    val naturalWidth = with(androidx.compose.ui.platform.LocalDensity.current) { bitmap.width.toDp() }
    Image(
        bitmap = bitmap,
        contentDescription = null,
        // Pas `clickable` : le focus pris au clic fait défiler l'aperçu jusqu'à l'image.
        modifier = modifier.widthIn(max = naturalWidth).fillMaxWidth()
            .pointerHoverIcon(androidx.compose.ui.input.pointer.PointerIcon.Hand)
            .pointerInput(Unit) { detectTapGestures(onTap = { zoomed = true }) },
        contentScale = ContentScale.FillWidth,
    )
    if (zoomed) {
        ZoomableImageDialog(bitmap, com.zettelium.app.parser.Attachments.decode(path).substringAfterLast('/')) { zoomed = false }
    }
}

/** `Text` cliquable : suit un lien Zettelkasten si l'utilisateur clique le span annoté
 *  [ZK_LINK_TAG]. Couleur résolue explicitement depuis [LocalContentColor] quand [style]
 *  n'en spécifie pas — `ClickableText` est un composant *foundation*, pas Material3, il
 *  ignore `LocalContentColor` et rend une couleur non spécifiée en noir pur (même piège que
 *  côté Android, round 19bis — corrigé ici dès la première version). */
@Composable
private fun InlineText(
    text: AnnotatedString,
    onOpenZkLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    onOpenTag: (String) -> Unit = {},
) {
    val preview = LocalPreviewStyle.current
    val baseFontFamily = remember(preview.fontFamilyName) { resolveFontFamily(preview.fontFamilyName) }
    val fontSize = if (style.fontSize.isSpecified) style.fontSize else preview.fontSizeSp.sp
    val resolvedStyle = style.copy(
        color = if (style.color.isSpecified) style.color else LocalContentColor.current,
        fontSize = fontSize,
        fontFamily = style.fontFamily ?: baseFontFamily,
        // 1,0 = interligne natif inchangé ; sinon multiplicateur de la hauteur de ligne par défaut (~1,2 x la taille).
        lineHeight = if (preview.lineSpacing == 1.0f) style.lineHeight else fontSize * 1.2f * preview.lineSpacing,
    )
    val onLongPress = LocalZkLinkLongPress.current
    if (onLongPress == null || text.getStringAnnotations(ZK_LINK_TAG, 0, text.length).isEmpty()) {
        ClickableText(
            text = text,
            modifier = modifier,
            style = resolvedStyle,
            onClick = { offset ->
                text.getStringAnnotations(ZK_LINK_TAG, offset, offset).firstOrNull()?.let { onOpenZkLink(it.item) }
                text.getStringAnnotations(HASH_TAG_TAG, offset, offset).firstOrNull()?.let { onOpenTag(it.item) }
            },
        )
        return
    }
    // Comme `ClickableText`, plus le maintien sur un lien (onglet courant / nouvel onglet).
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = text,
        style = resolvedStyle,
        onTextLayout = { layout = it },
        modifier = modifier.pointerInput(text) {
            detectTapGestures(
                onTap = { pos ->
                    val offset = layout?.getOffsetForPosition(pos) ?: return@detectTapGestures
                    text.getStringAnnotations(ZK_LINK_TAG, offset, offset).firstOrNull()?.let { onOpenZkLink(it.item) }
                    text.getStringAnnotations(HASH_TAG_TAG, offset, offset).firstOrNull()?.let { onOpenTag(it.item) }
                },
                onLongPress = { pos ->
                    val offset = layout?.getOffsetForPosition(pos) ?: return@detectTapGestures
                    text.getStringAnnotations(ZK_LINK_TAG, offset, offset).firstOrNull()?.let { onLongPress(it.item) }
                },
            )
        },
    )
}

@Composable
private fun BlockView(
    block: Block,
    colors: PreviewColors,
    depth: Int,
    baseDir: File,
    onOpenZkLink: (String) -> Unit,
    checklistIndices: Map<ListItem, Int>,
    onToggleChecklistItem: (Int) -> Unit,
    onOpenTag: (String) -> Unit = {},
) {
    when (block) {
        is Heading -> InlineText(
            text = buildInlineAnnotatedString(block.inlines, colors),
            onOpenZkLink = onOpenZkLink,
            style = TextStyle(
                fontSize = headingSizeSp(block.level) * (LocalPreviewStyle.current.headingScale * LocalPreviewStyle.current.fontSizeSp / 14f),
                fontWeight = FontWeight.Bold,
                color = colors.heading,
            ),
            modifier = Modifier.padding(top = 8.dp, bottom = LocalPreviewStyle.current.headingSpacingDp.dp),
            onOpenTag = onOpenTag,
        )
        is Paragraph -> {
            val onlyImage = block.inlines.singleOrNull() as? T2tImage
            if (onlyImage != null) {
                val bitmap = remember(baseDir, onlyImage.path) { loadImageBitmap(baseDir, onlyImage.path) }
                if (bitmap != null) {
                    PreviewBitmap(bitmap, onlyImage.path, Modifier.padding(vertical = 4.dp))
                } else {
                    InlineText(buildInlineAnnotatedString(block.inlines, colors), onOpenZkLink, modifier = Modifier.padding(vertical = 4.dp), onOpenTag = onOpenTag)
                }
            } else {
                InlineText(buildInlineAnnotatedString(block.inlines, colors), onOpenZkLink, modifier = Modifier.padding(vertical = 4.dp), onOpenTag = onOpenTag)
            }
        }
        is Comment -> Unit // jamais rendu
        is BlankLines -> {
            val preview = LocalPreviewStyle.current
            Spacer(Modifier.height((preview.fontSizeSp * 1.2f * preview.lineSpacing * block.count).dp))
        }
        is HorizontalRule -> HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        is CodeBlock -> CodeBlockView(block, colors)
        is ListNode -> ListNodeView(block, colors, depth, baseDir, onOpenZkLink, checklistIndices, onToggleChecklistItem, onOpenTag)
        is DefinitionList -> DefinitionListView(block, colors, onOpenZkLink, onOpenTag)
        is Table -> TableView(block, colors, onOpenZkLink, onOpenTag)
    }
}

private fun headingSizeSp(level: Int) = when (level) {
    1 -> 26.sp
    2 -> 22.sp
    3 -> 19.sp
    4 -> 17.sp
    else -> 15.sp
}

/** `first` = coché, `second` = les `inlines` de l'item débarrassés du marqueur `[ ]`/`[x]` —
 *  `null` si [item] n'est pas une case à cocher. Dérivé directement de l'AST, pas du texte
 *  source (contrairement à [Txt2TagsChecklist.toggle], qui a besoin d'une position). */
private fun checkboxOf(list: ListNode, item: ListItem): Pair<Boolean, List<Inline>>? {
    if (list.ordered) return null
    val first = item.inlines.firstOrNull() as? T2tText ?: return null
    val (checked, label) = Txt2TagsChecklist.parseCheckbox(first.text) ?: return null
    val remaining = if (label.isEmpty()) item.inlines.drop(1) else listOf(T2tText(label)) + item.inlines.drop(1)
    return checked to remaining
}

@Composable
private fun ListNodeView(
    list: ListNode,
    colors: PreviewColors,
    depth: Int,
    baseDir: File,
    onOpenZkLink: (String) -> Unit,
    checklistIndices: Map<ListItem, Int>,
    onToggleChecklistItem: (Int) -> Unit,
    onOpenTag: (String) -> Unit = {},
) {
    Column(modifier = Modifier.padding(start = (depth * 16).dp)) {
        list.items.forEachIndexed { index, item ->
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 2.dp)) {
                val checklistIndex = checklistIndices[item]
                val checkbox = checklistIndex?.let { checkboxOf(list, item) }
                if (checkbox != null) {
                    val (checked, labelInlines) = checkbox
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onToggleChecklistItem(checklistIndex) },
                        modifier = Modifier.padding(end = 4.dp).size(24.dp),
                    )
                    Column {
                        InlineText(buildInlineAnnotatedString(labelInlines, colors), onOpenZkLink, onOpenTag = onOpenTag)
                        item.children.forEach { child ->
                            BlockView(child, colors, depth + 1, baseDir, onOpenZkLink, checklistIndices, onToggleChecklistItem, onOpenTag)
                        }
                    }
                } else {
                    val marker = if (list.ordered) "${index + 1}." else "•"
                    Text(marker, modifier = Modifier.padding(end = 8.dp))
                    Column {
                        InlineText(buildInlineAnnotatedString(item.inlines, colors), onOpenZkLink, onOpenTag = onOpenTag)
                        item.children.forEach { child ->
                            BlockView(child, colors, depth + 1, baseDir, onOpenZkLink, checklistIndices, onToggleChecklistItem, onOpenTag)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DefinitionListView(list: DefinitionList, colors: PreviewColors, onOpenZkLink: (String) -> Unit, onOpenTag: (String) -> Unit = {}) {
    Column {
        list.items.forEach { item ->
            InlineText(
                buildInlineAnnotatedString(item.term, colors),
                onOpenZkLink,
                style = TextStyle(fontWeight = FontWeight.Bold),
                onOpenTag = onOpenTag,
            )
            if (item.description.isNotEmpty()) {
                InlineText(
                    buildInlineAnnotatedString(item.description, colors),
                    onOpenZkLink,
                    modifier = Modifier.padding(start = 16.dp),
                    onOpenTag = onOpenTag,
                )
            }
        }
    }
}

@Composable
private fun TableView(table: Table, colors: PreviewColors, onOpenZkLink: (String) -> Unit, onOpenTag: (String) -> Unit = {}) {
    Column(modifier = Modifier.fillMaxWidth().border(1.dp, colors.tableBorder).padding(vertical = 4.dp)) {
        table.rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                row.cells.forEach { cell ->
                    Box(modifier = Modifier.weight(1f).padding(6.dp)) {
                        InlineText(
                            buildInlineAnnotatedString(cell.inlines, colors),
                            onOpenZkLink,
                            style = TextStyle(fontWeight = if (row.isHeader) FontWeight.Bold else FontWeight.Normal),
                            onOpenTag = onOpenTag,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeBlockView(code: CodeBlock, colors: PreviewColors) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.codeBackground)
            .padding(8.dp),
    ) {
        code.lines.forEach { line ->
            Text(line.ifEmpty { " " }, fontFamily = FontFamily.Monospace, fontSize = (13f * LocalPreviewStyle.current.fontSizeSp / 14f).sp)
        }
    }
}

private fun buildInlineAnnotatedString(inlines: List<Inline>, colors: PreviewColors): AnnotatedString =
    buildAnnotatedString { appendInlines(inlines, colors) }

private fun AnnotatedString.Builder.appendInlines(items: List<Inline>, colors: PreviewColors) {
    for (inline in items) {
        when (inline) {
            is T2tText -> append(inline.text)
            is Bold -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                appendInlines(inline.children, colors)
                pop()
            }
            is Italic -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                appendInlines(inline.children, colors)
                pop()
            }
            is Underline -> {
                pushStyle(SpanStyle(textDecoration = TextDecoration.Underline))
                appendInlines(inline.children, colors)
                pop()
            }
            is Strike -> {
                pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                appendInlines(inline.children, colors)
                pop()
            }
            is Mono -> {
                pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = colors.codeBackground))
                append(inline.text)
                pop()
            }
            is RawInline -> append(inline.text)
            is TaggedInline -> append(inline.text)
            is Link -> {
                pushStyle(SpanStyle(color = colors.link, textDecoration = TextDecoration.Underline))
                appendInlines(inline.label, colors)
                pop()
            }
            is ZkLink -> {
                // Pas de "jardin - jardin" : titre omis s'il répète le nom affiché.
                colors.linkTitles[inline.zkId]
                    ?.takeUnless { it.equals(inline.target, true) || it.equals(inline.target.substringBeforeLast('.'), true) }
                    ?.let { append("$it - ") }
                pushStringAnnotation(ZK_LINK_TAG, inline.zkId)
                pushStyle(SpanStyle(color = colors.link, textDecoration = TextDecoration.Underline))
                append(inline.target)
                pop()
                pop()
            }
            is T2tImage -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic, color = colors.comment))
                append(tr("preview.imagePlaceholder", inline.path))
                pop()
            }
            is HashTag -> {
                pushStringAnnotation(HASH_TAG_TAG, inline.name)
                pushStyle(SpanStyle(color = colors.link, textDecoration = TextDecoration.Underline))
                append("#" + inline.name)
                pop()
                pop()
            }
        }
    }
}
