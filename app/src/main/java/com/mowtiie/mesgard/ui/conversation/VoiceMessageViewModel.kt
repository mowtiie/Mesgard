package com.mowtiie.mesgard.ui.conversation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.mowtiie.mesgard.domain.model.SendResult
import com.mowtiie.mesgard.domain.repository.VoiceMessageRulesRepository
import com.mowtiie.mesgard.domain.repository.VoiceMessageSender
import com.mowtiie.mesgard.domain.voice.RecorderFailure
import com.mowtiie.mesgard.domain.voice.RecorderState
import com.mowtiie.mesgard.domain.voice.VoicePlayer
import com.mowtiie.mesgard.domain.voice.VoiceRecorder
import com.mowtiie.mesgard.ui.navigation.ConversationRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class VoiceMessageUiState(
    val isAllowed: Boolean = false,
    val recorder: RecorderState = RecorderState.Idle,
    val error: ConversationError? = null,
) {
    /** The microphone button is offered only while nothing is being recorded and the organization allows it. */
    val canStartRecording: Boolean
        get() = isAllowed && recorder == RecorderState.Idle

    val isRecordingBarShown: Boolean
        get() = recorder != RecorderState.Idle
}

/** Recording and sending a voice message. A recording that is not sent is deleted when the screen is left. */
@HiltViewModel
internal class VoiceMessageViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val recorder: VoiceRecorder,
    private val sender: VoiceMessageSender,
    private val rules: VoiceMessageRulesRepository,
    private val player: VoicePlayer,
) : ViewModel() {
    private val conversationId = savedStateHandle.toRoute<ConversationRoute>().conversationId
    private val mutableUiState = MutableStateFlow(VoiceMessageUiState())
    val uiState: StateFlow<VoiceMessageUiState> = mutableUiState.asStateFlow()

    init {
        viewModelScope.launch {
            mutableUiState.update { it.copy(isAllowed = rules.areAllowed(conversationId)) }
        }
        viewModelScope.launch {
            recorder.state.collect { state -> mutableUiState.update { it.copy(recorder = state) } }
        }
        viewModelScope.launch {
            recorder.failures.collect { failure -> mutableUiState.update { it.copy(error = failure.toError()) } }
        }
    }

    fun onRecordRequested() {
        player.stop()
        recorder.start()
    }

    fun onMicrophoneDenied() = mutableUiState.update { it.copy(error = ConversationError.MICROPHONE_PERMISSION_DENIED) }

    fun onStopClicked() = recorder.stop()

    fun onDiscardClicked() = recorder.discard()

    fun onSendClicked(replyToId: String?) {
        val recorded = recorder.state.value as? RecorderState.Recorded ?: return
        viewModelScope.launch {
            when (val result = sender.send(conversationId, recorded.recording, replyToId)) {
                SendResult.Queued -> recorder.discard()
                is SendResult.Rejected -> mutableUiState.update { it.copy(error = result.reason.toError()) }
            }
        }
    }

    /** A recording ends when the app leaves the screen, but not when the screen only turns. It stays for review. */
    fun onScreenPaused(isChangingConfigurations: Boolean) {
        if (!isChangingConfigurations) recorder.stop()
    }

    fun onErrorShown() = mutableUiState.update { it.copy(error = null) }

    override fun onCleared() = recorder.discard()
}

private fun RecorderFailure.toError() = when (this) {
    RecorderFailure.UNAVAILABLE -> ConversationError.VOICE_RECORDING_UNAVAILABLE
    RecorderFailure.TOO_SHORT -> ConversationError.VOICE_RECORDING_TOO_SHORT
}
