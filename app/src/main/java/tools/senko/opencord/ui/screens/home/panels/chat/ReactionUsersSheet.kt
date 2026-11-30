package tools.senko.opencord.ui.screens.home.panels.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import org.koin.compose.koinInject
import tools.senko.opencord.R
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.domain.emoji.DomainUnicodeEmoji
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.domain.user.toDomain
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize

/** Who reacted to a message with [emoji], from long-pressing the reaction */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReactionUsersSheet(
    channelId: Long,
    messageId: Long,
    emoji: DomainEmoji,
    onUserClick: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val api: DiscordApiService = koinInject()
    var users by remember { mutableStateOf<List<DomainUser>?>(null) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(channelId, messageId, emoji) {
        try {
            users = api.getReactionUsers(channelId, messageId, emoji).map { it.toDomain() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            when (emoji) {
                is DomainUnicodeEmoji -> Text(emoji.emoji, fontSize = 24.sp)
                is DomainGuildEmoji -> OCImage(url = emoji.url, size = OCSize(64, 64), modifier = Modifier.size(28.dp))
                else -> {}
            }
            Text(stringResource(R.string.reactions_title), style = MaterialTheme.typography.titleLarge)
        }
        val list = users
        when {
            failed -> Text(
                text = stringResource(R.string.reactions_load_error),
                modifier = Modifier.padding(24.dp),
            )
            list == null -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.heightIn(max = 480.dp),
            ) {
                items(list, key = { it.id }) { user ->
                    ListItem(
                        headlineContent = { Text(user.displayName) },
                        supportingContent = { Text(user.username) },
                        leadingContent = {
                            OCImage(
                                url = user.avatarUrl,
                                size = OCSize(100, 100),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(40.dp).clip(CircleShape),
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                        modifier = Modifier.clickable { onUserClick(user.id) },
                    )
                }
            }
        }
    }
}
