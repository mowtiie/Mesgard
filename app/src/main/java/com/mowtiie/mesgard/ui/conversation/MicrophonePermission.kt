package com.mowtiie.mesgard.ui.conversation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/** Starts a recording when the microphone permission is granted, asking for it the first time. */
@Composable
internal fun rememberRecordingStarter(onGranted: () -> Unit, onDenied: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) onGranted() else onDenied()
    }
    return remember(context, launcher, onGranted) {
        {
            val isGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (isGranted) onGranted() else launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}
