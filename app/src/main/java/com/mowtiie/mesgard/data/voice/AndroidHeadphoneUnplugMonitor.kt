package com.mowtiie.mesgard.data.voice

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

internal class AndroidHeadphoneUnplugMonitor @Inject constructor(@ApplicationContext private val context: Context) :
    HeadphoneUnplugMonitor {
    private var receiver: BroadcastReceiver? = null

    override fun start(onUnplugged: () -> Unit) {
        stop()
        val created = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = onUnplugged()
        }
        ContextCompat.registerReceiver(
            context,
            created,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        receiver = created
    }

    override fun stop() {
        receiver?.let(context::unregisterReceiver)
        receiver = null
    }
}
