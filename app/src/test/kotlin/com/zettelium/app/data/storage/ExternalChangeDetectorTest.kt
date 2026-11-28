package com.zettelium.app.data.storage

import org.junit.Assert.assertEquals
import org.junit.Test

class ExternalChangeDetectorTest {
    @Test
    fun `no baseline yet means nothing to compare`() {
        assertEquals(
            ExternalChangeDetector.Action.NONE,
            ExternalChangeDetector.evaluate(diskMtime = 1000L, baselineMtime = 0L, ignoredMtime = null, dirty = true),
        )
    }

    @Test
    fun `file missing on disk means nothing to compare`() {
        assertEquals(
            ExternalChangeDetector.Action.NONE,
            ExternalChangeDetector.evaluate(diskMtime = 0L, baselineMtime = 1000L, ignoredMtime = null, dirty = true),
        )
    }

    @Test
    fun `disk unchanged since baseline means nothing to do`() {
        assertEquals(
            ExternalChangeDetector.Action.NONE,
            ExternalChangeDetector.evaluate(diskMtime = 1000L, baselineMtime = 1000L, ignoredMtime = null, dirty = true),
        )
    }

    @Test
    fun `disk changed without local edits reloads silently`() {
        assertEquals(
            ExternalChangeDetector.Action.SILENT_RELOAD,
            ExternalChangeDetector.evaluate(diskMtime = 2000L, baselineMtime = 1000L, ignoredMtime = null, dirty = false),
        )
    }

    @Test
    fun `disk changed with local edits is a real conflict`() {
        assertEquals(
            ExternalChangeDetector.Action.CONFLICT,
            ExternalChangeDetector.evaluate(diskMtime = 2000L, baselineMtime = 1000L, ignoredMtime = null, dirty = true),
        )
    }

    @Test
    fun `already-dismissed disk mtime does not renotify`() {
        assertEquals(
            ExternalChangeDetector.Action.NONE,
            ExternalChangeDetector.evaluate(diskMtime = 2000L, baselineMtime = 1000L, ignoredMtime = 2000L, dirty = true),
        )
    }

    @Test
    fun `disk changed again after a dismissed conflict re-triggers`() {
        assertEquals(
            ExternalChangeDetector.Action.CONFLICT,
            ExternalChangeDetector.evaluate(diskMtime = 3000L, baselineMtime = 1000L, ignoredMtime = 2000L, dirty = true),
        )
    }
}
