package com.filipfrlic.alias.ui.share

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.filipfrlic.alias.R
import com.filipfrlic.alias.ui.components.GlowButton
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme

private val SheetPadding = 20.dp

/** Big enough to scan from across a table; the white card is the quiet zone scanners need. */
private val QrSize = 220.dp
private val QrQuietZone = 16.dp
private val QrShape = RoundedCornerShape(20.dp)

/**
 * "Pozovi prijatelje": a QR code of the Play Store link for the people sitting at the table, and a
 * share button for everyone else. A party game is played on one phone in front of several people
 * who do not have the app; this is where they get it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InviteSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AliasColors.Surface,
        contentColor = AliasColors.OnBackground,
    ) {
        InviteSheetContent()
    }
}

@Composable
private fun InviteSheetContent() {
    val context = LocalContext.current
    val shareText = stringResource(R.string.invite_share_text, playLink(ShareCampaign.Invite))
    val chooserTitle = stringResource(R.string.share_chooser)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SheetPadding)
            .padding(bottom = SheetPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.invite_friends),
            style = MaterialTheme.typography.headlineMedium,
            color = AliasColors.OnBackground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.invite_scan_hint),
            style = MaterialTheme.typography.bodyLarge,
            color = AliasColors.Muted,
            textAlign = TextAlign.Center,
        )
        Box(
            modifier = Modifier
                .background(Color.White, QrShape)
                .padding(QrQuietZone),
        ) {
            Image(
                painter = painterResource(R.drawable.qr_play_store),
                contentDescription = stringResource(R.string.cd_qr),
                modifier = Modifier.size(QrSize),
            )
        }
        GlowButton(
            text = stringResource(R.string.share_link),
            onClick = { context.shareText(shareText, chooserTitle) },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1233, widthDp = 360)
@Composable
private fun InviteSheetContentPreview() {
    AliasTheme { InviteSheetContent() }
}
