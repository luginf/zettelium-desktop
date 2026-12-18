package com.zettelium.app.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class NoteAgeTest {
    private val day = 86_400_000L
    private val now = 100 * day

    @Test
    fun alphaDecreasesWithAge() {
        assertEquals(1f, NoteAge.alphaFor(now - 1000, now))
        assertEquals(0.8f, NoteAge.alphaFor(now - 3 * day, now))
        assertEquals(0.65f, NoteAge.alphaFor(now - 20 * day, now))
        assertEquals(0.5f, NoteAge.alphaFor(now - 90 * day, now))
    }
}
