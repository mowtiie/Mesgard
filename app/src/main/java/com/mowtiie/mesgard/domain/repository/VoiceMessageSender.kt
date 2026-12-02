package com.mowtiie.mesgard.domain.repository

import com.mowtiie.mesgard.domain.model.SendResult
import com.mowtiie.mesgard.domain.voice.VoiceRecording

internal interface VoiceMessageSender {
    /** Sends a finished recording as a message of its own. The file moves out of the recording cache. */
    suspend fun send(conversationId: String, recording: VoiceRecording, replyToId: String? = null): SendResult
}
