package com.zettelium.app.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Vérifie le mécanisme `ResourceBundle` lui-même (chargement, bascule de langue,
 * substitution de gabarits `%1$d`, repli sur la clé pour une clé absente) — pas
 * dépendant de Compose, donc testable en JVM pur malgré l'état `mutableStateOf`
 * sous-jacent (un `Test` JUnit n'a pas de contexte de composition, mais lire/écrire un
 * `MutableState` en dehors de la composition fonctionne comme une variable normale).
 */
class StringsTest {

    @Test
    fun `tr resolves French by default when requested explicitly`() {
        Strings.setLanguage("fr")
        assertEquals("Réglages", tr("settings.title"))
    }

    @Test
    fun `tr resolves English when requested`() {
        Strings.setLanguage("en")
        assertEquals("Settings", tr("settings.title"))
        Strings.setLanguage("fr")
    }

    @Test
    fun `tr substitutes template arguments`() {
        Strings.setLanguage("en")
        assertEquals("3/7", tr("editor.searchCount", 3, 7))
        Strings.setLanguage("fr")
    }

    @Test
    fun `tr falls back to the key itself when missing from the bundle`() {
        Strings.setLanguage("fr")
        assertEquals("does.not.exist", tr("does.not.exist"))
    }

    @Test
    fun `fr and en bundles differ for the same key`() {
        Strings.setLanguage("fr")
        val fr = tr("browser.back")
        Strings.setLanguage("en")
        val en = tr("browser.back")
        Strings.setLanguage("fr")
        assertNotEquals(fr, en)
    }
}
