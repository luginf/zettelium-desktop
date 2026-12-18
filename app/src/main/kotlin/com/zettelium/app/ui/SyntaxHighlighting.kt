package com.zettelium.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.em
import com.zettelium.app.parser.CustomSyntax
import com.zettelium.app.parser.Txt2TagsRegexes
import com.zettelium.app.parser.isCommentLine

/**
 * Coloration syntaxique de l'éditeur — port de
 * `../zettelium-android/.../ui/SyntaxHighlighting.kt`. La reconnaissance passe par
 * [Txt2TagsRegexes] — la MÊME banque de regex que `parser/Txt2TagsParser.kt` — pour ne
 * jamais diverger de la syntaxe réellement reconnue par le parseur/l'aperçu, exactement
 * comme côté Android.
 *
 * Mécanisme d'application entièrement différent d'Android (`Editable`/`ForegroundColorSpan`
 * façon `TextView`, sans équivalent Compose Desktop) : ici, [computeSyntaxSpans] reste une
 * fonction PURE (testable en JVM, aucune dépendance Compose/graphique), et
 * [SyntaxHighlightTransformation] l'utilise pour construire un `VisualTransformation` —
 * appliqué à un `TextField`/`BasicTextField` Compose Desktop standard. Un
 * `VisualTransformation` ne fait QUE changer l'apparence du texte affiché (couleurs, poids),
 * jamais son contenu ni sa longueur : [OffsetMapping.Identity] suffit donc (aucun caractère
 * ajouté/retiré), ce qui évite tout risque de désynchronisation curseur/frappe — le piège
 * documenté côté Android (rounds 15/19bis/20, voir CLAUDE.md zettelium-android) venait d'un
 * mécanisme de spans mutables sur un `Editable` recomposé à chaque frappe, une classe de
 * problème qui n'existe pas ici : le texte "source de vérité" (`TextFieldValue.text`,
 * `EditorScreen.content`) n'est JAMAIS modifié par la coloration, seule sa représentation
 * affichée l'est, recalculée à chaque frappe sans état à réconcilier.
 */
enum class SyntaxSpanKind { HEADING, COMMENT, MARKUP }

data class SyntaxSpan(val start: Int, val end: Int, val kind: SyntaxSpanKind, val level: Int = 0)

private val MARKUP_REGEXES = listOf(
    Txt2TagsRegexes.fontBold,
    Txt2TagsRegexes.fontItalic,
    Txt2TagsRegexes.fontUnderline,
    Txt2TagsRegexes.fontStrike,
)

private val MARKDOWN_MARKUP_REGEXES = listOf(
    Txt2TagsRegexes.fontBold,
    Txt2TagsRegexes.markdownItalic,
    Txt2TagsRegexes.fontUnderline,
    Txt2TagsRegexes.markdownStrike,
)

/** Niveau du titre si la ligne est un titre txt2tags (`=`/`+`) ou markdown ATX, sinon `null`. */
private fun headingLevel(line: String, markdown: Boolean): Int? {
    CustomSyntax.active?.let { return it.heading.find(line)?.groupValues?.get(1)?.length }
    Txt2TagsRegexes.title.takeUnless { markdown }?.find(line)?.let { return it.groupValues[1].length }
    Txt2TagsRegexes.numtitle.takeUnless { markdown }?.find(line)?.let { return it.groupValues[1].length }
    Txt2TagsRegexes.markdownHeading.find(line)?.let { return it.groupValues[1].length }
    return null
}

/** Regex de FERMETURE si [line] ouvre un bloc de code (```` ``` ````/`"""`/`'''`), sinon
 *  `null` — même trio de délimiteurs que `Txt2TagsParser`, pour que l'éditeur cesse
 *  d'interpréter le contenu d'un bloc de code exactement là où le parseur bloc le ferait. */
private fun codeBlockCloseFor(line: String): Regex? = when {
    Txt2TagsRegexes.blockVerbOpen.matches(line) -> Txt2TagsRegexes.blockVerbClose
    Txt2TagsRegexes.blockRawOpen.matches(line) -> Txt2TagsRegexes.blockRawClose
    Txt2TagsRegexes.blockTaggedOpen.matches(line) -> Txt2TagsRegexes.blockTaggedClose
    else -> null
}

