package com.zettelium.app.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.LightDefaultContextMenuRepresentation
import androidx.compose.foundation.DarkDefaultContextMenuRepresentation
import androidx.compose.foundation.LocalContextMenuRepresentation
import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Bascule clair/sombre au niveau application (PLAN.md section 5, gap comblé ici) —
 * `Main.kt` utilisait jusqu'ici `MaterialTheme { ... }` toujours clair. Porte
 * `resolveDarkTheme`/`ZetteliumTheme` depuis `zettelium-android/ui/theme/ZetteliumTheme.kt`
 * (même palette de repli ambre/carte à fiches, mêmes valeurs hexadécimales — identité
 * visuelle cohérente entre les ports), sans la variante couleur dynamique Material You
 * (`dynamicDarkColorScheme`/`dynamicLightColorScheme`, spécifique Android 12+, sans
 * équivalent sur un JVM desktop).
 */
/** Palette "Zettelium" (ambre), proposée sous la clé `"material"`. */
val ZETTELIUM_PALETTE = EditorColorScheme(
    background = "#2b1b0e", text = "#ede0d4", selection = "#5a4128",
    heading = "#e0b888", comment = "#a8957d", markup = "#d5c4a8",
    backgroundAlt = "#fff8f0", textAlt = "#201a17", selectionAlt = "#f0dcc4",
    headingAlt = "#8b5e34", commentAlt = "#857462", markupAlt = "#6b5a45",
)

/** Palette choisie ; un thème personnalisé l'emporte sur un thème fourni de même nom. */
fun resolvePalette(name: String, custom: Map<String, EditorColorScheme>): EditorColorScheme =
    custom[name] ?: EDITOR_COLOR_SCHEMES[name] ?: ZETTELIUM_PALETTE

private fun parseColor(hex: String, fallback: String): Color {
    fun rgb(h: String) = h.removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)
    return Color(0xFF000000L or (rgb(hex) ?: rgb(fallback)!!))
}

/** Rapport de contraste WCAG (1 à 21). */
fun contrast(a: Color, b: Color): Float {
    val (low, high) = listOf(a.luminance(), b.luminance()).sorted()
    return (high + 0.05f) / (low + 0.05f)
}

/** [accent] assombri ou éclairci, teinte gardée, jusqu'à être lisible sur [bg]. */
private fun readable(accent: Color, bg: Color): Color {
    val target = if (bg.luminance() < 0.5f) Color.White else Color.Black
    var t = 0f
    var color = accent
    while (contrast(color, bg) < 4.5f && t < 1f) {
        t += 0.05f
        color = lerp(accent, target, t.coerceAtMost(1f))
    }
    return color
}

/** Couleurs de toute l'application déduites d'une palette (variante sombre ou claire). */
fun appColorScheme(palette: EditorColorScheme, dark: Boolean): ColorScheme {
    val base = ZETTELIUM_PALETTE
    fun pick(darkValue: String, lightValue: String, darkBase: String, lightBase: String) =
        if (dark) parseColor(darkValue, darkBase) else parseColor(lightValue, lightBase)
    val bg = pick(palette.background, palette.backgroundAlt, base.background, base.backgroundAlt)
    val text = pick(palette.text, palette.textAlt, base.text, base.textAlt)
    val selection = pick(palette.selection, palette.selectionAlt, base.selection, base.selectionAlt)
    val heading = readable(pick(palette.heading, palette.headingAlt, base.heading, base.headingAlt), bg)
    val comment = pick(palette.comment, palette.commentAlt, base.comment, base.commentAlt)
    val markup = readable(pick(palette.markup, palette.markupAlt, base.markup, base.markupAlt), bg)
    fun tint(amount: Float) = lerp(bg, text, amount)
    // Les commentaires de certaines palettes sont trop pâles pour du texte d'interface.
    val secondaryText = lerp(comment, text, 0.45f)
    // Tous les rôles de surface sont fixés : sinon Material garde ses mauves par défaut.
    return (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = heading, onPrimary = bg,
        primaryContainer = selection, onPrimaryContainer = text,
        inversePrimary = markup,
        secondary = markup, onSecondary = bg,
        secondaryContainer = selection, onSecondaryContainer = text,
        tertiary = markup, onTertiary = bg,
        tertiaryContainer = selection, onTertiaryContainer = text,
        background = bg, onBackground = text,
        surface = bg, onSurface = text,
        surfaceVariant = tint(0.10f), onSurfaceVariant = secondaryText,
        surfaceTint = heading,
        inverseSurface = text, inverseOnSurface = bg,
        outline = comment, outlineVariant = tint(0.20f),
        surfaceBright = tint(0.14f), surfaceDim = bg,
        surfaceContainerLowest = bg, surfaceContainerLow = tint(0.04f),
        surfaceContainer = tint(0.07f), surfaceContainerHigh = tint(0.10f),
        surfaceContainerHighest = tint(0.13f),
    )
}

