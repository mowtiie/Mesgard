package com.mowtiie.mesgard.data

import com.mowtiie.mesgard.data.local.AttachmentEntity
import com.mowtiie.mesgard.data.local.ConversationDao
import com.mowtiie.mesgard.data.local.toStoredWaveform
import com.mowtiie.mesgard.data.voice.VoiceRecordingFiles
import com.mowtiie.mesgard.domain.model.SendRejection
import com.mowtiie.mesgard.domain.model.SendResult
import com.mowtiie.mesgard.domain.repository.AuthRepository
import com.mowtiie.mesgard.domain.repository.VoiceMessageSender
import com.mowtiie.mesgard.domain.voice.VOICE_MESSAGE_FILE_NAME
import com.mowtiie.mesgard.domain.voice.VOICE_MESSAGE_MIME_TYPE
import com.mowtiie.mesgard.domain.voice.VoiceRecording
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class OfflineFirstVoiceMessageSender @Inject constructor(
    private val conversationDao: ConversationDao,
    private val recordingFiles: VoiceRecordingFiles,
    private val queue: OutgoingMessageQueue,
    private val authRepository: AuthRepository,
) : VoiceMessageSender {
    override suspend fun send(conversationId: String, recording: VoiceRecording, replyToId: String?): SendResult {
        val senderId = authRepository.currentUserId
        return when {
            senderId == null -> SendResult.Rejected(SendRejection.NOT_SIGNED_IN)
            conversationDao.findOrgId(conversationId) == null ->
                SendResult.Rejected(SendRejection.CONVERSATION_UNAVAILABLE)
            else -> enqueue(OutgoingMessage(newId(), conversationId, senderId, "", replyToId, emptyList()), recording)
        }
    }

    private suspend fun enqueue(draft: OutgoingMessage, recording: VoiceRecording): SendResult {
        val file = moveToAttachments(recording) ?: return SendResult.Rejected(SendRejection.ATTACHMENT_UNREADABLE)
        queue.enqueue(draft, listOf(attachmentOf(draft, recording, file)))
        return SendResult.Queued
    }

    private fun newId() = UUID.randomUUID().toString()

    private suspend fun moveToAttachments(recording: VoiceRecording): File? = try {
        withContext(Dispatchers.IO) { recordingFiles.adopt(File(recording.filePath), recording.id) }
    } catch (_: IOException) {
        null
    }

    private fun attachmentOf(draft: OutgoingMessage, recording: VoiceRecording, file: File) = AttachmentEntity(
        id = recording.id,
        messageId = draft.id,
        storagePath = "${draft.conversationId}/${draft.id}/${recording.id}",
        mimeType = VOICE_MESSAGE_MIME_TYPE,
        sizeBytes = file.length(),
        fileName = VOICE_MESSAGE_FILE_NAME,
        localPath = file.absolutePath,
        durationMs = recording.durationMs.toInt(),
        waveform = recording.waveform.toStoredWaveform(),
    )
}
