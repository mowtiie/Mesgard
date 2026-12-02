package com.mowtiie.mesgard.di

import com.mowtiie.mesgard.data.attachment.AesGcmContentCipher
import com.mowtiie.mesgard.data.attachment.ContentCipher
import com.mowtiie.mesgard.data.local.security.KeystoreSecretCipher
import com.mowtiie.mesgard.data.local.security.PendingMessageCounter
import com.mowtiie.mesgard.data.local.security.SecretCipher
import com.mowtiie.mesgard.data.local.security.WorkManagerPendingMessageCounter
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object SecurityModule {
    @Provides
    @Singleton
    fun provideSecretCipher(): SecretCipher = KeystoreSecretCipher()

    @Provides
    fun providePendingMessageCounter(counter: WorkManagerPendingMessageCounter): PendingMessageCounter = counter

    @Provides
    @Singleton
    fun provideContentCipher(): ContentCipher = AesGcmContentCipher()
}
