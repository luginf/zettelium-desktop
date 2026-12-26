package com.zettelium.app.ui

import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.zettelium.app.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Font
import java.awt.event.FocusAdapter
import java.awt.event.FocusEvent
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.BorderFactory
import javax.swing.JMenuItem
import javax.swing.JPopupMenu
import javax.swing.JScrollPane
import javax.swing.JTextPane
import javax.swing.SwingUtilities
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener
import javax.swing.text.DefaultStyledDocument
import javax.swing.text.SimpleAttributeSet
import javax.swing.text.StyleConstants
import javax.swing.text.StyledDocument

/**
 * Éditeur de secours pour les très gros textes : le `BasicTextField` de Compose remet en page
 * TOUT le texte à chaque frappe (environ 100 ms par touche pour 90 000 mots), alors qu'un
 * `JTextPane` ne recalcule que le paragraphe modifié. Le texte reste porté par la valeur Compose
 * (source de vérité) : chaque modification du document est renvoyée tout de suite, et un
 * changement venu de l'application (annuler, mise en forme, rechargement) est appliqué au
 * document par un remplacement minimal, pour ne pas perdre curseur ni défilement.
 * La coloration est posée une fois à l'ouverture, puis refaite ligne par ligne.
 */
data class LargeEditorStyle(
    val textColor: Color,
    val backgroundColor: Color,
    val headingColor: Color,
    val commentColor: Color,
    val markupColor: Color,
    val selectionColor: Color,
    val fontName: String,
    val fontSize: Float,
    val lineSpacing: Float,
    val marginH: Int,
    val marginV: Int,
    val highlight: Boolean,
    val markdown: Boolean,
)

private class LargeEditorState {
    var lastText: String = ""
    var lastSel: TextRange = TextRange(0)
    var applying = false
    var ready = false
    var dirtyFrom = Int.MAX_VALUE
    var dirtyTo = -1
    var restylePending = false
    var shortcutConsumed = false
    @Volatile var keepFocus = true
    var appliedStyle: LargeEditorStyle? = null
}

private fun Color.awt() = java.awt.Color(red, green, blue)

private fun resolveSwingFont(name: String, size: Float): Font {
    val base = when (name) {
        "Sans-serif" -> Font(Font.SANS_SERIF, Font.PLAIN, 12)
        "Serif" -> Font(Font.SERIF, Font.PLAIN, 12)
        "Cursive" -> Font(Font.SERIF, Font.ITALIC, 12)
        "Monospace" -> Font(Font.MONOSPACED, Font.PLAIN, 12)
        else -> {
            val file = if (name.startsWith(CustomFonts.PREFIX)) java.io.File(CustomFonts.dir, name.removePrefix(CustomFonts.PREFIX)) else null
            runCatching {
                Font.createFont(Font.TRUETYPE_FONT, file!!).also {
                    java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(it)
                }
            }.getOrDefault(Font(Font.MONOSPACED, Font.PLAIN, 12))
        }
    }
    return base.deriveFont(size)
}

private class Attrs(private val style: LargeEditorStyle, private val family: String) {
    fun make(color: Color, bold: Boolean = false, scale: Float = 1f) = SimpleAttributeSet().also {
        StyleConstants.setFontFamily(it, family)
        StyleConstants.setFontSize(it, (style.fontSize * scale).toInt())
        StyleConstants.setForeground(it, color.awt())
        StyleConstants.setBold(it, bold)
    }

    val base = make(style.textColor)
    val comment = make(style.commentColor)
    val markup = make(style.markupColor)
    private val headings = HashMap<Int, SimpleAttributeSet>()
    private val headingColor = style.headingColor
    fun heading(level: Int) = headings.getOrPut(level) { make(headingColor, true, headingSizeProportion(level)) }
}

/** Colore [from, to) de [text] : remet le style de base puis pose les spans de cette portion. */
private fun styleRange(doc: StyledDocument, text: String, from: Int, to: Int, attrs: Attrs, markdown: Boolean) {
    if (to <= from) return
    doc.setCharacterAttributes(from, to - from, attrs.base, true)
    for (span in computeSyntaxSpans(text.substring(from, to), markdown)) {
        val a = when (span.kind) {
            SyntaxSpanKind.HEADING -> attrs.heading(span.level)
            SyntaxSpanKind.COMMENT -> attrs.comment
            SyntaxSpanKind.MARKUP -> attrs.markup
        }
        doc.setCharacterAttributes(from + span.start, span.end - span.start, a, false)
    }
}

