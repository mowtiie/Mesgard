package com.mowtiie.mesgard.domain.repository

internal interface VoiceMessageRulesRepository {
    /**
     * Whether the organization of the conversation allows voice messages. When the server cannot be asked, the last
     * answer is used, and without one voice messages count as allowed, because the server refuses them anyway.
     */
    suspend fun areAllowed(conversationId: String): Boolean
}
