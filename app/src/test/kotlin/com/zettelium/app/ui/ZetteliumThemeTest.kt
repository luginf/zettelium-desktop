package com.zettelium.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ZetteliumThemeTest {
    @Test
    fun `system mode follows the system flag`() {
        assertEquals(true, resolveDarkThemeFor("system", systemIsDark = true))
        assertEquals(false, resolveDarkThemeFor("system", systemIsDark = false))
    }

    @Test
    fun `light mode is always light regardless of system`() {
        assertEquals(false, resolveDarkThemeFor("light", systemIsDark = true))
        assertEquals(false, resolveDarkThemeFor("light", systemIsDark = false))
    }

    @Test
    fun `dark mode is always dark regardless of system`() {
        assertEquals(true, resolveDarkThemeFor("dark", systemIsDark = false))
        assertEquals(true, resolveDarkThemeFor("dark", systemIsDark = true))
    }

    @Test
    fun `unknown value falls back to system rather than crashing`() {
        assertEquals(true, resolveDarkThemeFor("bogus", systemIsDark = true))
        assertEquals(false, resolveDarkThemeFor("bogus", systemIsDark = false))
    }
}
