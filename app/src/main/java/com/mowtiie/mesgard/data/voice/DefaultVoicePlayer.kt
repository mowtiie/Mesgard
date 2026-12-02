package com.mowtiie.mesgard.data.voice

import com.mowtiie.mesgard.data.attachment.AttachmentVault
import com.mowtiie.mesgard.di.ApplicationScope
import com.mowtiie.mesgard.domain.voice.PlaybackState
import com.mowtiie.mesgard.domain.voice.VoicePlayer
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val POSITION_INTERVAL_MS = 100L

/**
 * The recording is decrypted into memory and played from there, so no readable copy is written to the disk. All state
 * changes happen under one lock, because the screen, the audio focus and the engine call in from different threads.
 */
@Singleton
internal class DefaultVoicePlayer @Inject constructor(
    private val engineFactory: Provider<PlaybackEngine>,
    private val focus: AudioFocus,
    private val unplugMonitor: HeadphoneUnplugMonitor,
    private val vault: AttachmentVault,
    @ApplicationScope private val scope: CoroutineScope,
) : VoicePlayer {
    private val mutableState = MutableStateFlow(PlaybackState())
    private val lock = Any()
    private var engine: PlaybackEngine? = null
    private var ticker: Job? = null

    override val state: StateFlow<PlaybackState> = mutableState.asStateFlow()

    override suspend fun play(attachmentId: String, localPath: String) {
        val isLoaded = synchronized(lock) { engine != null && mutableState.value.attachmentId == attachmentId }
        if (isLoaded) {
            synchronized(lock) { resume() }
            return
        }
        val recording = try {
            withContext(Dispatchers.IO) { vault.readPlain(File(localPath)) }
        } catch (_: IOException) {
            return synchronized(lock) { mutableState.markFailed(attachmentId) }
        }
        synchronized(lock) { load(attachmentId, recording) }
    }

    override fun pause() {
        synchronized(lock) { suspendPlayback() }
    }

    override fun seekTo(positionMs: Long) {
        synchronized(lock) {
            engine?.seekTo(positionMs)
            mutableState.update { it.copy(positionMs = positionMs) }
        }
    }

    override fun cycleSpeed() {
        synchronized(lock) {
            val speed = mutableState.value.speed.next()
            mutableState.update { it.copy(speed = speed) }
            if (mutableState.value.isPlaying) engine?.setSpeed(speed.factor)
        }
    }

    override fun stop() {
        synchronized(lock) {
            suspendPlayback()
            engine?.release()
            engine = null
            mutableState.update { PlaybackState(speed = it.speed) }
        }
    }

    private fun load(attachmentId: String, recording: ByteArray) {
        stop()
        val created = engineFactory.get()
        try {
            created.prepare(
                recording,
                onCompleted = ::onCompleted,
                onError = { synchronized(lock) { stop().also { mutableState.markFailed(attachmentId) } } },
            )
        } catch (_: IOException) {
            created.release()
            return mutableState.markFailed(attachmentId)
        }
        engine = created
        mutableState.update { it.copy(attachmentId = attachmentId, positionMs = 0, isFailed = false) }
        resume()
    }

    private fun resume() {
        val current = engine ?: return
        if (!focus.request(onLost = ::pause)) return
        unplugMonitor.start(onUnplugged = ::pause)
        current.start(mutableState.value.speed.factor)
        mutableState.update { it.copy(isPlaying = true) }
        ticker?.cancel()
        ticker = scope.launch { trackPosition() }
    }

    private fun suspendPlayback() {
        ticker?.cancel()
        ticker = null
        if (!mutableState.value.isPlaying) return
        engine?.pause()
        mutableState.update { it.copy(isPlaying = false, positionMs = engine?.positionMs() ?: it.positionMs) }
        unplugMonitor.stop()
        focus.abandon()
    }

    private fun onCompleted() {
        synchronized(lock) {
            suspendPlayback()
            engine?.seekTo(0)
            mutableState.update { it.copy(isPlaying = false, positionMs = 0) }
        }
    }

    private suspend fun trackPosition() {
        while (true) {
            delay(POSITION_INTERVAL_MS)
            synchronized(lock) {
                val position = engine?.positionMs() ?: return
                mutableState.update { it.copy(positionMs = position) }
            }
        }
    }
}

private fun MutableStateFlow<PlaybackState>.markFailed(attachmentId: String) {
    update { it.copy(attachmentId = attachmentId, isFailed = true, isPlaying = false) }
}
