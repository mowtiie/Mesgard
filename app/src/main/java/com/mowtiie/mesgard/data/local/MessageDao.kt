package com.mowtiie.mesgard.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.mowtiie.mesgard.domain.model.MessageStatus
import kotlinx.coroutines.flow.Flow

internal data class TimelineMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String?,
    val body: String,
    val createdAtEpochMillis: Long,
    val editedAtEpochMillis: Long?,
    val deletedAtEpochMillis: Long?,
    val status: MessageStatus,
    val replyToId: String?,
    val replyOriginalId: String?,
    val replyBody: String?,
    val replySenderName: String?,
    val replyDeletedAtEpochMillis: Long?,
    val mentionedUserIds: String?,
    val replyVoiceDurationMs: Int? = null,
)

@Dao
internal interface MessageDao {
    @Upsert
    suspend fun upsertAll(messages: List<MessageEntity>)

    @Query("DELETE FROM messages WHERE conversation_id NOT IN (:keptConversationIds)")
    suspend fun deleteOutsideConversations(keptConversationIds: List<String>)

    @Query(
        """
        SELECT m.id AS id, m.conversation_id AS conversationId, m.sender_id AS senderId,
            p.display_name AS senderName, m.body AS body, m.created_at AS createdAtEpochMillis,
            m.edited_at AS editedAtEpochMillis, m.deleted_at AS deletedAtEpochMillis, m.status AS status,
            m.reply_to_id AS replyToId, r.id AS replyOriginalId, r.body AS replyBody,
            rp.display_name AS replySenderName, r.deleted_at AS replyDeletedAtEpochMillis,
            m.mentioned_user_ids AS mentionedUserIds,
            (SELECT duration_ms FROM attachments WHERE message_id = r.id AND mime_type = 'audio/mp4' LIMIT 1)
                AS replyVoiceDurationMs
        FROM messages AS m
        LEFT JOIN profiles AS p ON p.id = m.sender_id
        LEFT JOIN messages AS r ON r.id = m.reply_to_id
        LEFT JOIN profiles AS rp ON rp.id = r.sender_id
        WHERE m.conversation_id = :conversationId
            AND m.created_at > COALESCE((SELECT hidden_before FROM conversations WHERE id = m.conversation_id), -1)
        ORDER BY m.created_at DESC, m.id DESC
        LIMIT :limit
        """,
    )
    fun observeTimeline(conversationId: String, limit: Int): Flow<List<TimelineMessage>>

    @Query("SELECT * FROM messages WHERE id = :messageId")
    suspend fun findById(messageId: String): MessageEntity?

    @Query("SELECT MIN(created_at) FROM messages WHERE conversation_id = :conversationId AND status = 'SENT'")
    suspend fun findOldestSentCreatedAt(conversationId: String): Long?

    @Query(
        """
        SELECT id FROM messages
        WHERE conversation_id = :conversationId AND status = 'SENT' AND sender_id <> :currentUserId
        ORDER BY created_at DESC, id DESC
        LIMIT 1
        """,
    )
    fun observeNewestIncomingId(conversationId: String, currentUserId: String): Flow<String?>

    @Query(
        "DELETE FROM messages WHERE conversation_id = :conversationId AND status = 'SENT' AND created_at < :before",
    )
    suspend fun deleteSentOlderThan(conversationId: String, before: Long)

    @Query("DELETE FROM messages WHERE id = :messageId AND status = 'FAILED'")
    suspend fun deleteFailed(messageId: String): Int

    @Query("UPDATE messages SET status = :status WHERE id = :messageId")
    suspend fun updateStatus(messageId: String, status: MessageStatus)

    @Query("UPDATE messages SET status = 'SENT', created_at = :createdAtEpochMillis WHERE id = :messageId")
    suspend fun markSent(messageId: String, createdAtEpochMillis: Long)
}

internal suspend fun MessageDao.upsert(message: MessageEntity) = upsertAll(listOf(message))
