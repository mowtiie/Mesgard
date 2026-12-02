package com.mowtiie.mesgard.di

import android.content.Context
import androidx.room.Room
import com.mowtiie.mesgard.data.local.AttachmentDao
import com.mowtiie.mesgard.data.local.ContactDao
import com.mowtiie.mesgard.data.local.ConversationDao
import com.mowtiie.mesgard.data.local.GroupDao
import com.mowtiie.mesgard.data.local.MesgardDatabase
import com.mowtiie.mesgard.data.local.MessageDao
import com.mowtiie.mesgard.data.local.ProfileDao
import com.mowtiie.mesgard.data.local.security.DatabaseKeyMigrator
import com.mowtiie.mesgard.data.local.security.DatabasePassphraseProvider
import com.mowtiie.mesgard.data.local.security.EncryptedFile
import com.mowtiie.mesgard.data.local.security.LocalKeyRecovery
import com.mowtiie.mesgard.data.local.security.PASSPHRASE_FILE_NAME
import com.mowtiie.mesgard.data.local.security.SecretCipher
import com.mowtiie.mesgard.data.local.security.SqlCipherDatabaseKeyring
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

private const val SQLCIPHER_LIBRARY = "sqlcipher"

@Module
@InstallIn(SingletonComponent::class)
internal object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabasePassphraseProvider(
        @ApplicationContext context: Context,
        cipher: SecretCipher,
    ): DatabasePassphraseProvider =
        DatabasePassphraseProvider(EncryptedFile(File(context.noBackupFilesDir, PASSPHRASE_FILE_NAME), cipher))

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        passphraseProvider: DatabasePassphraseProvider,
        keyRecovery: LocalKeyRecovery,
    ): MesgardDatabase {
        System.loadLibrary(SQLCIPHER_LIBRARY)
        keyRecovery.ensureReadable()
        val key = DatabaseKeyMigrator(SqlCipherDatabaseKeyring())
            .prepare(context.getDatabasePath(MesgardDatabase.NAME), passphraseProvider.getOrCreate())
        return Room.databaseBuilder(context, MesgardDatabase::class.java, MesgardDatabase.NAME)
            .openHelperFactory(SupportOpenHelperFactory(key))
            .build()
    }

    @Provides
    fun provideConversationDao(database: MesgardDatabase): ConversationDao = database.conversationDao()

    @Provides
    fun provideContactDao(database: MesgardDatabase): ContactDao = database.contactDao()

    @Provides
    fun provideGroupDao(database: MesgardDatabase): GroupDao = database.groupDao()

    @Provides
    fun provideProfileDao(database: MesgardDatabase): ProfileDao = database.profileDao()

    @Provides
    fun provideMessageDao(database: MesgardDatabase): MessageDao = database.messageDao()

    @Provides
    fun provideAttachmentDao(database: MesgardDatabase): AttachmentDao = database.attachmentDao()
}