private fun buildDocument(text: String, style: LargeEditorStyle, family: String): DefaultStyledDocument {
    val doc = DefaultStyledDocument()
    val attrs = Attrs(style, family)
    doc.insertString(0, text, attrs.base)
    val para = SimpleAttributeSet()
    StyleConstants.setLineSpacing(para, (style.lineSpacing - 1f).coerceAtLeast(0f))
    doc.setParagraphAttributes(0, doc.length, para, false)
    if (style.highlight) styleRange(doc, text, 0, text.length, attrs, style.markdown)
    return doc
}

@Composable
fun LargeTextEditor(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    style: LargeEditorStyle,
    modifier: Modifier,
    menuItems: () -> List<ContextMenuItem>,
    onShortcut: (KeyChord) -> Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    focusKey: Any?,
    releaseFocus: Boolean,
    hidden: Boolean,
) {
    val st = remember { LargeEditorState() }
    val valueChange by rememberUpdatedState(onValueChange)
    val menuNow by rememberUpdatedState(menuItems)
    val shortcutNow by rememberUpdatedState(onShortcut)
    val undoNow by rememberUpdatedState(onUndo)
    val redoNow by rememberUpdatedState(onRedo)
    val focusNow by rememberUpdatedState(onFocusChanged)
    val styleNow by rememberUpdatedState(style)
    val pane = remember { JTextPane() }
    val scroll = remember { JScrollPane(pane).apply { border = null; verticalScrollBar.unitIncrement = 24 } }
    val labels = listOf(tr("editor.ctxCut"), tr("editor.ctxCopy"), tr("editor.ctxPaste"), tr("editor.ctxSelectAll"))

    fun emit(text: String, sel: TextRange) {
        if (text == st.lastText && sel == st.lastSel) return
        st.lastText = text
        st.lastSel = sel
        focusNow(true)
        valueChange(TextFieldValue(text, sel))
    }

    fun restyle() {
        st.restylePending = false
        val doc = pane.document as? StyledDocument ?: return
        val s = styleNow
        if (!s.highlight || st.dirtyTo < 0) return
        val text = st.lastText
        if (doc.length != text.length) return
        val from = text.lastIndexOf('\n', (st.dirtyFrom - 1).coerceIn(-1, text.length)).let { if (it < 0) 0 else it + 1 }
        val toRaw = text.indexOf('\n', st.dirtyTo.coerceIn(0, text.length)).let { if (it < 0) text.length else it }
        st.dirtyFrom = Int.MAX_VALUE
        st.dirtyTo = -1
        if (toRaw - from > 100_000) return
        st.applying = true
        try {
            styleRange(doc, text, from, toRaw, Attrs(s, pane.font.family), s.markdown)
        } finally {
            st.applying = false
        }
    }

    fun docChanged(doc: javax.swing.text.Document, offset: Int, length: Int, insert: Boolean) {
        if (st.applying) return
        val text = doc.getText(0, doc.length)
        emit(text, TextRange(if (insert) offset + length else offset))
        st.dirtyFrom = minOf(st.dirtyFrom, offset)
        st.dirtyTo = maxOf(st.dirtyTo, offset + if (insert) length else 0)
        if (!st.restylePending) {
            st.restylePending = true
            SwingUtilities.invokeLater { restyle() }
        }
    }

    val docListener = remember {
        object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent) = docChanged(e.document, e.offset, e.length, true)
            override fun removeUpdate(e: DocumentEvent) = docChanged(e.document, e.offset, e.length, false)
            override fun changedUpdate(e: DocumentEvent) {}
        }
    }

    // Une seule fois : écouteurs, menu contextuel, touches.
    remember {
        pane.addCaretListener {
            if (st.applying || !st.ready) return@addCaretListener
            emit(st.lastText, TextRange(pane.caret.mark, pane.caret.dot))
        }
        // Montage tardif dans la fenêtre (changement d'onglet) : prendre le focus dès que le champ est visible.
        pane.addHierarchyListener { e ->
            if (e.changeFlags and java.awt.event.HierarchyEvent.SHOWING_CHANGED.toLong() != 0L && pane.isShowing && st.keepFocus) {
                SwingUtilities.invokeLater { if (st.keepFocus) pane.requestFocusInWindow() }
            }
        }
        pane.addFocusListener(object : FocusAdapter() {
            override fun focusGained(e: FocusEvent) = focusNow(true)
            override fun focusLost(e: FocusEvent) {
                focusNow(false)
                // Compose reprend parfois le focus AWT après un clic ou la fermeture d'un menu.
                if (st.keepFocus && e.oppositeComponent?.javaClass?.name?.startsWith("org.jetbrains.skiko") == true) {
                    SwingUtilities.invokeLater { if (st.keepFocus) pane.requestFocusInWindow() }
                }
            }
        })
        pane.addKeyListener(object : KeyAdapter() {
            override fun keyPressed(e: KeyEvent) {
                st.shortcutConsumed = false
                val ctrl = e.isControlDown && !e.isAltDown
                if (ctrl && e.keyCode == KeyEvent.VK_Z && !e.isShiftDown) { undoNow(); e.consume(); return }
                if (ctrl && (e.keyCode == KeyEvent.VK_Y || (e.keyCode == KeyEvent.VK_Z && e.isShiftDown))) { redoNow(); e.consume(); return }
                if (e.keyCode in MODIFIERS) return
                val key = androidx.compose.ui.input.key.Key(e.keyCode)
                if (shortcutNow(KeyChord(key.keyCode, e.isControlDown, e.isAltDown, e.isShiftDown))) {
                    st.shortcutConsumed = true
                    e.consume()
                }
            }

            override fun keyTyped(e: KeyEvent) {
                if (st.shortcutConsumed) { e.consume(); st.shortcutConsumed = false }
            }
        })
        pane.addMouseListener(object : MouseAdapter() {
            private fun popup(e: MouseEvent) {
                if (!e.isPopupTrigger) return
                val menu = JPopupMenu().apply { isLightWeightPopupEnabled = false }
                for (item in menuNow()) {
                    menu.add(JMenuItem(item.label).apply { addActionListener { SwingUtilities.invokeLater { item.onClick() } } })
                }
                menu.addSeparator()
                menu.add(JMenuItem(labels[0]).apply { addActionListener { pane.cut() } })
                menu.add(JMenuItem(labels[1]).apply { addActionListener { pane.copy() } })
                menu.add(JMenuItem(labels[2]).apply { addActionListener { pane.paste() } })
                menu.add(JMenuItem(labels[3]).apply { addActionListener { pane.selectAll() } })
                menu.show(pane, e.x, e.y)
            }

            override fun mousePressed(e: MouseEvent) = popup(e)
            override fun mouseReleased(e: MouseEvent) = popup(e)
        })
        true
    }

    fun applyStyle(s: LargeEditorStyle) {
        if (st.appliedStyle == s) return
        st.appliedStyle = s
        pane.font = resolveSwingFont(s.fontName, s.fontSize)
        pane.background = s.backgroundColor.awt()
        pane.foreground = s.textColor.awt()
        pane.caretColor = s.textColor.awt()
        pane.selectionColor = s.selectionColor.awt()
        pane.selectedTextColor = s.textColor.awt()
        pane.border = BorderFactory.createEmptyBorder(s.marginV, s.marginH, s.marginV, s.marginH)
        scroll.viewport.background = s.backgroundColor.awt()
    }
    applyStyle(style)

    // Construction du document coloré hors du fil d'interface, puis remplacement.
    LaunchedEffect(Unit) {
        val initial = value.text
        pane.isEditable = false
        val family = pane.font.family
        val s = styleNow
        val doc = withContext(Dispatchers.Default) { buildDocument(initial, s, family) }
        st.applying = true
        pane.document = doc
        doc.addDocumentListener(docListener)
        st.lastText = initial
        st.applying = false
        pane.isEditable = true
        st.ready = true
        val sel = value.selection
        val len = doc.length
        pane.caret.dot = sel.start.coerceIn(0, len)
        pane.caret.moveDot(sel.end.coerceIn(0, len))
        st.lastSel = TextRange(pane.caret.mark, pane.caret.dot)
        // Centre le curseur dans la vue.
        runCatching {
            val r = pane.modelToView2D(pane.caret.dot)
            val h = scroll.viewport.height
            scroll.viewport.viewPosition = java.awt.Point(0, (r.y - h / 2).toInt().coerceAtLeast(0))
        }
        pane.requestFocusInWindow()
    }

    LaunchedEffect(focusKey) { if (focusKey != null) pane.requestFocusInWindow() }

    // Le champ Compose (barre de recherche) ne reprend pas le focus clavier AWT tout seul.
    LaunchedEffect(releaseFocus) {
        if (!releaseFocus) return@LaunchedEffect
        val window = SwingUtilities.getWindowAncestor(pane) ?: return@LaunchedEffect
        findSkiaLayer(window)?.requestFocusInWindow()
    }

    // Un composant Swing passe au-dessus des menus et dialogues Compose : tant qu'un menu ou une
    // boîte est ouvert, l'éditeur est masqué et remplacé par une copie figée de son affichage.
    st.keepFocus = !releaseFocus && !hidden
    var snapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var removed by remember { mutableStateOf(false) }
    LaunchedEffect(hidden) {
        if (hidden) {
            if (st.ready) snapshot = captureComponent(scroll)
            removed = true
        } else {
            removed = false
        }
    }
    LaunchedEffect(removed) {
        if (!removed && snapshot != null) {
            kotlinx.coroutines.delay(80)
            snapshot = null
            if (!releaseFocus) pane.requestFocusInWindow()
        }
    }

    Box(modifier) {
    // SwingPanel convertit ses pixels avec LocalDensity : sans la densité réelle, l'éditeur serait mal placé.
    if (!removed) CompositionLocalProvider(LocalDensity provides (LocalNativeDensity.current ?: LocalDensity.current)) { SwingPanel(
        modifier = Modifier.fillMaxSize(),
        factory = { scroll },
        update = {
            applyStyle(style)
            if (!st.ready) return@SwingPanel
            val doc = pane.document
            if (value.text != st.lastText) {
                val old = st.lastText
                val new = value.text
                var p = 0
                val max = minOf(old.length, new.length)
                while (p < max && old[p] == new[p]) p++
                var q = 0
                while (q < max - p && old[old.length - 1 - q] == new[new.length - 1 - q]) q++
                st.applying = true
                try {
                    doc.remove(p, old.length - p - q)
                    doc.insertString(p, new.substring(p, new.length - q), null)
                } finally {
                    st.applying = false
                }
                st.lastText = new
                st.dirtyFrom = minOf(st.dirtyFrom, p)
                st.dirtyTo = maxOf(st.dirtyTo, p + (new.length - q - p))
                if (!st.restylePending) {
                    st.restylePending = true
                    SwingUtilities.invokeLater { restyle() }
                }
            }
            val sel = value.selection
            val len = doc.length
            val start = sel.start.coerceIn(0, len)
            val end = sel.end.coerceIn(0, len)
            if (start != pane.caret.mark || end != pane.caret.dot) {
                st.applying = true
                try {
                    pane.caret.dot = start
                    pane.caret.moveDot(end)
                } finally {
                    st.applying = false
                }
                st.lastSel = TextRange(start, end)
            }
        },
    ) }
    snapshot?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
    }
}

private val MODIFIERS = setOf(KeyEvent.VK_SHIFT, KeyEvent.VK_CONTROL, KeyEvent.VK_ALT, KeyEvent.VK_ALT_GRAPH, KeyEvent.VK_META)

private fun findSkiaLayer(c: java.awt.Component): java.awt.Component? {
    if (c is org.jetbrains.skiko.SkiaLayer) return c
    if (c is java.awt.Container) for (child in c.components) findSkiaLayer(child)?.let { return it }
    return null
}

/** Copie de ce qui est affiché à l'écran (X11) ; repli sur la peinture du composant. */
private fun captureComponent(c: java.awt.Component): ImageBitmap? {
    if (c.width <= 0 || c.height <= 0) return null
    return runCatching {
        val loc = c.locationOnScreen
        java.awt.Robot().createScreenCapture(java.awt.Rectangle(loc.x, loc.y, c.width, c.height)).toComposeImageBitmap()
    }.getOrElse {
        runCatching {
            val img = java.awt.image.BufferedImage(c.width, c.height, java.awt.image.BufferedImage.TYPE_INT_ARGB)
            val g = img.createGraphics()
            c.paint(g)
            g.dispose()
            img.toComposeImageBitmap()
        }.getOrNull()
    }
}
