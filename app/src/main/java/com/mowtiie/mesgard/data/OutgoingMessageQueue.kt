package com.mowtiie.mesgard.data

import androidx.room.withTransaction
import com.mowtiie.mesgard.data.local.AttachmentEntity
import com.mowtiie.mesgard.data.local.MesgardDatabase
import com.mowtiie.mesgard.data.local.MessageEntity
import com.mowtiie.mesgard.data.local.upsert
import com.mowtiie.mesgard.data.remote.joinIds
import com.mowtiie.mesgard.data.work.MessageSendScheduler
import com.mowtiie.mesgard.domain.model.MessageStatus
import java.time.Clock
import javax.inject.Inject

internal data class OutgoingMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val body: String,
    val replyToId: String?,
    val mentionedUserIds: List<String>,
)

/** Stores a message as pending together with its attachments, so it shows at once, and schedules its delivery. */
internal class OutgoingMessageQueue @Inject constructor(
    private val database: MesgardDatabase,
    private val sendScheduler: MessageSendScheduler,
    private val clock: Clock,
) {
    suspend fun enqueue(draft: OutgoingMessage, attachments: List<AttachmentEntity>) {
        val message = MessageEntity(
            id = draft.id,
            conversationId = draft.conversationId,
            senderId = draft.senderId,
            body = draft.body,
            createdAtEpochMillis = clock.millis(),
            status = MessageStatus.PENDING,
            replyToId = draft.replyToId,
            mentionedUserIds = draft.mentionedUserIds.joinIds(),
        )
        database.withTransaction {
            database.messageDao().upsert(message)
            database.attachmentDao().upsertAll(attachments)
        }
        sendScheduler.schedule(message.id, message.conversationId)
    }
}
