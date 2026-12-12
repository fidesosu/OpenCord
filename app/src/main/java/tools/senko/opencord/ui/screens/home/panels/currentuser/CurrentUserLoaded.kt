package tools.senko.opencord.ui.screens.home.panels.currentuser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.ui.components.emoji.EmojiGlyph
import tools.senko.opencord.R
import tools.senko.opencord.domain.usersettings.DomainCustomStatus
import tools.senko.opencord.domain.usersettings.DomainUserStatus
import tools.senko.opencord.ui.components.OCBadgeBox
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.indicator.UserStatusIcon
import tools.senko.opencord.ui.util.ifNotNullComposable

@Composable
fun CurrentUserLoaded(
    onSettingsClick: () -> Unit,
    avatarUrl: String,
    username: String,
    discriminator: String,
    status: DomainUserStatus?,
    isStreaming: Boolean,
    customStatus: DomainCustomStatus?,
    customStatusEmoji: DomainEmoji?,
) {
    CurrentUserContent(
        avatar = {
            OCBadgeBox(
                badge = status.ifNotNullComposable { userStatus ->
                    UserStatusIcon(
                        modifier = Modifier.size(10.dp),
                        isStreaming = isStreaming,
                        userStatus = userStatus,
                    )
                },
            ) {
                OCImage(
                    url = avatarUrl,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape),
                )
            }
        },
        username = { Text(username) },
        discriminator = { Text(discriminator) },
        // Emoji-only statuses still show, as just the emoji
        customStatus = if (customStatus?.text != null || customStatusEmoji != null) {
            {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    customStatusEmoji?.let { EmojiGlyph(emoji = it, size = 14.dp) }
                    customStatus?.text?.let {
                        Text(text = it, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        } else null,
        buttons = {
            IconButton(onClick = onSettingsClick) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = stringResource(R.string.settings_open),
                )
            }
        },
    )
}
