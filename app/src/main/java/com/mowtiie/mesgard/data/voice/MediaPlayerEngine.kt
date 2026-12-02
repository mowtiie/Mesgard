package com.mowtiie.mesgard.data.voice

import android.media.AudioAttributes
import android.media.MediaDataSource
import android.media.MediaPlayer
import android.media.PlaybackParams
import java.io.IOException
import javax.inject.Inject

internal class MediaPlayerEngine @Inject constructor() : PlaybackEngine {
    private var player: MediaPlayer? = null

    override fun prepare(recording: ByteArray, onCompleted: () -> Unit, onError: () -> Unit) {
        val created = MediaPlayer()
        player = created
        try {
            created.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            created.setDataSource(InMemoryDataSource(recording))
            created.setOnCompletionListener { onCompleted() }
            created.setOnErrorListener { _, _, _ ->
                onError()
                true
            }
            created.prepare()
        } catch (exception: IllegalArgumentException) {
            throw IOException("The recording cannot be decoded", exception)
        } catch (exception: IllegalStateException) {
            throw IOException("The recording cannot be decoded", exception)
        }
    }

    override fun start(speed: Float) {
        player?.apply {
            playbackParams = PlaybackParams().setSpeed(speed)
            start()
        }
    }

    override fun pause() {
        player?.pause()
    }

    override fun seekTo(positionMs: Long) {
        player?.seekTo(positionMs.toInt())
    }

    override fun setSpeed(speed: Float) {
        player?.let { it.playbackParams = PlaybackParams().setSpeed(speed) }
    }

    override fun positionMs(): Long = player?.currentPosition?.toLong() ?: 0

    override fun release() {
        player?.release()
        player = null
    }
}

private class InMemoryDataSource(private val bytes: ByteArray) : MediaDataSource() {
    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (position >= bytes.size) return END_OF_DATA
        val count = minOf(size, bytes.size - position.toInt())
        System.arraycopy(bytes, position.toInt(), buffer, offset, count)
        return count
    }

    override fun getSize(): Long = bytes.size.toLong()

    override fun close() = Unit

    private companion object {
        const val END_OF_DATA = -1
    }
}
