package com.mowtiie.mesgard.ui.conversation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mowtiie.mesgard.domain.voice.WAVEFORM_MAX_LEVEL

private val BarWidth = 3.dp
private val BarGap = 2.dp
private val WaveformHeight = 32.dp
private const val MINIMUM_BAR_FRACTION = 0.08f

/** Loudness levels from 0 to [WAVEFORM_MAX_LEVEL] as centered bars, the newest on the right. It is decorative. */
@Composable
internal fun WaveformBars(levels: List<Int>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.height(WaveformHeight)) {
        val step = (BarWidth + BarGap).toPx()
        val visibleCount = (size.width / step).toInt().coerceAtLeast(1)
        val shown = levels.takeLast(visibleCount)
        val barWidth = BarWidth.toPx()
        shown.forEachIndexed { index, level ->
            val fraction = (level.toFloat() / WAVEFORM_MAX_LEVEL).coerceIn(MINIMUM_BAR_FRACTION, 1f)
            val barHeight = size.height * fraction
            val x = size.width - (shown.size - index) * step
            drawRoundRect(
                color = color,
                topLeft = Offset(x, (size.height - barHeight) / 2),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2),
            )
        }
    }
}
