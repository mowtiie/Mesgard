package com.mowtiie.mesgard.data.local.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mowtiie.mesgard.data.attachment.ATTACHMENT_DIRECTORY
import com.mowtiie.mesgard.data.local.MesgardDatabase
import java.io.File
import javax.crypto.AEADBadTagException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LocalKeyRecoveryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val cipher = FakeCipher()
    private val pending = FakePendingMessages()
    private val passphrase get() = File(context.noBackupFilesDir, PASSPHRASE_FILE_NAME)
    private val session get() = File(context.noBackupFilesDir, SESSION_FILE_NAME)
    private val attachments get() = File(context.noBackupFilesDir, ATTACHMENT_DIRECTORY)

    private fun recovery() = LocalKeyRecovery(context, cipher, pending)

    @Before
    fun storeLocalData() {
        EncryptedFile(passphrase, cipher).write(byteArrayOf(1, 2, 3))
        session.writeText("session")
        attachments.mkdirs()
        File(attachments, "a1").writeText("attachment")
        context.getDatabasePath(MesgardDatabase.NAME).apply {
            parentFile?.mkdirs()
            writeText("database")
        }
    }

    @Test
    fun `a phone that never stored a key has nothing to recover`() {
        passphrase.delete()

        assertFalse(recovery().isKeyLost())
    }

    @Test
    fun `a key that still reads the passphrase is not lost`() {
        assertFalse(recovery().isKeyLost())
    }

    @Test
    fun `a key that cannot read the passphrase is lost`() {
        cipher.isLost = true

        assertTrue(recovery().isKeyLost())
    }

    @Test
    fun `nothing is erased while the key is readable`() {
        recovery().ensureReadable()

        assertTrue(passphrase.exists())
        assertTrue(context.getDatabasePath(MesgardDatabase.NAME).exists())
        assertFalse(recovery().restoredNotice.value)
    }

    @Test
    fun `a lost key with nothing waiting to be sent erases everything and leaves a notice`() {
        cipher.isLost = true
        val recovery = recovery()

        recovery.ensureReadable()

        assertFalse(passphrase.exists())
        assertFalse(session.exists())
        assertFalse(attachments.exists())
        assertFalse(context.getDatabasePath(MesgardDatabase.NAME).exists())
        assertTrue(recovery.restoredNotice.value)
        assertTrue(pending.isCancelled)
    }

    @Test
    fun `a lost key with messages waiting to be sent erases nothing until the person agrees`() {
        cipher.isLost = true
        pending.count = 2
        val recovery = recovery()

        assertThrows(LocalDataUnreadableException::class.java) { recovery.ensureReadable() }

        assertTrue(recovery.requiresConfirmation())
        assertEquals(2, recovery.pendingMessageCount())
        assertTrue(passphrase.exists())
        assertTrue(File(attachments, "a1").exists())
        assertFalse(recovery.restoredNotice.value)
    }

    @Test
    fun `after the person agrees the data is erased even though messages were waiting`() {
        cipher.isLost = true
        pending.count = 2
        val recovery = recovery()
        recovery.confirmErasure()

        recovery.ensureReadable()

        assertFalse(recovery.requiresConfirmation())
        assertFalse(passphrase.exists())
        assertTrue(recovery.restoredNotice.value)
        assertTrue(pending.isCancelled)
    }

    @Test
    fun `no confirmation is needed when nothing is waiting to be sent`() {
        assertFalse(recovery().requiresConfirmation())
    }

    @Test
    fun `the notice stays until it is shown, even after the app restarts`() {
        cipher.isLost = true
        recovery().ensureReadable()

        assertTrue(recovery().restoredNotice.value)

        val restarted = recovery()
        restarted.onNoticeShown()

        assertFalse(restarted.restoredNotice.value)
        assertFalse(recovery().restoredNotice.value)
    }

    private class FakeCipher : SecretCipher {
        var isLost = false

        override fun encrypt(plaintext: ByteArray) = plaintext

        override fun decrypt(payload: ByteArray): ByteArray {
            if (isLost) throw AEADBadTagException("The key was replaced")
            return payload
        }
    }

    private class FakePendingMessages : PendingMessageCounter {
        var count = 0
        var isCancelled = false

        override fun count() = count

        override fun cancelAll() {
            isCancelled = true
            count = 0
        }
    }
}
