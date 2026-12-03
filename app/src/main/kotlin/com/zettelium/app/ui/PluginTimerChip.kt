package com.zettelium.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.unit.dp
import com.zettelium.app.i18n.tr
import com.zettelium.app.plugin.formatTimer
import kotlinx.coroutines.delay
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

/** Horloge du minuteur de greffon : tourne au niveau de l'application, sonne à chaque phase. */
@Composable
fun PluginTimerTicker(state: ZetteliumAppState) {
    val timer = state.pluginTimer ?: return
    LaunchedEffect(timer) {
        var lastStep = timer.position(System.currentTimeMillis()).step
        while (true) {
            val now = System.currentTimeMillis()
            state.timerNow = now
            val pos = timer.position(now)
            if (pos.step != lastStep) {
                lastStep = pos.step
                state.timerFlashUntil = now + 8000
                playTimerBeep(if (pos.finished) 3 else 2)
            }
            delay(250)
        }
    }
}

/** Minuteur dans la barre de l'éditeur : clic = pause/reprise, clic droit = insérer le temps, croix = arrêt. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun PluginTimerChip(state: ZetteliumAppState, onInsert: (String) -> Unit) {
    val timer = state.pluginTimer ?: return
    val now = state.timerNow
    val pos = timer.position(now)
    val flash = pos.finished || now < state.timerFlashUntil
    val label = if (pos.finished) tr("timer.done") else timer.label(pos)
    val time = formatTimer(pos.shownMs, countdown = pos.phase >= 0)
    Surface(
        color = if (flash) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (flash) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.padding(horizontal = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tip(tr(if (timer.paused) "timer.resume" else "timer.pause") + "\n" + tr("timer.insert")) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.onPointerEvent(PointerEventType.Press) {
                        if (it.buttons.isSecondaryPressed) onInsert(time)
                    }.clickable(enabled = !pos.finished) {
                        timer.toggle(System.currentTimeMillis())
                        state.timerNow = System.currentTimeMillis()
                    }.padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                ) {
                    Icon(if (timer.paused) Icons.Filled.Pause else Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("$label  $time", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
                }
            }
            Tip(tr("timer.stop")) {
                IconButton(onClick = { state.pluginTimer = null }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = tr("timer.stop"), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/** [count] bips courts, sur un fil à part ; sans carte son, rien. */
fun playTimerBeep(count: Int) {
    thread(isDaemon = true) {
        runCatching {
            val rate = 44100f
            val tone = 0.18
            val gap = 0.12
            val samples = ((tone + gap) * rate * count).toInt()
            val data = ByteArray(samples * 2)
            for (i in 0 until samples) {
                val t = i / rate.toDouble()
                val inTone = t % (tone + gap) < tone
                val v = if (inTone) sin(2 * PI * 880 * t) * 0.4 * 32767 else 0.0
                val s = v.toInt()
                data[2 * i] = (s and 0xff).toByte()
                data[2 * i + 1] = (s shr 8 and 0xff).toByte()
            }
            val format = AudioFormat(rate, 16, 1, true, false)
            AudioSystem.getSourceDataLine(format).use { line ->
                line.open(format)
                line.start()
                line.write(data, 0, data.size)
                line.drain()
            }
        }.onFailure { java.awt.Toolkit.getDefaultToolkit().beep() }
    }
}
