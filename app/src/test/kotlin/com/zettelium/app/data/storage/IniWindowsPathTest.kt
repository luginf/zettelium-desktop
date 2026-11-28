package com.zettelium.app.data.storage

import kotlin.test.Test
import kotlin.test.assertEquals

class IniWindowsPathTest {
    @Test
    fun backslashPathsSurviveRoundTrip() {
        val values = mapOf("a" to "C:\\Users\\a\\notes", "b" to "\\\\nas\\new", "c" to "l1\nl2\\", "d" to "x\\n")
        assertEquals(values, IniConfigStore.parse(IniConfigStore.write(values)))
    }
}
