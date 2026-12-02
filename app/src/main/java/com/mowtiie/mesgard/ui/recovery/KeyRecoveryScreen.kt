package com.mowtiie.mesgard.ui.recovery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mowtiie.mesgard.R

private val ScreenPadding = 24.dp
private val ItemSpacing = 16.dp

/** Shown before anything is erased, because messages that were never sent cannot be fetched from the server. */
@Composable
internal fun KeyRecoveryScreen(
    pendingMessageCount: Int,
    onEraseClicked: () -> Unit,
    onNotNowClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.fillMaxSize().padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(ItemSpacing, Alignment.CenterVertically),
        ) {
            Text(stringResource(R.string.key_recovery_title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.key_recovery_message), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = pluralStringResource(R.plurals.key_recovery_pending, pendingMessageCount, pendingMessageCount),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
            )
            Button(onClick = onEraseClicked, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.key_recovery_erase))
            }
            TextButton(onClick = onNotNowClicked, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.key_recovery_not_now))
            }
        }
    }
}

/** Tells the person, after the fact, that local data was erased and will be fetched again. */
@Composable
internal fun KeyRecoveryNotice(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.key_recovery_notice_title)) },
        text = { Text(stringResource(R.string.key_recovery_notice_message)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
