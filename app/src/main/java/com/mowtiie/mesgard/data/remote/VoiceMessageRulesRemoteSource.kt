package com.mowtiie.mesgard.data.remote

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val RULES_FUNCTION = "get_voice_message_rules"
private val RulesJson = Json { ignoreUnknownKeys = true }

@Serializable
internal data class VoiceMessageRulesDto(val enabled: Boolean)

internal interface VoiceMessageRulesRemoteSource {
    suspend fun rules(orgId: String): VoiceMessageRulesDto
}

internal class SupabaseVoiceMessageRulesRemoteSource @Inject constructor(private val client: SupabaseClient) :
    VoiceMessageRulesRemoteSource {
    override suspend fun rules(orgId: String): VoiceMessageRulesDto = RulesJson.decodeFromString(
        client.postgrest.rpc(RULES_FUNCTION, buildJsonObject { put("target_org_id", orgId) }).data,
    )
}
