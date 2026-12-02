package com.zettelium.app.ui

import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection

/** Sélection primaire X11 (collage au clic milieu) ; absente sous Windows/macOS. */
internal interface PrimarySelection {
    fun read(): String?
    fun write(text: String)

    companion object {
        /** Remplaçable dans les tests. */
        var current: PrimarySelection = object : PrimarySelection {
            private val clipboard get() = runCatching { Toolkit.getDefaultToolkit().systemSelection }.getOrNull()

            override fun read() = runCatching { clipboard?.getData(DataFlavor.stringFlavor) as? String }.getOrNull()

            override fun write(text: String) {
                runCatching { clipboard?.setContents(StringSelection(text), null) }
            }
        }
    }
}
