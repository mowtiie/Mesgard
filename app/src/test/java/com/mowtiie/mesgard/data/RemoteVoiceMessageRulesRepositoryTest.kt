package com.mowtiie.mesgard.data

import com.mowtiie.mesgard.data.local.ConversationDao
import com.mowtiie.mesgard.data.remote.VoiceMessageRulesDto
import com.mowtiie.mesgard.data.remote.VoiceMessageRulesRemoteSource
import com.mowtiie.mesgard.domain.model.AdminError
import com.mowtiie.mesgard.domain.model.AdminResult
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RemoteVoiceMessageRulesRepositoryTest {
    private val conversationDao = mockk<ConversationDao> { coEvery { findOrgId(CONVERSATION_ID) } returns ORG_ID }
    private val remote = mockk<VoiceMessageRulesRemoteSource>()
    private val repository = RemoteVoiceMessageRulesRepository(conversationDao, remote)

    @Test
    fun `voice messages are allowed when the organization allows them`() = runTest {
        coEvery { remote.rules(ORG_ID) } returns VoiceMessageRulesDto(enabled = true)

        assertTrue(repository.areAllowed(CONVERSATION_ID))
    }

    @Test
    fun `voice messages are not allowed when the organization turned them off`() = runTest {
        coEvery { remote.rules(ORG_ID) } returns VoiceMessageRulesDto(enabled = false)

        assertFalse(repository.areAllowed(CONVERSATION_ID))
    }

    @Test
    fun `the last answer is used when the server cannot be asked`() = runTest {
        coEvery { remote.rules(ORG_ID) } returns VoiceMessageRulesDto(enabled = false)
        repository.areAllowed(CONVERSATION_ID)
        coEvery { remote.rules(ORG_ID) } throws IOException("Offline")

        assertFalse(repository.areAllowed(CONVERSATION_ID))
    }

    @Test
    fun `voice messages count as allowed when the server cannot be asked and no answer is known`() = runTest {
        coEvery { remote.rules(ORG_ID) } throws IOException("Offline")

        assertTrue(repository.areAllowed(CONVERSATION_ID))
    }

    @Test
    fun `voice messages count as allowed for a conversation that is not stored`() = runTest {
        coEvery { conversationDao.findOrgId("unknown") } returns null

        assertTrue(repository.areAllowed("unknown"))
    }

    @Test
    fun `an organization admin reads whether voice messages are allowed`() = runTest {
        coEvery { remote.rules(ORG_ID) } returns VoiceMessageRulesDto(enabled = false)

        assertEquals(AdminResult.Success(false), repository.isAllowed(ORG_ID))
    }

    @Test
    fun `a failure to read the setting is reported to the organization admin`() = runTest {
        coEvery { remote.rules(ORG_ID) } throws IOException("Offline")

        assertEquals(AdminResult.Failure(AdminError.NETWORK_UNAVAILABLE), repository.isAllowed(ORG_ID))
    }

    @Test
    fun `turning voice messages off is sent to the server and remembered`() = runTest {
        coEvery { remote.setPolicy(ORG_ID, false) } returns Unit
        coEvery { remote.rules(ORG_ID) } throws IOException("Offline")

        assertEquals(AdminResult.Success(Unit), repository.setAllowed(ORG_ID, false))

        coVerify(exactly = 1) { remote.setPolicy(ORG_ID, false) }
        assertFalse(repository.areAllowed(CONVERSATION_ID))
    }

    private companion object {
        const val CONVERSATION_ID = "chat"
        const val ORG_ID = "org"
    }
}
