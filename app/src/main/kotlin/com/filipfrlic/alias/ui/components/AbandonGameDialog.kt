package com.filipfrlic.alias.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.filipfrlic.alias.R
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme

/**
 * Confirmation for leaving a game in progress, shared by every mid-game screen that can be backed
 * out of (the turn intro and the round itself). Abandoning throws the whole match away, so the two
 * screens must ask the exact same question the exact same way — hence one composable rather than a
 * copy per screen.
 *
 * [onConfirm] abandons; [onDismiss] covers both the "Ne" button and a tap outside the dialog.
 */
@Composable
fun AbandonGameDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AliasColors.Surface,
        title = {
            Text(
                text = stringResource(R.string.abandon_title),
                // The display face: this is a question the players have to actually notice.
                style = MaterialTheme.typography.titleLarge,
                color = AliasColors.OnBackground,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.abandon_message),
                style = MaterialTheme.typography.bodyMedium,
                color = AliasColors.Muted,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                // The destructive choice wears the skip colour, so it never reads as the safe one.
                Text(text = stringResource(R.string.abandon_confirm), color = AliasColors.Skip)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.abandon_cancel), color = AliasColors.OnBackground)
            }
        },
    )
}

@Preview
@Composable
private fun AbandonGameDialogPreview() {
    AliasTheme {
        AbandonGameDialog(onConfirm = {}, onDismiss = {})
    }
}
