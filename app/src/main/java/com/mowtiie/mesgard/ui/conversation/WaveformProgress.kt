package com.mowtiie.mesgard.ui.conversation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.mowtiie.mesgard.domain.voice.WAVEFORM_MAX_LEVEL
import com.mowtiie.mesgard.domain.voice.WAVEFORM_SAMPLE_COUNT

private val ProgressHeight = 32.dp
private const val BAR_FILL = 0.6f
private const val MINIMUM_BAR_FRACTION = 0.08f
private const val FLAT_LEVEL = WAVEFORM_MAX_LEVEL / 4

/** The whole waveform with the played part highlighted. It can be tapped or dragged to seek. */
@Composable
internal fun WaveformProgress(
    levels: List<Int>,
    progress: Float,
    enabled: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shown = levels.ifEmpty { List(WAVEFORM_SAMPLE_COUNT) { FLAT_LEVEL } }
    val playedColor = MaterialTheme.colorScheme.primary
    val restColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = REST_ALPHA)
    val currentOnSeek by rememberUpdatedState(onSeek)
    Canvas(
        modifier = modifier
            .height(ProgressHeight)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
                if (enabled) {
                    setProgress { fraction ->
                        currentOnSeek(fraction.coerceIn(0f, 1f))
                        true
                    }
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset -> currentOnSeek((offset.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures { change, _ ->
                    currentOnSeek((change.position.x / size.width).coerceIn(0f, 1f))
                }
            },
    ) {
        val step = size.width / shown.size
        val barWidth = step * BAR_FILL
        shown.forEachIndexed { index, level ->
            val fraction = (level.toFloat() / WAVEFORM_MAX_LEVEL).coerceIn(MINIMUM_BAR_FRACTION, 1f)
            val barHeight = size.height * fraction
            drawRoundRect(
                color = if ((index + 1).toFloat() / shown.size <= progress) playedColor else restColor,
                topLeft = Offset(index * step + (step - barWidth) / 2, (size.height - barHeight) / 2),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2),
            )
        }
    }
}

private const val REST_ALPHA = 0.5f
