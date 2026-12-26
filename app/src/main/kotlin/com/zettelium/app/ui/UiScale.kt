package com.zettelium.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlin.math.roundToInt

const val UI_SCALE_MIN = 0.8f
const val UI_SCALE_MAX = 3f

/** Grossissement valide, au dixième. */
fun normalizeUiScale(value: Float): Float =
    if (value.isNaN()) 1f else (value.coerceIn(UI_SCALE_MIN, UI_SCALE_MAX) * 10).roundToInt() / 10f

/** Densité de l'écran sans le grossissement : les composants Swing sont placés avec celle-ci. */
val LocalNativeDensity = staticCompositionLocalOf<Density?> { null }

/** Grossit toute l'interface (textes, icônes, marges, dialogues) de [scale]. */
@Composable
fun UiScale(scale: Float, content: @Composable () -> Unit) {
    val native = LocalDensity.current
    CompositionLocalProvider(
        LocalNativeDensity provides native,
        LocalDensity provides Density(native.density * scale, native.fontScale),
        content = content,
    )
}
