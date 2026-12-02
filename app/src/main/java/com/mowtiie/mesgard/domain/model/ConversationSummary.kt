package com.mowtiie.mesgard.domain.model

import com.mowtiie.mesgard.domain.avatar.AvatarRef

internal data class ConversationSummary(
    val id: String,
    val type: ConversationType,
    val title: String?,
    val lastMessagePreview: String?,
    /** The length of the voice message when the last message is one that this phone knows the length of. */
    val lastMessageVoiceDurationMs: Long? = null,
    val lastActivityAtEpochMillis: Long,
    val unreadCount: Int,
    val canPost: Boolean,
    val isMuted: Boolean = false,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isMarkedUnread: Boolean = false,
    /** Where the group of a group conversation sits, such as the grade it is inside. Null at the top. */
    val groupPath: String? = null,
    /** The picture of the group of a group conversation, null when it has none. */
    val groupAvatar: AvatarRef? = null,
    /** The group of a group conversation, which a member can report. */
    val groupId: String? = null,
    /** The other person of a direct conversation, when this phone knows who it is. */
    val peerUserId: String? = null,
    /** A direct conversation with a person who is a favorite. */
    val isWithFavorite: Boolean = false,
)
