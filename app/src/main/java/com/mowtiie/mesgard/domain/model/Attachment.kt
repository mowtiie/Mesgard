package com.mowtiie.mesgard.domain.model

import com.mowtiie.mesgard.domain.voice.VOICE_MESSAGE_MIME_TYPE

internal data class Attachment(
    val id: String,
    val messageId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val storagePath: String,
    val localPath: String?,
    val width: Int? = null,
    val height: Int? = null,
    val durationMs: Int? = null,
    val waveform: List<Int> = emptyList(),
) {
    val isImage: Boolean get() = mimeType.startsWith("image/")

    val isGif: Boolean get() = mimeType == "image/gif"

    val isVoiceMessage: Boolean get() = mimeType == VOICE_MESSAGE_MIME_TYPE

    /** Width divided by height, or null when the pixel size is not known. */
    val aspectRatio: Float?
        get() = if (width != null && height != null) width.toFloat() / height else null
}
