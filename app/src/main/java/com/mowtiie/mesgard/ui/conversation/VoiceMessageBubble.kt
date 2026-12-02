package com.mowtiie.mesgard.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mowtiie.mesgard.R
import com.mowtiie.mesgard.domain.model.Attachment
import com.mowtiie.mesgard.domain.voice.PlaybackSpeed
import com.mowtiie.mesgard.domain.voice.PlaybackState

private val BubbleWidth = 240.dp
private val ContentSpacing = 8.dp
private val ProgressSize = 24.dp

/** What the voice messages in the bubbles do. Defaults do nothing, for previews. */
internal class VoiceMessageActions(
    val onShown: (Attachment) -> Unit = {},
    val onPlayClicked: (Attachment) -> Unit = {},
    val onSeek: (Long) -> Unit = {},
    val onSpeedClicked: () -> Unit = {},
    val onRetryDownload: (Attachment) -> Unit = {},
)

@Composable
internal fun VoiceMessageAttachment(
    attachment: Attachment,
    playback: PlaybackState,
    isDownloading: Boolean,
    isFailed: Boolean,
    actions: VoiceMessageActions,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(attachment.id, attachment.localPath) { actions.onShown(attachment) }
    val durationMs = attachment.durationMs?.toLong() ?: 0
    val isLoaded = playback.attachmentId == attachment.id
    val positionMs = if (isLoaded) playback.positionMs else 0
    val failed = isFailed || (isLoaded && playback.isFailed)
    val description = stringResource(R.string.voice_message_recorded, formatDuration(durationMs))
    Row(
        modifier = modifier.widthIn(max = BubbleWidth).fillMaxWidth().semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(ContentSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayButton(
            isPlaying = isLoaded && playback.isPlaying,
            isDownloading = isDownloading,
            isFailed = failed,
            isReady = attachment.localPath != null,
            onClick = { if (failed) actions.onRetryDownload(attachment) else actions.onPlayClicked(attachment) },
        )
        Column(modifier = Modifier.weight(1f)) {
            WaveformProgress(
                levels = attachment.waveform,
                progress = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                enabled = isLoaded && durationMs > 0,
                onSeek = { fraction -> actions.onSeek((fraction * durationMs).toLong()) },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = timeText(isLoaded, positionMs, durationMs),
                    style = MaterialTheme.typography.labelSmall,
                )
                if (isLoaded) SpeedButton(playback.speed, actions.onSpeedClicked)
            }
        }
    }
}

@Composable
private fun PlayButton(
    isPlaying: Boolean,
    isDownloading: Boolean,
    isFailed: Boolean,
    isReady: Boolean,
    onClick: () -> Unit,
) {
    FilledTonalIconButton(onClick = onClick, enabled = isFailed || (isReady && !isDownloading)) {
        when {
            isDownloading -> CircularProgressIndicator(modifier = Modifier.size(ProgressSize))
            isFailed -> Icon(Icons.Outlined.Error, contentDescription = stringResource(R.string.attachment_retry))
            isPlaying -> Icon(Icons.Outlined.Pause, contentDescription = stringResource(R.string.voice_message_pause))
            else -> Icon(Icons.Outlined.PlayArrow, contentDescription = stringResource(R.string.voice_message_play))
        }
    }
}

@Composable
private fun SpeedButton(speed: PlaybackSpeed, onClick: () -> Unit) {
    val label = stringResource(R.string.voice_message_speed_value, speed.label())
    TextButton(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = label },
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun timeText(isLoaded: Boolean, positionMs: Long, durationMs: Long): String = if (isLoaded) {
    stringResource(R.string.voice_message_progress, formatDuration(positionMs), formatDuration(durationMs))
} else {
    formatDuration(durationMs)
}

private fun PlaybackSpeed.label(): String = when (this) {
    PlaybackSpeed.NORMAL -> "1"
    PlaybackSpeed.FAST -> "1.5"
    PlaybackSpeed.FASTER -> "2"
}