/**
 * Résolution pure (testable en JVM) de [themeMode] ("system"/"light"/"dark",
 * `AppConfigState.themeMode`) en un booléen sombre/clair effectif, sachant si le SYSTÈME
 * d'exploitation est en thème sombre ([systemIsDark], lu par l'appelant composable via
 * `isSystemInDarkTheme()` — non lisible ici, cette fonction n'est pas elle-même
 * `@Composable`). Toute valeur non reconnue retombe sur "system", jamais une exception —
 * cohérent avec `Strings.tr` (clé/valeur inconnue -> repli visible, pas de crash).
 */
fun resolveDarkThemeFor(themeMode: String, systemIsDark: Boolean): Boolean = when (themeMode) {
    "light" -> false
    "dark" -> true
    else -> systemIsDark
}

/** Enrobage `@Composable` de [resolveDarkThemeFor] — partagé entre [ZetteliumTheme] (couleurs
 *  Material3 de l'appli) et `EditorScreen`/`PreviewScreen` (choix de la variante sombre/claire
 *  d'un [EditorColorScheme]), pour ne pas dupliquer le `when` à deux endroits — même principe
 *  que `resolveDarkTheme` côté Android. */
@Composable
fun resolveDarkTheme(themeMode: String): Boolean = resolveDarkThemeFor(themeMode, isSystemInDarkTheme())

/**
 * Thème Material3 de l'appli — respecte [themeMode] (système/clair/sombre,
 * `AppConfigState.themeMode`, réglable dans `SettingsScreen`). Remplace le
 * `MaterialTheme { ... }` par défaut de `Main.kt` (toujours clair avant ce round).
 */
@Composable
fun ZetteliumTheme(themeMode: String, palette: EditorColorScheme = ZETTELIUM_PALETTE, content: @Composable () -> Unit) {
    val dark = resolveDarkTheme(themeMode)
    val colorScheme = appColorScheme(palette, dark)
    MaterialTheme(colorScheme = colorScheme) {
        // Le style par défaut des ascenseurs (noir à 12 %) est presque invisible, et nul en sombre.
        val scrollbar = LocalScrollbarStyle.current.copy(
            thickness = 10.dp,
            unhoverColor = colorScheme.onSurface.copy(alpha = 0.35f),
            hoverColor = colorScheme.onSurface.copy(alpha = 0.6f),
        )
        CompositionLocalProvider(
            LocalScrollbarStyle provides scrollbar,
            LocalContextMenuRepresentation provides if (dark) DarkDefaultContextMenuRepresentation else LightDefaultContextMenuRepresentation,
        ) {
            // Sans Surface, le fond de la fenêtre reste blanc et le texte noir, quel que soit le thème.
            Surface(Modifier.fillMaxSize(), color = colorScheme.background, contentColor = colorScheme.onBackground, content = content)
        }
    }
}
