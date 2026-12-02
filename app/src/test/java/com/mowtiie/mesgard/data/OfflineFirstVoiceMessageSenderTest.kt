package com.mowtiie.mesgard.data

import com.mowtiie.mesgard.data.voice.VoiceRecordingFiles
import com.mowtiie.mesgard.data.work.MessageSendScheduler
import com.mowtiie.mesgard.domain.model.MessageStatus
import com.mowtiie.mesgard.domain.model.SendRejection
import com.mowtiie.mesgard.domain.model.SendResult
import com.mowtiie.mesgard.domain.repository.AuthRepository
import com.mowtiie.mesgard.domain.voice.VoiceRecording
import com.mowtiie.mesgard.testing.InMemoryDatabaseRule
import com.mowtiie.mesgard.testing.conversationEntity
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OfflineFirstVoiceMessageSenderTest {
    @get:Rule
    val databaseRule = InMemoryDatabaseRule()

    private val sendScheduler = mockk<MessageSendScheduler>(relaxed = true)
    private val recordingFiles = mockk<VoiceRecordingFiles>()
    private val authRepository = mockk<AuthRepository> { every { currentUserId } returns CURRENT_USER_ID }
    private val clock = Clock.fixed(Instant.ofEpochMilli(NOW), ZoneOffset.UTC)
    private val sender by lazy {
        OfflineFirstVoiceMessageSender(
            databaseRule.database.conversationDao(),
            recordingFiles,
            OutgoingMessageQueue(databaseRule.database, sendScheduler, clock),
            authRepository,
        )
    }

    @Before
    fun storeConversation() = runTest {
        databaseRule.database.conversationDao().upsertAll(listOf(conversationEntity(CONVERSATION_ID)))
    }

    @Test
    fun `a recording becomes a pending message with the recording as its only attachment`() = runTest {
        val moved = File.createTempFile("voice", null).apply {
            writeBytes(ByteArray(FILE_BYTES))
            deleteOnExit()
        }
        every { recordingFiles.adopt(any(), "recording") } returns moved

        val result = sender.send(CONVERSATION_ID, recording())

        assertEquals(SendResult.Queued, result)
        val message = pendingMessages().single()
        assertEquals("", message.body)
        assertEquals(CURRENT_USER_ID, message.senderId)
        assertEquals(MessageStatus.PENDING, message.status)
        val attachment = databaseRule.database.attachmentDao().findByMessage(message.id).single()
        assertEquals("recording", attachment.id)
        assertEquals("audio/mp4", attachment.mimeType)
        assertEquals(DURATION_MS.toInt(), attachment.durationMs)
        assertEquals("0,50,100", attachment.waveform)
        assertEquals(FILE_BYTES.toLong(), attachment.sizeBytes)
        assertEquals(moved.absolutePath, attachment.localPath)
        assertEquals("$CONVERSATION_ID/${message.id}/recording", attachment.storagePath)
        verify(exactly = 1) { sendScheduler.schedule(message.id, CONVERSATION_ID) }
    }

    @Test
    fun `the message answers the message it was sent in reply to`() = runTest {
        every { recordingFiles.adopt(any(), any()) } returns File.createTempFile("voice", null)

        sender.send(CONVERSATION_ID, recording(), replyToId = "original")

        assertEquals("original", pendingMessages().single().replyToId)
    }

    @Test
    fun `nothing is stored when the recording cannot be moved`() = runTest {
        every { recordingFiles.adopt(any(), any()) } throws IOException("Disk full")

        val result = sender.send(CONVERSATION_ID, recording())

        assertEquals(SendResult.Rejected(SendRejection.ATTACHMENT_UNREADABLE), result)
        assertTrue(pendingMessages().isEmpty())
        verify(exactly = 0) { sendScheduler.schedule(any(), any()) }
    }

    @Test
    fun `a recording is rejected when nobody is signed in`() = runTest {
        every { authRepository.currentUserId } returns null

        assertEquals(SendResult.Rejected(SendRejection.NOT_SIGNED_IN), sender.send(CONVERSATION_ID, recording()))
    }

    @Test
    fun `a recording is rejected for a conversation that is not stored`() = runTest {
        val result = sender.send("unknown", recording())

        assertEquals(SendResult.Rejected(SendRejection.CONVERSATION_UNAVAILABLE), result)
        verify(exactly = 0) { sendScheduler.schedule(any(), any()) }
    }

    private fun recording() = VoiceRecording("recording", "/cache/recording.m4a", DURATION_MS, listOf(0, 50, 100))

    private suspend fun pendingMessages() = databaseRule.database.messageDao()
        .observeTimeline(CONVERSATION_ID, PAGE)
        .first()
        .filter { it.status == MessageStatus.PENDING }

    private companion object {
        const val CONVERSATION_ID = "chat"
        const val CURRENT_USER_ID = "me"
        const val NOW = 1_700_000_000_000L
        const val DURATION_MS = 42_000L
        const val FILE_BYTES = 2_048
        const val PAGE = 50
    }
}
