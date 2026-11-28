package com.zettelium.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zettelium.app.i18n.tr
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Sélecteur de couleur (roue teinte/saturation + barre de teinte + champ hexa) — port
 * (round "inventaire d'UI comparable", demande explicite de l'utilisateur) d'Android
 * `ColorPickerDialog.kt`, pour les couleurs de thèmes d'éditeur personnalisés
 * (`EditorThemesScreen.kt`). PAS le même fichier/composable que
 * `ColorPickerDialog.kt` de ce projet (`RepositoryColorPickerDialog`, palette fixe pour la
 * couleur d'identification d'un dépôt) — d'où le nom de fichier distinct.
 *
 * `android.graphics.Color.colorToHSV`/`HSVToColor` (utilisés côté Android) n'existent pas
 * sur JVM desktop — conversion RGB<->HSV réimplémentée ici en Kotlin pur (formules
 * standard), tout le reste (Canvas/pointerInput/gestes) est déjà de l'`androidx.compose
 * .foundation` portable tel quel entre Android et Compose Desktop.
 */

private fun pickerParseHex(hex: String): Color {
    val s = hex.trim().removePrefix("#")
    return try {
        if (s.length == 6) Color(0xFF000000.toInt() or s.toInt(16)) else Color.Gray
    } catch (_: Exception) { Color.Gray }
}

private fun pickerColorToHex(color: Color): String =
    "%02x%02x%02x".format(
        (color.red * 255).roundToInt().coerceIn(0, 255),
        (color.green * 255).roundToInt().coerceIn(0, 255),
        (color.blue * 255).roundToInt().coerceIn(0, 255),
    )

private fun rgbToHsv(r: Float, g: Float, b: Float): FloatArray {
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val h = when {
        delta == 0f -> 0f
        max == r -> 60f * (((g - b) / delta).mod(6f))
        max == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    val s = if (max == 0f) 0f else delta / max
    return floatArrayOf(h, s, max)
}

private fun hsvToColor(h: Float, s: Float, v: Float): Color {
    val hc = h.coerceIn(0f, 360f)
    val sc = s.coerceIn(0f, 1f)
    val vc = v.coerceIn(0f, 1f)
    val c = vc * sc
    val x = c * (1 - abs((hc / 60f).mod(2f) - 1))
    val m = vc - c
    val (r1, g1, b1) = when {
        hc < 60f -> Triple(c, x, 0f)
        hc < 120f -> Triple(x, c, 0f)
        hc < 180f -> Triple(0f, c, x)
        hc < 240f -> Triple(0f, x, c)
        hc < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(r1 + m, g1 + m, b1 + m)
}

private fun Color.toHSV(): FloatArray = rgbToHsv(red, green, blue)

@Composable
fun ColorPickerDialog(
    initialHex: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val initColor = remember(initialHex) { pickerParseHex(initialHex) }
    val initHSV = remember(initColor) { initColor.toHSV() }

    var hue by remember { mutableFloatStateOf(initHSV[0]) }
    var sat by remember { mutableFloatStateOf(initHSV[1]) }
    var bri by remember { mutableFloatStateOf(initHSV[2]) }
    var hexField by remember { mutableStateOf(pickerColorToHex(initColor)) }

    fun updateFromPicker(h: Float, s: Float, b: Float) {
        hue = h; sat = s; bri = b
        hexField = pickerColorToHex(hsvToColor(h, s, b))
    }

    val currentColor = remember(hue, sat, bri) { hsvToColor(hue, sat, bri) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm("#$hexField") }) { Text(tr("common.ok")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("editor.cancel")) }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SVPanel(hue = hue, sat = sat, bri = bri) { s, b -> updateFromPicker(hue, s, b) }
                HueBar(hue = hue) { h -> updateFromPicker(h, sat, bri) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .background(currentColor)
                            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    )
                    OutlinedTextField(
                        value = hexField,
                        onValueChange = { v ->
                            val f = v.filter { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
                                .take(6).lowercase()
                            hexField = f
                            if (f.length == 6) {
                                try {
                                    val c = Color(0xFF000000.toInt() or f.toInt(16))
                                    val hsv = c.toHSV()
                                    hue = hsv[0]; sat = hsv[1]; bri = hsv[2]
                                } catch (_: Exception) {
                                }
                            }
                        },
                        prefix = { Text("#") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        isError = hexField.length != 6,
                    )
                }
            }
        },
    )
}

@Composable
private fun SVPanel(hue: Float, sat: Float, bri: Float, onChange: (Float, Float) -> Unit) {
    val baseColor = remember(hue) { hsvToColor(hue, 1f, 1f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(4.dp)),
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        onChange(
                            (change.position.x / w).coerceIn(0f, 1f),
                            (1f - change.position.y / h).coerceIn(0f, 1f),
                        )
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        onChange(
                            (pos.x / w).coerceIn(0f, 1f),
                            (1f - pos.y / h).coerceIn(0f, 1f),
                        )
                    }
                },
        ) {
            drawRect(brush = Brush.horizontalGradient(listOf(Color.White, baseColor)))
            drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))

            val cx = sat * size.width
            val cy = (1f - bri) * size.height
            drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(cx, cy), style = Stroke(2.dp.toPx()))
            drawCircle(Color.Black, radius = 7.5f.dp.toPx(), center = Offset(cx, cy), style = Stroke(1.dp.toPx()))
        }
    }
}

@Composable
private fun HueBar(hue: Float, onChange: (Float) -> Unit) {
    val colors = remember { (0..12).map { hsvToColor(it * 30f, 1f, 1f) } }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .clip(RoundedCornerShape(4.dp)),
    ) {
        val w = constraints.maxWidth.toFloat()

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        onChange((change.position.x / w).coerceIn(0f, 1f) * 360f)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        onChange((pos.x / w).coerceIn(0f, 1f) * 360f)
                    }
                },
        ) {
            drawRect(brush = Brush.horizontalGradient(colors))
            val x = (hue / 360f) * size.width
            drawRect(
                color = Color.White,
                topLeft = Offset(x - 2.dp.toPx(), 0f),
                size = Size(4.dp.toPx(), size.height),
            )
            drawRect(
                color = Color(0x80000000),
                topLeft = Offset(x - 2.dp.toPx(), 0f),
                size = Size(4.dp.toPx(), size.height),
                style = Stroke(1.dp.toPx()),
            )
        }
    }
}
