package com.mowtiie.mesgard.data.voice

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

private const val SAMPLING_RATE_HZ = 22_050
private const val BIT_RATE = 32_000
private const val CHANNEL_COUNT = 1

/** AAC in an MPEG-4 file works on every supported Android version, which Opus does not. */
internal class MediaRecorderCapture @Inject constructor(@ApplicationContext private val context: Context) :
    AudioCapture {
    private var recorder: MediaRecorder? = null

    override fun start(file: File) {
        val created = newRecorder()
        recorder = created
        created.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioChannels(CHANNEL_COUNT)
            setAudioSamplingRate(SAMPLING_RATE_HZ)
            setAudioEncodingBitRate(BIT_RATE)
            setOutputFile(file.path)
            prepare()
            start()
        }
    }

    override fun maxAmplitude(): Int = recorder?.maxAmplitude ?: 0

    override fun stop() {
        checkNotNull(recorder).stop()
    }

    override fun release() {
        recorder?.release()
        recorder = null
    }

    @Suppress("DEPRECATION")
    private fun newRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
}
