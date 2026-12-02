package com.mowtiie.mesgard.ui.conversation

import androidx.annotation.StringRes
import com.mowtiie.mesgard.R

@StringRes
internal fun ConversationError.messageResource(): Int = when (this) {
    ConversationError.NETWORK_UNAVAILABLE -> R.string.refresh_error_network_unavailable
    ConversationError.UNKNOWN -> R.string.refresh_error_unknown
    ConversationError.TOO_MANY_PINS -> R.string.pin_error_too_many
    ConversationError.MESSAGE_TOO_LONG -> R.string.conversation_error_message_too_long
    ConversationError.NOT_SIGNED_IN -> R.string.conversation_error_not_signed_in
    ConversationError.CONVERSATION_UNAVAILABLE -> R.string.conversation_error_unavailable
    ConversationError.TOO_MANY_ATTACHMENTS -> R.string.conversation_error_too_many_attachments
    ConversationError.ATTACHMENT_TOO_LARGE -> R.string.conversation_error_attachment_too_large
    ConversationError.ATTACHMENT_TYPE_NOT_ALLOWED -> R.string.conversation_error_attachment_type
    ConversationError.ATTACHMENT_UNREADABLE -> R.string.conversation_error_attachment_unreadable
    ConversationError.DOWNLOAD_NETWORK_UNAVAILABLE -> R.string.conversation_error_download_network_unavailable
    ConversationError.DOWNLOAD_UNKNOWN -> R.string.conversation_error_download_unknown
    ConversationError.VOICE_RECORDING_UNAVAILABLE,
    ConversationError.VOICE_RECORDING_TOO_SHORT,
    ConversationError.MICROPHONE_PERMISSION_DENIED,
    -> voiceMessageResource()
}

@StringRes
private fun ConversationError.voiceMessageResource(): Int = when (this) {
    ConversationError.VOICE_RECORDING_TOO_SHORT -> R.string.voice_message_error_too_short
    ConversationError.MICROPHONE_PERMISSION_DENIED -> R.string.voice_message_error_microphone_denied
    else -> R.string.voice_message_error_unavailable
}
