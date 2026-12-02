package com.mowtiie.mesgard.domain.repository

import com.mowtiie.mesgard.domain.model.AdminResult

internal interface VoiceMessageRulesRepository {
    /**
     * Whether the organization of the conversation allows voice messages. When the server cannot be asked, the last
     * answer is used, and without one voice messages count as allowed, because the server refuses them anyway.
     */
    suspend fun areAllowed(conversationId: String): Boolean

    /** For an organization admin: whether the organization allows voice messages, or why it could not be read. */
    suspend fun isAllowed(orgId: String): AdminResult<Boolean>

    suspend fun setAllowed(orgId: String, isAllowed: Boolean): AdminResult<Unit>
}
