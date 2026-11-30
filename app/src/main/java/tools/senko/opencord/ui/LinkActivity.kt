package tools.senko.opencord.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import org.koin.android.ext.android.inject
import tools.senko.opencord.manager.AccountManager
import tools.senko.opencord.store.ChatNavigator
import tools.senko.opencord.util.DiscordLink
import tools.senko.opencord.util.DiscordLinks

/**
 * Opens discord.com / discord.gg links (from the browser, other apps or a share) in the app:
 * hands them to the chat, then brings the app forward. Has no UI of its own.
 */
class LinkActivity : ComponentActivity() {
    private val accountManager: AccountManager by inject()
    private val navigator: ChatNavigator by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val link = intent?.dataString?.let(DiscordLinks::parse)
        if (accountManager.isLoggedIn && link != null) {
            navigator.openLink(link)
        }

        val target = if (accountManager.isLoggedIn) AppActivity::class.java else LoginActivity::class.java
        startActivity(
            Intent(this, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
        )
        finish()
    }
}

/** Opens a parsed link: a channel or message in the chat, an invite in the invite dialog */
fun ChatNavigator.openLink(link: DiscordLink) {
    when (link) {
        is DiscordLink.Channel -> open(link.guildId ?: ChatNavigator.DIRECT_MESSAGES, link.channelId, link.messageId)
        is DiscordLink.Invite -> showInvite(link.code)
    }
}
