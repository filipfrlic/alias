package com.filipfrlic.alias.ui.share

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import com.filipfrlic.alias.domain.model.Team

private const val PLAY_URL = "https://play.google.com/store/apps/details?id=com.filipfrlic.alias"

/** Where a shared link was shared from; becomes `utm_campaign`. */
enum class ShareCampaign(val tag: String) { Invite("invite"), Result("result") }

/**
 * The Play Store link with UTM tags in Play's `referrer` parameter. Play Console reports installs
 * per tag under "Tracked channels (UTM)" — the only attribution there is, since the app itself
 * sends nothing anywhere. The QR code has its own `utm_medium=qr` (see scripts/make_qr.py).
 */
fun playLink(campaign: ShareCampaign): String =
    "$PLAY_URL&referrer=utm_source%3Dapp%26utm_medium%3Dshare%26utm_campaign%3D${campaign.tag}"

/** One line per team, best first: "🦊 Lisice – 52". */
fun scoreLines(teams: List<Team>): String =
    teams.sortedByDescending { it.score }.joinToString("\n") { "${it.emoji} ${it.name} – ${it.score}" }

/**
 * Hands [text] to the system share sheet (WhatsApp, Viber, Messenger, SMS …). The chooser is
 * forced so a "default app" picked once never swallows the choice.
 */
fun Context.shareText(text: String, chooserTitle: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        startActivity(Intent.createChooser(send, chooserTitle))
    } catch (_: ActivityNotFoundException) {
        // No app can take plain text: nothing sensible to do, and nothing worth crashing over.
    }
}
