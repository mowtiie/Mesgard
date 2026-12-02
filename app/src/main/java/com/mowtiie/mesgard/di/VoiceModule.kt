package com.mowtiie.mesgard.di

import com.mowtiie.mesgard.data.OfflineFirstVoiceMessageSender
import com.mowtiie.mesgard.data.RemoteVoiceMessageRulesRepository
import com.mowtiie.mesgard.data.remote.SupabaseVoiceMessageRulesRemoteSource
import com.mowtiie.mesgard.data.remote.VoiceMessageRulesRemoteSource
import com.mowtiie.mesgard.data.voice.AndroidAudioFocus
import com.mowtiie.mesgard.data.voice.AndroidHeadphoneUnplugMonitor
import com.mowtiie.mesgard.data.voice.AudioCapture
import com.mowtiie.mesgard.data.voice.AudioFocus
import com.mowtiie.mesgard.data.voice.DefaultVoicePlayer
import com.mowtiie.mesgard.data.voice.DefaultVoiceRecorder
import com.mowtiie.mesgard.data.voice.HeadphoneUnplugMonitor
import com.mowtiie.mesgard.data.voice.MediaPlayerEngine
import com.mowtiie.mesgard.data.voice.MediaRecorderCapture
import com.mowtiie.mesgard.data.voice.PlaybackEngine
import com.mowtiie.mesgard.domain.repository.VoiceMessageRulesRepository
import com.mowtiie.mesgard.domain.repository.VoiceMessageSender
import com.mowtiie.mesgard.domain.voice.VoicePlayer
import com.mowtiie.mesgard.domain.voice.VoiceRecorder
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class VoiceModule {
    @Binds
    abstract fun bindVoiceRecorder(recorder: DefaultVoiceRecorder): VoiceRecorder

    @Binds
    abstract fun bindAudioCapture(capture: MediaRecorderCapture): AudioCapture

    @Binds
    abstract fun bindAudioFocus(focus: AndroidAudioFocus): AudioFocus

    @Binds
    abstract fun bindVoicePlayer(player: DefaultVoicePlayer): VoicePlayer

    @Binds
    abstract fun bindPlaybackEngine(engine: MediaPlayerEngine): PlaybackEngine

    @Binds
    abstract fun bindHeadphoneUnplugMonitor(monitor: AndroidHeadphoneUnplugMonitor): HeadphoneUnplugMonitor

    @Binds
    abstract fun bindVoiceMessageSender(sender: OfflineFirstVoiceMessageSender): VoiceMessageSender

    @Binds
    abstract fun bindVoiceMessageRulesRemoteSource(
        source: SupabaseVoiceMessageRulesRemoteSource,
    ): VoiceMessageRulesRemoteSource

    @Binds
    abstract fun bindVoiceMessageRulesRepository(
        repository: RemoteVoiceMessageRulesRepository,
    ): VoiceMessageRulesRepository
}