/**
 * Calcule les spans de coloration ligne par ligne (pas un appel au parseur bloc complet —
 * une passe "regex par ligne" légère, cohérent avec PLAN.md section 2). Un bloc de code en
 * cours (ouverture non encore refermée) porte un état minimal d'une ligne à l'autre — aucune
 * ligne à l'intérieur (ouverture et fermeture comprises) ne reçoit de span : pas
 * d'interprétation markdown/txt2tags à l'intérieur, cohérent avec l'aperçu qui traite déjà
 * tout `CodeBlock` comme du texte opaque.
 */
fun computeSyntaxSpans(text: String, markdown: Boolean = false): List<SyntaxSpan> {
    val spans = mutableListOf<SyntaxSpan>()
    var lineStart = 0
    var codeBlockClose: Regex? = null
    while (lineStart <= text.length) {
        val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
        if (lineEnd > lineStart) {
            val line = text.substring(lineStart, lineEnd)
            if (codeBlockClose != null) {
                if (codeBlockClose!!.matches(line)) codeBlockClose = null
            } else {
                val closesNewBlock = codeBlockCloseFor(line)
                if (closesNewBlock != null) {
                    codeBlockClose = closesNewBlock
                } else if (
                    !Txt2TagsRegexes.oneLineVerb.containsMatchIn(line) &&
                    !Txt2TagsRegexes.oneLineRaw.containsMatchIn(line) &&
                    !Txt2TagsRegexes.oneLineTagged.containsMatchIn(line)
                ) {
                    val isComment = isCommentLine(line, markdown)
                    val level = if (isComment) null else headingLevel(line, markdown)
                    when {
                        isComment -> spans.add(SyntaxSpan(lineStart, lineEnd, SyntaxSpanKind.COMMENT))
                        level != null -> spans.add(SyntaxSpan(lineStart, lineEnd, SyntaxSpanKind.HEADING, level))
                        else -> for (regex in CustomSyntax.active?.markupRegexes ?: if (markdown) MARKDOWN_MARKUP_REGEXES else MARKUP_REGEXES) {
                            for (m in regex.findAll(line)) {
                                val ms = lineStart + m.range.first
                                val me = (lineStart + m.range.last + 1).coerceAtMost(text.length)
                                if (ms < me) spans.add(SyntaxSpan(ms, me, SyntaxSpanKind.MARKUP))
                            }
                        }
                    }
                }
            }
        }
        if (lineEnd >= text.length) break
        lineStart = lineEnd + 1
    }
    return spans
}

private class SpanCache(val text: String, val markdown: Boolean, val custom: CustomSyntax.Compiled?, val spans: List<SyntaxSpan>)
@Volatile private var spanCache: SpanCache? = null

/** [computeSyntaxSpans] mémorisé sur le dernier texte : l'éditeur le demande deux fois par frappe
 *  (coloration + hauteur de ligne), ce qui doublait le coût sur un gros fichier. */
fun cachedSyntaxSpans(text: String, markdown: Boolean = false): List<SyntaxSpan> {
    spanCache?.let { if (it.markdown == markdown && it.custom === CustomSyntax.active && (it.text === text || it.text == text)) return it.spans }
    return computeSyntaxSpans(text, markdown).also { spanCache = SpanCache(text, markdown, CustomSyntax.active, it) }
}

internal fun headingSizeProportion(level: Int) = when (level) {
    1 -> 1.5f
    2 -> 1.35f
    3 -> 1.2f
    4 -> 1.1f
    else -> 1.0f
}

