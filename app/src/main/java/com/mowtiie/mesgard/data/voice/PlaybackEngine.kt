package com.mowtiie.mesgard.data.voice

/** The decoder and the speaker, kept thin so the playback rules can be tested without Android. */
internal interface PlaybackEngine {
    /** Loads the recording. Throws [java.io.IOException] when it cannot be decoded. */
    fun prepare(recording: ByteArray, onCompleted: () -> Unit, onError: () -> Unit)

    fun start(speed: Float)

    fun pause()

    fun seekTo(positionMs: Long)

    fun setSpeed(speed: Float)

    fun positionMs(): Long

    fun release()
}

/** Reports when headphones are unplugged, so the sound does not suddenly play from the speaker. */
internal interface HeadphoneUnplugMonitor {
    fun start(onUnplugged: () -> Unit)

    fun stop()
}
