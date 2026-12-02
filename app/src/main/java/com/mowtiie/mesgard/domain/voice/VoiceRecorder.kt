package com.mowtiie.mesgard.domain.voice

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

internal sealed interface RecorderState {
    data object Idle : RecorderState

    /** [recentLevels] are the latest loudness values from 0 to [WAVEFORM_MAX_LEVEL], for the live waveform. */
    data class Recording(val elapsedMs: Long, val recentLevels: List<Int>) : RecorderState

    /** The recording is finished and waits to be sent or deleted. */
    data class Recorded(val recording: VoiceRecording) : RecorderState
}

internal enum class RecorderFailure {
    UNAVAILABLE,
    TOO_SHORT,
}

internal interface VoiceRecorder {
    val state: StateFlow<RecorderState>

    val failures: Flow<RecorderFailure>

    /** Starts when idle. The microphone permission must already be granted. */
    fun start()

    /** Ends the recording and keeps it for review. A recording shorter than the minimum is deleted. */
    fun stop()

    /** Ends a recording in progress or deletes the one waiting for review. */
    fun discard()
}
