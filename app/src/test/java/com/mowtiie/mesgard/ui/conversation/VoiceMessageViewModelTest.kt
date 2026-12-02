package com.mowtiie.mesgard.ui.conversation

import androidx.lifecycle.SavedStateHandle
import com.mowtiie.mesgard.domain.model.SendRejection
import com.mowtiie.mesgard.domain.model.SendResult
import com.mowtiie.mesgard.domain.repository.VoiceMessageRulesRepository
import com.mowtiie.mesgard.domain.repository.VoiceMessageSender
import com.mowtiie.mesgard.domain.voice.RecorderFailure
import com.mowtiie.mesgard.domain.voice.RecorderState
import com.mowtiie.mesgard.domain.voice.VoicePlayer
import com.mowtiie.mesgard.domain.voice.VoiceRecorder
import com.mowtiie.mesgard.domain.voice.VoiceRecording
import com.mowtiie.mesgard.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VoiceMessageViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val recorderState = MutableStateFlow<RecorderState>(RecorderState.Idle)
    private val failures = MutableSharedFlow<RecorderFailure>(extraBufferCapacity = 1)
    private val recorder = mockk<VoiceRecorder>(relaxed = true) {
        every { state } returns recorderState
        every { this@mockk.failures } returns this@VoiceMessageViewModelTest.failures
    }
    private val sender = mockk<VoiceMessageSender>()
    private val player = mockk<VoicePlayer>(relaxed = true)
    private val rules = mockk<VoiceMessageRulesRepository> { coEvery { areAllowed("c1") } returns true }
    private val viewModel by lazy {
        VoiceMessageViewModel(SavedStateHandle(mapOf("conversationId" to "c1")), recorder, sender, rules, player)
    }

    private val recording = VoiceRecording("r1", "/cache/r1.m4a", 5_000L, listOf(10, 20))

    @Test
    fun `the microphone is offered when the organization allows voice messages and nothing is recorded`() {
        assertTrue(viewModel.uiState.value.canStartRecording)
    }

    @Test
    fun `the microphone is not offered when the organization turned voice messages off`() {
        coEvery { rules.areAllowed("c1") } returns false

        assertFalse(viewModel.uiState.value.canStartRecording)
    }

    @Test
    fun `the recording bar replaces the microphone while recording and while a recording waits`() {
        viewModel
        recorderState.value = RecorderState.Recording(1_000L, emptyList())
        assertTrue(viewModel.uiState.value.isRecordingBarShown)
        assertFalse(viewModel.uiState.value.canStartRecording)

        recorderState.value = RecorderState.Recorded(recording)
        assertTrue(viewModel.uiState.value.isRecordingBarShown)
    }

    @Test
    fun `starting a recording stops the voice message that is playing`() {
        viewModel.onRecordRequested()

        verify(exactly = 1) { player.stop() }
        verify(exactly = 1) { recorder.start() }
    }

    @Test
    fun `the buttons of the recording bar call the recorder`() {
        viewModel.onStopClicked()
        viewModel.onDiscardClicked()

        verify(exactly = 1) { recorder.stop() }
        verify(exactly = 1) { recorder.discard() }
    }

    @Test
    fun `sending a finished recording queues the message and clears the recorder`() {
        coEvery { sender.send("c1", recording, "m9") } returns SendResult.Queued
        viewModel
        recorderState.value = RecorderState.Recorded(recording)

        viewModel.onSendClicked("m9")

        coVerify(exactly = 1) { sender.send("c1", recording, "m9") }
        verify(exactly = 1) { recorder.discard() }
    }

    @Test
    fun `a rejected voice message keeps the recording and shows why`() {
        coEvery { sender.send(any(), any(), any()) } returns
            SendResult.Rejected(SendRejection.ATTACHMENT_UNREADABLE)
        viewModel
        recorderState.value = RecorderState.Recorded(recording)

        viewModel.onSendClicked(null)

        assertEquals(ConversationError.ATTACHMENT_UNREADABLE, viewModel.uiState.value.error)
        verify(exactly = 0) { recorder.discard() }
    }

    @Test
    fun `sending without a finished recording does nothing`() {
        viewModel.onSendClicked(null)

        coVerify(exactly = 0) { sender.send(any(), any(), any()) }
    }

    @Test
    fun `a recorder failure shows as an error that can be dismissed`() {
        viewModel
        failures.tryEmit(RecorderFailure.TOO_SHORT)
        assertEquals(ConversationError.VOICE_RECORDING_TOO_SHORT, viewModel.uiState.value.error)

        viewModel.onErrorShown()
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `a denied microphone permission shows an error`() {
        viewModel.onMicrophoneDenied()

        assertEquals(ConversationError.MICROPHONE_PERMISSION_DENIED, viewModel.uiState.value.error)
    }

    @Test
    fun `leaving the app ends the recording but turning the screen does not`() {
        viewModel.onScreenPaused(isChangingConfigurations = true)
        verify(exactly = 0) { recorder.stop() }

        viewModel.onScreenPaused(isChangingConfigurations = false)
        verify(exactly = 1) { recorder.stop() }
    }
}