/**
 * Plus grande proportion de titre présente dans [text] (`1f` s'il n'y a aucun titre) — sert à
 * `EditorScreen` pour ne jamais fixer une `lineHeight` de champ de texte plus petite que la
 * plus grande police de titre qu'elle doit contenir (voir doc de [buildHighlightedAnnotatedString]
 * pour le mécanisme de coloration). Un `BasicTextField` Compose Desktop applique une
 * `lineHeight` ABSOLUE et UNIFORME à toutes les lignes du champ, calculée une fois depuis la
 * taille de police de BASE du `TextStyle` — contrairement à un `TextView` Android natif
 * (`RelativeSizeSpan`), qui agrandit sa propre hauteur de ligne à la volée pour chaque ligne
 * selon son plus grand span. Sans ce correctif, une `lineHeight` calculée seulement à partir de
 * `editorFontSize` (ex. `editorLineSpacing = 1.0`, donc `lineHeight == editorFontSize`) est
 * plus PETITE que le rendu réel d'un titre de niveau 1 (`1.5em`, le plus gros) — Skia compresse
 * alors le glyphe surdimensionné dans une boîte de ligne trop courte, un titre de niveau 1
 * (visuellement le plus important) apparaissant de ce fait plus petit/tassé qu'un titre de
 * niveau 3, EXACTEMENT à l'envers de la hiérarchie voulue (bug rapporté par l'utilisateur).
 */
fun maxHeadingSizeProportion(text: String, markdown: Boolean = false): Float =
    cachedSyntaxSpans(text, markdown)
        .filter { it.kind == SyntaxSpanKind.HEADING }
        .maxOfOrNull { headingSizeProportion(it.level) }
        ?: 1f

/** Construit l'`AnnotatedString` affichée à partir de [text] + des spans calculés — utilisé
 *  à la fois par le `VisualTransformation` de l'éditeur et testable indépendamment. */
fun buildHighlightedAnnotatedString(
    text: String,
    headingColor: Color,
    commentColor: Color,
    markupColor: Color,
    markdown: Boolean = false,
    limitToWindow: Boolean = false,
    window: IntRange? = null,
): AnnotatedString = buildAnnotatedString {
    append(text)
    for (span in cachedSyntaxSpans(text, markdown)) {
        val start = span.start.coerceIn(0, text.length)
        val end = span.end.coerceIn(0, text.length)
        if (start >= end) continue
        // Gros fichier : couleurs/marques seulement autour de la zone visible (les titres restent
        // toujours dimensionnés, pour que le défilement ne décale pas le contenu).
        if (limitToWindow && span.kind != SyntaxSpanKind.HEADING && (window == null || end < window.first || start > window.last)) continue
        val style = when (span.kind) {
            SyntaxSpanKind.HEADING -> SpanStyle(
                color = headingColor,
                fontWeight = FontWeight.Bold,
                fontSize = headingSizeProportion(span.level).em,
            )
            SyntaxSpanKind.COMMENT -> SpanStyle(color = commentColor)
            SyntaxSpanKind.MARKUP -> SpanStyle(color = markupColor)
        }
        addStyle(style, start, end)
    }
}

/**
 * `VisualTransformation` de la coloration syntaxique — [OffsetMapping.Identity] car cette
 * transformation ne change jamais la longueur/le contenu du texte affiché, seulement son
 * style (voir doc de fichier).
 */
class SyntaxHighlightTransformation(
    private val headingColor: Color,
    private val commentColor: Color,
    private val markupColor: Color,
    private val markdown: Boolean = false,
    private val limitToWindow: Boolean = false,
    private val window: IntRange? = null,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        TransformedText(
            showTabs(buildHighlightedAnnotatedString(text.text, headingColor, commentColor, markupColor, markdown, limitToWindow, window), commentColor),
            OffsetMapping.Identity,
        )
}

/** Sans coloration : seulement les tabulations rendues visibles. */
class TabsOnlyTransformation(private val color: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        TransformedText(showTabs(text, color), OffsetMapping.Identity)
}

const val TAB_GLYPH = '\u2192'

/** Une tabulation (carré dans la police) devient une flèche, même longueur : les décalages restent identiques. */
fun showTabs(text: AnnotatedString, color: Color): AnnotatedString {
    val raw = text.text
    if ('\t' !in raw) return text
    return buildAnnotatedString {
        append(AnnotatedString(raw.replace('\t', TAB_GLYPH), text.spanStyles, text.paragraphStyles))
        var i = raw.indexOf('\t')
        while (i >= 0) {
            addStyle(SpanStyle(color = color), i, i + 1)
            i = raw.indexOf('\t', i + 1)
        }
    }
}
