package com.mowtiie.mesgard.data.voice

import app.cash.turbine.test
import com.mowtiie.mesgard.domain.voice.RecorderFailure
import com.mowtiie.mesgard.domain.voice.RecorderState
import com.mowtiie.mesgard.domain.voice.VOICE_MESSAGE_MAX_DURATION_MS
import com.mowtiie.mesgard.domain.voice.VoiceRecording
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultVoiceRecorderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val capture = FakeAudioCapture()
    private val focus = FakeAudioFocus()
    private val files = mockk<VoiceRecordingFiles>()

    @Test
    fun `starting begins a recording that shows the elapsed time and the recent levels`() = runTest {
        val recorder = recorder()
        capture.amplitude = HALF_AMPLITUDE

        recorder.start()
        advanceTimeBy(SECOND_MS + 1)

        val state = recorder.state.value as RecorderState.Recording
        assertEquals(SECOND_MS, state.elapsedMs)
        assertTrue(state.recentLevels.isNotEmpty())
        assertTrue(capture.isRecording)
    }

    @Test
    fun `stopping keeps the recording with its length and a waveform`() = runTest {
        val recorder = recorder()
        capture.amplitude = HALF_AMPLITUDE

        recorder.start()
        advanceTimeBy(TWO_SECONDS_MS)
        recorder.stop()

        val recording = (recorder.state.value as RecorderState.Recorded).recording
        assertEquals(TWO_SECONDS_MS, recording.durationMs)
        assertTrue(recording.waveform.isNotEmpty())
        assertTrue(File(recording.filePath).isFile)
        assertFalse(capture.isRecording)
        assertTrue(capture.released)
        assertTrue(focus.abandoned)
    }

    @Test
    fun `a recording shorter than the minimum is deleted and reported`() = runTest {
        val recorder = recorder()
        recorder.failures.test {
            recorder.start()
            val file = capture.file
            advanceTimeBy(SHORT_MS)
            recorder.stop()

            assertEquals(RecorderFailure.TOO_SHORT, awaitItem())
            assertEquals(RecorderState.Idle, recorder.state.value)
            assertFalse(file.exists())
        }
    }

    @Test
    fun `the recording ends by itself at the maximum length and is kept`() = runTest {
        val recorder = recorder()

        recorder.start()
        advanceTimeBy(VOICE_MESSAGE_MAX_DURATION_MS + SECOND_MS)

        val recording = (recorder.state.value as RecorderState.Recorded).recording
        assertEquals(VOICE_MESSAGE_MAX_DURATION_MS, recording.durationMs)
    }

    @Test
    fun `another app taking the microphone ends the recording and keeps it`() = runTest {
        val recorder = recorder()

        recorder.start()
        advanceTimeBy(TWO_SECONDS_MS)
        focus.lose()

        assertTrue(recorder.state.value is RecorderState.Recorded)
    }

    @Test
    fun `a microphone that cannot start is reported and nothing is left behind`() = runTest {
        val recorder = recorder()
        capture.startFailure = IOException("No microphone")
        recorder.failures.test {
            recorder.start()

            assertEquals(RecorderFailure.UNAVAILABLE, awaitItem())
            assertEquals(RecorderState.Idle, recorder.state.value)
            assertTrue(capture.released)
            assertTrue(focus.abandoned)
        }
    }

    @Test
    fun `refused audio focus is reported and the microphone stays unused`() = runTest {
        val recorder = recorder()
        focus.isGranted = false
        recorder.failures.test {
            recorder.start()

            assertEquals(RecorderFailure.UNAVAILABLE, awaitItem())
            assertFalse(capture.isRecording)
        }
    }

    @Test
    fun `an encoder that produced nothing is reported and the file is deleted`() = runTest {
        val recorder = recorder()
        capture.stopFailure = IllegalStateException("No valid audio data")
        recorder.failures.test {
            recorder.start()
            val file = capture.file
            advanceTimeBy(TWO_SECONDS_MS)
            recorder.stop()

            assertEquals(RecorderFailure.UNAVAILABLE, awaitItem())
            assertEquals(RecorderState.Idle, recorder.state.value)
            assertFalse(file.exists())
        }
    }

    @Test
    fun `discarding a recording in progress deletes the file and goes back to idle`() = runTest {
        val recorder = recorder()

        recorder.start()
        val file = capture.file
        advanceTimeBy(TWO_SECONDS_MS)
        recorder.discard()

        assertEquals(RecorderState.Idle, recorder.state.value)
        assertFalse(file.exists())
        assertFalse(capture.isRecording)
    }

    @Test
    fun `discarding a finished recording deletes its file`() = runTest {
        val recorder = recorder()
        recorder.start()
        advanceTimeBy(TWO_SECONDS_MS)
        recorder.stop()
        val recording: VoiceRecording = (recorder.state.value as RecorderState.Recorded).recording

        recorder.discard()

        assertEquals(RecorderState.Idle, recorder.state.value)
        assertFalse(File(recording.filePath).exists())
    }

    @Test
    fun `starting while a recording exists does nothing`() = runTest {
        val recorder = recorder()
        recorder.start()
        advanceTimeBy(TWO_SECONDS_MS)
        recorder.stop()
        val before = recorder.state.value

        recorder.start()

        assertEquals(before, recorder.state.value)
    }

    private fun TestScope.recorder(): DefaultVoiceRecorder {
        every { files.newFile(any()) } answers { File(folder.root, "${firstArg<String>()}.m4a") }
        every { files.delete(any()) } answers { firstArg<File>().delete() }
        return DefaultVoiceRecorder(capture, focus, files, SchedulerClock(testScheduler), backgroundScope)
    }

    private class SchedulerClock(private val scheduler: TestCoroutineScheduler) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(scheduler.currentTime)
    }

    private companion object {
        const val SECOND_MS = 1_000L
        const val TWO_SECONDS_MS = 2_000L
        const val SHORT_MS = 300L
        const val HALF_AMPLITUDE = 16_000
    }
}

private class FakeAudioCapture : AudioCapture {
    var amplitude = 0
    var startFailure: Exception? = null
    var stopFailure: RuntimeException? = null
    var isRecording = false
    var released = false
    lateinit var file: File

    override fun start(file: File) {
        startFailure?.let { throw it }
        this.file = file
        file.writeBytes(ByteArray(1))
        isRecording = true
    }

    override fun maxAmplitude() = amplitude

    override fun stop() {
        isRecording = false
        stopFailure?.let { throw it }
    }

    override fun release() {
        released = true
    }
}

private class FakeAudioFocus : AudioFocus {
    var isGranted = true
    var abandoned = false
    private var onLost: () -> Unit = {}

    override fun request(onLost: () -> Unit): Boolean {
        this.onLost = onLost
        return isGranted
    }

    override fun abandon() {
        abandoned = true
    }

    fun lose() = onLost()
}
