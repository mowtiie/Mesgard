package com.mowtiie.mesgard.domain.voice

internal const val VOICE_MESSAGE_MIME_TYPE = "audio/mp4"
internal const val VOICE_MESSAGE_FILE_NAME = "voice-message.m4a"
internal const val VOICE_MESSAGE_MAX_DURATION_MS = 300_000L
internal const val VOICE_MESSAGE_MIN_DURATION_MS = 1_000L
internal const val WAVEFORM_SAMPLE_COUNT = 64
internal const val WAVEFORM_MAX_LEVEL = 100

/** A finished recording that waits in the cache until it is sent or deleted. */
internal data class VoiceRecording(val id: String, val filePath: String, val durationMs: Long, val waveform: List<Int>)
