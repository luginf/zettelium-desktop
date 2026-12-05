package com.zettelium.app.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.zettelium.app.i18n.tr
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ImageTooBigDialogTest {
    @get:Rule val rule = createComposeRule()

    @Test(timeout = 30_000)
    fun `limit chosen in KB or in pixels`() {
        var result: Pair<Int, Int>? = null
        rule.setContent {
            ImageTooBigDialog(3000, 500, 4000 to 3000, canResize = true, onResize = { kb, side -> result = kb to side }, onKeep = {}, onDismiss = {})
        }
        val resize = rule.onNodeWithText(tr("image.resize"))
        resize.performClick()
        assertEquals(500 to 0, result)
        rule.onNodeWithText("1600").performTextReplacement("4000")
        resize.assertIsNotEnabled()
        rule.onNodeWithText("4000", substring = false).performTextReplacement("1200")
        resize.assertIsEnabled().performClick()
        assertEquals(0 to 1200, result)
        assertEquals(1, rule.onAllNodesWithText(tr("image.dimensions", 4000, 3000)).fetchSemanticsNodes().size)
    }
}
