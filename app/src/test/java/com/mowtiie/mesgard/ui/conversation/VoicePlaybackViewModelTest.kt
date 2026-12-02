package com.mowtiie.mesgard.ui.conversation

import com.mowtiie.mesgard.domain.model.Attachment
import com.mowtiie.mesgard.domain.voice.PlaybackState
import com.mowtiie.mesgard.domain.voice.VoicePlayer
import com.mowtiie.mesgard.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test

class VoicePlaybackViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val state = MutableStateFlow(PlaybackState())
    private val player = mockk<VoicePlayer>(relaxed = true) {
        every { this@mockk.state } returns this@VoicePlaybackViewModelTest.state
        coEvery { play(any(), any()) } returns Unit
    }
    private val viewModel = VoicePlaybackViewModel(player)

    private fun voiceMessage(localPath: String? = "/files/a1") = Attachment(
        id = "a1",
        messageId = "m1",
        fileName = "voice-message.m4a",
        mimeType = "audio/mp4",
        sizeBytes = 1_024,
        storagePath = "c/m1/a1",
        localPath = localPath,
        durationMs = 5_000,
    )

    @Test
    fun `tapping play starts the voice message from its stored file`() {
        viewModel.onPlayClicked(voiceMessage())

        coVerify(exactly = 1) { player.play("a1", "/files/a1") }
    }

    @Test
    fun `tapping the voice message that is playing pauses it`() {
        state.value = PlaybackState(attachmentId = "a1", isPlaying = true)

        viewModel.onPlayClicked(voiceMessage())

        verify(exactly = 1) { player.pause() }
        coVerify(exactly = 0) { player.play(any(), any()) }
    }

    @Test
    fun `a voice message that is not on the phone yet is not played`() {
        viewModel.onPlayClicked(voiceMessage(localPath = null))

        coVerify(exactly = 0) { player.play(any(), any()) }
    }

    @Test
    fun `seeking and the speed button call the player`() {
        viewModel.onSeek(2_000)
        viewModel.onSpeedClicked()

        verify(exactly = 1) { player.seekTo(2_000) }
        verify(exactly = 1) { player.cycleSpeed() }
    }

    @Test
    fun `leaving the app stops playback but turning the screen does not`() {
        viewModel.onScreenPaused(isChangingConfigurations = true)
        verify(exactly = 0) { player.stop() }

        viewModel.onScreenPaused(isChangingConfigurations = false)
        verify(exactly = 1) { player.stop() }
    }
}
