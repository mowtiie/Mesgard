package com.mowtiie.mesgard.data

import com.mowtiie.mesgard.data.local.ConversationDao
import com.mowtiie.mesgard.data.remote.RemoteOutcome
import com.mowtiie.mesgard.data.remote.VoiceMessageRulesRemoteSource
import com.mowtiie.mesgard.data.remote.attemptRemote
import com.mowtiie.mesgard.domain.model.AdminResult
import com.mowtiie.mesgard.domain.repository.VoiceMessageRulesRepository
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "VoiceMessageRules"

@Singleton
internal class RemoteVoiceMessageRulesRepository @Inject constructor(
    private val conversationDao: ConversationDao,
    private val remote: VoiceMessageRulesRemoteSource,
) : VoiceMessageRulesRepository {
    private val lastAnswers = ConcurrentHashMap<String, Boolean>()

    override suspend fun areAllowed(conversationId: String): Boolean {
        val orgId = conversationDao.findOrgId(conversationId) ?: return true
        return when (val outcome = attemptRemote(TAG) { remote.rules(orgId).enabled }) {
            is RemoteOutcome.Success -> outcome.value.also { lastAnswers[orgId] = it }
            is RemoteOutcome.Failure -> lastAnswers[orgId] ?: true
        }
    }

    override suspend fun isAllowed(orgId: String): AdminResult<Boolean> = attemptAdmin {
        remote.rules(orgId).enabled.also { lastAnswers[orgId] = it }
    }

    override suspend fun setAllowed(orgId: String, isAllowed: Boolean): AdminResult<Unit> = attemptAdmin<Unit> {
        remote.setPolicy(orgId, isAllowed)
        lastAnswers[orgId] = isAllowed
    }
}
