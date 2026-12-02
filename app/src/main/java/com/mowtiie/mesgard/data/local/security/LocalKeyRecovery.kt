package com.mowtiie.mesgard.data.local.security

import android.content.Context
import android.util.Log
import androidx.work.WorkManager
import com.mowtiie.mesgard.data.attachment.ATTACHMENT_DIRECTORY
import com.mowtiie.mesgard.data.attachment.PLAIN_ATTACHMENT_DIRECTORY
import com.mowtiie.mesgard.data.attachment.SHARED_ATTACHMENT_DIRECTORY
import com.mowtiie.mesgard.data.avatar.AVATAR_DIRECTORY
import com.mowtiie.mesgard.data.avatar.AVATAR_WORKING_DIRECTORY
import com.mowtiie.mesgard.data.local.MesgardDatabase
import com.mowtiie.mesgard.data.work.SEND_MESSAGES_TAG
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.GeneralSecurityException
import java.security.ProviderException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal const val PASSPHRASE_FILE_NAME = "database.key"
internal const val SESSION_FILE_NAME = "session.bin"
internal const val KEY_RECOVERY_FILE = "key_recovery"
private const val KEY_CONFIRMED = "erasure_confirmed"
private const val KEY_NOTICE = "restored_notice"
private const val TAG = "LocalKeyRecovery"

/** Thrown when the data on the phone cannot be read and the person has not yet agreed to erase it. */
internal class LocalDataUnreadableException : IllegalStateException("The local data cannot be read")

/** How many messages are still waiting to be sent from this phone. */
internal interface PendingMessageCounter {
    fun count(): Int

    fun cancelAll()
}

/**
 * The Keystore key that protects the database passphrase and the session can be lost, for example when the phone is
 * restored from a backup or its screen lock is reset. What it protected can never be read again, so it is erased and
 * fetched again from the server after signing in. When messages that were never sent would be lost, the person is
 * asked first, because the server does not have them.
 */
@Singleton
internal class LocalKeyRecovery @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cipher: SecretCipher,
    private val pendingMessages: PendingMessageCounter,
) {
    private val preferences = context.getSharedPreferences(KEY_RECOVERY_FILE, Context.MODE_PRIVATE)
    private val mutableRestoredNotice = MutableStateFlow(preferences.getBoolean(KEY_NOTICE, false))

    /** True after local data was erased because it could not be read, until the person has been told. */
    val restoredNotice: StateFlow<Boolean> = mutableRestoredNotice.asStateFlow()

    fun isKeyLost(): Boolean {
        val passphrase = File(context.noBackupFilesDir, PASSPHRASE_FILE_NAME)
        if (!passphrase.exists()) return false
        return try {
            EncryptedFile(passphrase, cipher).read()
            false
        } catch (exception: GeneralSecurityException) {
            Log.w(TAG, "The key that protects the local data is lost", exception)
            true
        } catch (exception: ProviderException) {
            Log.w(TAG, "The key that protects the local data is lost", exception)
            true
        }
    }

    fun pendingMessageCount(): Int = pendingMessages.count()

    /** Messages that were never sent would be lost, so the person has to agree first. */
    fun requiresConfirmation(): Boolean = !preferences.getBoolean(KEY_CONFIRMED, false) && pendingMessageCount() > 0

    fun confirmErasure() {
        preferences.edit().putBoolean(KEY_CONFIRMED, true).apply()
    }

    /** Erases what cannot be read. Throws [LocalDataUnreadableException] while the person has not agreed. */
    fun ensureReadable() {
        if (!isKeyLost()) return
        if (requiresConfirmation()) throw LocalDataUnreadableException()
        recover()
    }

    fun onNoticeShown() {
        preferences.edit().putBoolean(KEY_NOTICE, false).apply()
        mutableRestoredNotice.value = false
    }

    private fun recover() {
        pendingMessages.cancelAll()
        deleteLocalFiles(context)
        File(context.noBackupFilesDir, PASSPHRASE_FILE_NAME).delete()
        File(context.noBackupFilesDir, SESSION_FILE_NAME).delete()
        context.deleteDatabase(MesgardDatabase.NAME)
        preferences.edit().putBoolean(KEY_NOTICE, true).putBoolean(KEY_CONFIRMED, false).apply()
        mutableRestoredNotice.value = true
    }
}

/** The files that hold what the phone stores of the conversations. */
internal fun deleteLocalFiles(context: Context) {
    File(context.noBackupFilesDir, ATTACHMENT_DIRECTORY).deleteRecursively()
    File(context.noBackupFilesDir, AVATAR_DIRECTORY).deleteRecursively()
    File(context.cacheDir, SHARED_ATTACHMENT_DIRECTORY).deleteRecursively()
    File(context.cacheDir, AVATAR_WORKING_DIRECTORY).deleteRecursively()
    File(context.cacheDir, PLAIN_ATTACHMENT_DIRECTORY).deleteRecursively()
}

internal class WorkManagerPendingMessageCounter @Inject constructor(@ApplicationContext private val context: Context) :
    PendingMessageCounter {
    override fun count(): Int = WorkManager.getInstance(context)
        .getWorkInfosByTag(SEND_MESSAGES_TAG)
        .get()
        .count { !it.state.isFinished }

    override fun cancelAll() {
        WorkManager.getInstance(context).cancelAllWork()
    }
}
