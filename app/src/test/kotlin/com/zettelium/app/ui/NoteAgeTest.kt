package com.zettelium.app.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class NoteAgeTest {
    private val day = 86_400_000L
    private val now = 100 * day

    @Test
    fun alphaDecreasesWithAge() {
        assertEquals(1f, NoteAge.alphaFor(now - 1000, now))
        assertEquals(1f, NoteAge.alphaFor(now - 3 * day, now))
        assertEquals(0.65f, NoteAge.alphaFor(now - 20 * day, now))
        assertEquals(0.45f, NoteAge.alphaFor(now - 90 * day, now))
        assertEquals(0.3f, NoteAge.alphaFor(now - 200 * day, now))
    }

    @Test
    fun customThresholdsAndDisabled() {
        val day = 86_400_000L
        val now = 1_000 * day
        val cfg = AgeTintSettings(true, 3, 10, 60)
        assertEquals(1f, NoteAge.alphaFor(now - 2 * day, cfg, now))
        assertEquals(0.65f, NoteAge.alphaFor(now - 10 * day, cfg, now))
        assertEquals(0.45f, NoteAge.alphaFor(now - 40 * day, cfg, now))
        assertEquals(0.3f, NoteAge.alphaFor(now - 90 * day, cfg, now))
        assertEquals(1f, NoteAge.alphaFor(now - 900 * day, AgeTintSettings(false), now))
    }
}
