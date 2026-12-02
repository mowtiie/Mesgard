package com.mowtiie.mesgard.domain.voice

import kotlinx.coroutines.flow.StateFlow

private const val FAST_FACTOR = 1.5f
private const val FASTER_FACTOR = 2f

internal enum class PlaybackSpeed(val factor: Float) {
    NORMAL(1f),
    FAST(FAST_FACTOR),
    FASTER(FASTER_FACTOR),
    ;

    fun next(): PlaybackSpeed = entries[(ordinal + 1) % entries.size]
}

/** [attachmentId] is the voice message that is loaded, if any. [isFailed] means it could not be played. */
internal data class PlaybackState(
    val attachmentId: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val speed: PlaybackSpeed = PlaybackSpeed.NORMAL,
    val isFailed: Boolean = false,
)

/** Plays one voice message at a time. Starting another stops the first. */
internal interface VoicePlayer {
    val state: StateFlow<PlaybackState>

    /** Starts the voice message, or continues it when it is the one that is loaded. */
    suspend fun play(attachmentId: String, localPath: String)

    fun pause()

    fun seekTo(positionMs: Long)

    fun cycleSpeed()

    /** Stops and forgets the loaded voice message. */
    fun stop()
}
