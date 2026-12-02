package com.mowtiie.mesgard.ui.conversation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mowtiie.mesgard.domain.model.Attachment
import com.mowtiie.mesgard.domain.voice.PlaybackState
import com.mowtiie.mesgard.domain.voice.VoicePlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Playing the voice messages of the conversation. Playback stops when the app leaves the screen. */
@HiltViewModel
internal class VoicePlaybackViewModel @Inject constructor(private val player: VoicePlayer) : ViewModel() {
    val playback: StateFlow<PlaybackState> = player.state

    fun onPlayClicked(attachment: Attachment) {
        val localPath = attachment.localPath ?: return
        val state = player.state.value
        if (state.attachmentId == attachment.id && state.isPlaying) {
            player.pause()
        } else {
            viewModelScope.launch { player.play(attachment.id, localPath) }
        }
    }

    fun onSeek(positionMs: Long) = player.seekTo(positionMs)

    fun onSpeedClicked() = player.cycleSpeed()

    fun onScreenPaused(isChangingConfigurations: Boolean) {
        if (!isChangingConfigurations) player.stop()
    }

    override fun onCleared() = player.stop()
}
