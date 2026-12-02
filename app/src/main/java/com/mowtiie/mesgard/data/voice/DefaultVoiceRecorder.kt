package com.mowtiie.mesgard.data.voice

import com.mowtiie.mesgard.di.ApplicationScope
import com.mowtiie.mesgard.domain.voice.RecorderFailure
import com.mowtiie.mesgard.domain.voice.RecorderState
import com.mowtiie.mesgard.domain.voice.VOICE_MESSAGE_MAX_DURATION_MS
import com.mowtiie.mesgard.domain.voice.VOICE_MESSAGE_MIN_DURATION_MS
import com.mowtiie.mesgard.domain.voice.VoiceRecorder
import com.mowtiie.mesgard.domain.voice.VoiceRecording
import com.mowtiie.mesgard.domain.voice.amplitudeToLevel
import com.mowtiie.mesgard.domain.voice.reduceToWaveform
import java.io.File
import java.io.IOException
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal const val SAMPLE_INTERVAL_MS = 100L
internal const val RECENT_LEVEL_COUNT = 40

/** All state changes happen under one lock, because the sampler, the screen and the audio focus use threads. */
@Singleton
internal class DefaultVoiceRecorder @Inject constructor(
    private val capture: AudioCapture,
    private val focus: AudioFocus,
    private val files: VoiceRecordingFiles,
    private val clock: Clock,
    @ApplicationScope private val scope: CoroutineScope,
) : VoiceRecorder {
    private val mutableState = MutableStateFlow<RecorderState>(RecorderState.Idle)
    private val mutableFailures = MutableSharedFlow<RecorderFailure>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val lock = Any()
    private val amplitudes = mutableListOf<Int>()
    private var current: Current? = null

    override val state: StateFlow<RecorderState> = mutableState.asStateFlow()
    override val failures: SharedFlow<RecorderFailure> = mutableFailures

    override fun start() {
        synchronized(lock) {
            if (mutableState.value == RecorderState.Idle) begin(files.newFile(UUID.randomUUID().toString()))
        }
    }

    private fun begin(file: File) {
        if (focus.request(onLost = ::stop)) record(file) else mutableFailures.tryEmit(RecorderFailure.UNAVAILABLE)
    }

    private fun record(file: File) {
        if (!startCapture(file)) return
        amplitudes.clear()
        current = Current(file, clock.millis(), scope.launch { sampleWhileRecording() })
        mutableState.value = RecorderState.Recording(elapsedMs = 0, recentLevels = emptyList())
    }

    override fun stop() {
        synchronized(lock) {
            val recording = current ?: return
            recording.sampler.cancel()
            current = null
            val duration = (clock.millis() - recording.startedAtMillis).coerceAtMost(VOICE_MESSAGE_MAX_DURATION_MS)
            val failure = when {
                !finishCapture() -> RecorderFailure.UNAVAILABLE
                duration < VOICE_MESSAGE_MIN_DURATION_MS -> RecorderFailure.TOO_SHORT
                else -> null
            }
            if (failure != null) {
                files.delete(recording.file)
                mutableFailures.tryEmit(failure)
                mutableState.value = RecorderState.Idle
            } else {
                mutableState.value = RecorderState.Recorded(
                    VoiceRecording(
                        id = recording.file.nameWithoutExtension,
                        filePath = recording.file.path,
                        durationMs = duration,
                        waveform = reduceToWaveform(amplitudes.toList()),
                    ),
                )
            }
        }
    }

    override fun discard() {
        synchronized(lock) {
            current?.let {
                it.sampler.cancel()
                finishCapture()
                files.delete(it.file)
                current = null
            }
            (mutableState.value as? RecorderState.Recorded)?.let { files.delete(File(it.recording.filePath)) }
            mutableState.value = RecorderState.Idle
        }
    }

    private fun startCapture(file: File): Boolean = try {
        capture.start(file)
        true
    } catch (_: IOException) {
        abandonStart(file)
    } catch (_: IllegalStateException) {
        abandonStart(file)
    }

    private fun abandonStart(file: File): Boolean {
        capture.release()
        focus.abandon()
        files.delete(file)
        mutableFailures.tryEmit(RecorderFailure.UNAVAILABLE)
        return false
    }

    /** Returns false when the encoder produced nothing usable. */
    private fun finishCapture(): Boolean {
        val finished = try {
            capture.stop()
            true
        } catch (_: RuntimeException) {
            false
        }
        capture.release()
        focus.abandon()
        return finished
    }

    private suspend fun sampleWhileRecording() {
        while (true) {
            delay(SAMPLE_INTERVAL_MS)
            if (synchronized(lock) { sample() }) {
                stop()
                return
            }
        }
    }

    /** Returns true when the recording reached the maximum length. */
    private fun sample(): Boolean {
        val recording = current ?: return false
        amplitudes += capture.maxAmplitude()
        val elapsed = clock.millis() - recording.startedAtMillis
        mutableState.value = RecorderState.Recording(
            elapsedMs = elapsed,
            recentLevels = amplitudes.takeLast(RECENT_LEVEL_COUNT).map(::amplitudeToLevel),
        )
        return elapsed >= VOICE_MESSAGE_MAX_DURATION_MS
    }

    private class Current(val file: File, val startedAtMillis: Long, val sampler: Job)
}
