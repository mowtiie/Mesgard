package com.mowtiie.mesgard.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mowtiie.mesgard.R
import com.mowtiie.mesgard.domain.voice.RecorderState
import com.mowtiie.mesgard.domain.voice.VoiceRecording
import com.mowtiie.mesgard.ui.theme.MesgardTheme

private val BarPadding = 8.dp
private val IndicatorSize = 10.dp
private const val PREVIEW_ELAPSED_MS = 12_300L
private const val PREVIEW_LEVEL_COUNT = 40
private const val PREVIEW_LEVEL_STEP = 2

internal class VoiceRecorderActions(val onStop: () -> Unit, val onDiscard: () -> Unit, val onSend: () -> Unit)

/** The voice message state and what its buttons do. */
internal class VoiceComposer(
    val state: VoiceMessageUiState,
    val onRecordClicked: () -> Unit,
    val actions: VoiceRecorderActions,
)

/** Replaces the text field while a voice message is recorded, and afterwards while it waits to be sent or deleted. */
@Composable
internal fun VoiceRecorderBar(state: RecorderState, actions: VoiceRecorderActions, modifier: Modifier = Modifier) {
    KeepScreenOn()
    Row(
        modifier = modifier.fillMaxWidth().padding(BarPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BarPadding),
    ) {
        IconButton(onClick = actions.onDiscard) {
            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.voice_message_delete))
        }
        when (state) {
            is RecorderState.Recording -> RecordingContent(state, actions.onStop, Modifier.weight(1f))
            is RecorderState.Recorded -> RecordedContent(state.recording, actions.onSend, Modifier.weight(1f))
            RecorderState.Idle -> Unit
        }
    }
}

@Composable
private fun RecordingContent(state: RecorderState.Recording, onStop: () -> Unit, modifier: Modifier = Modifier) {
    val recordingLabel = stringResource(R.string.voice_message_recording)
    ContentRow(modifier) {
        Row(
            modifier = Modifier.weight(1f).semantics {
                contentDescription = recordingLabel
                liveRegion = LiveRegionMode.Polite
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BarPadding),
        ) {
            Box(modifier = Modifier.size(IndicatorSize).background(MaterialTheme.colorScheme.error, CircleShape))
            Text(formatDuration(state.elapsedMs), style = MaterialTheme.typography.bodyLarge)
            WaveformBars(
                levels = state.recentLevels,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).clearAndSetSemantics {},
            )
        }
        FilledIconButton(onClick = onStop, modifier = Modifier.size(MessageFieldHeight)) {
            Icon(Icons.Outlined.Stop, contentDescription = stringResource(R.string.voice_message_stop))
        }
    }
}

@Composable
private fun RecordedContent(recording: VoiceRecording, onSend: () -> Unit, modifier: Modifier = Modifier) {
    val duration = formatDuration(recording.durationMs)
    val label = stringResource(R.string.voice_message_recorded, duration)
    ContentRow(modifier) {
        Row(
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BarPadding),
        ) {
            Text(duration, style = MaterialTheme.typography.bodyLarge)
            WaveformBars(
                levels = recording.waveform,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).clearAndSetSemantics {},
            )
        }
        FilledIconButton(onClick = onSend, modifier = Modifier.size(MessageFieldHeight)) {
            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = stringResource(R.string.voice_message_send))
        }
    }
}

@Composable
private fun ContentRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BarPadding),
        content = content,
    )
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Preview(showBackground = true)
@Composable
private fun VoiceRecorderBarPreview() {
    MesgardTheme {
        VoiceRecorderBar(
            state = RecorderState.Recording(
                elapsedMs = PREVIEW_ELAPSED_MS,
                recentLevels = List(PREVIEW_LEVEL_COUNT) { it * PREVIEW_LEVEL_STEP },
            ),
            actions = VoiceRecorderActions(onStop = {}, onDiscard = {}, onSend = {}),
        )
    }
}
