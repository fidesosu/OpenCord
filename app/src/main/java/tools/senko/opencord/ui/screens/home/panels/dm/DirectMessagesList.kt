package tools.senko.opencord.ui.screens.home.panels.dm

import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import tools.senko.opencord.store.DomainPresence
import tools.senko.opencord.ui.components.indicator.StatusBadge
import tools.senko.opencord.ui.screens.profile.activityText
import tools.senko.opencord.ui.components.indicator.MentionCountBadge
import tools.senko.opencord.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tools.senko.opencord.domain.channel.DomainPrivateChannel
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.ActionSheet
import tools.senko.opencord.ui.components.SheetAction
import tools.senko.opencord.ui.components.rememberNotificationMenu
import tools.senko.opencord.manager.ClipboardManager
import tools.senko.opencord.manager.ToastManager
import org.koin.compose.koinInject
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.viewmodel.DirectMessagesViewModel

@Composable
fun DirectMessagesList(
    onChannelSelect: () -> Unit,
    viewModel: DirectMessagesViewModel,
    modifier: Modifier = Modifier,
) {
    val clipboard: ClipboardManager = koinInject()
    val toasts: ToastManager = koinInject()
    val developerMode = tools.senko.opencord.ui.util.rememberDeveloperMode()
    var menuFor by remember { mutableStateOf<DomainPrivateChannel?>(null) }
    val notificationMenu = rememberNotificationMenu()
    notificationMenu.Sheets()
    menuFor?.let { channel ->
        ActionSheet(
            title = channel.name,
            onDismiss = { menuFor = null },
            actions = listOf(
                SheetAction(stringResource(R.string.channel_action_mark_read), R.drawable.ic_mark_unread) {
                    viewModel.markRead(channel)
                },
            ) + notificationMenu.menuActions(null, channel.id, channel.name) + listOfNotNull(
                // IDs are for developers: only with Discord's developer mode on, like the official app
                if (developerMode) {
                    SheetAction(stringResource(R.string.channel_action_copy_id), R.drawable.ic_file_copy) {
                        clipboard.setText(channel.id.toString())
                        toasts.showToast(R.string.toast_copied_id)
                    }
                } else null,
                SheetAction(
                    label = stringResource(if (channel.isGroup) R.string.dm_action_leave_group else R.string.dm_action_close),
                    icon = if (channel.isGroup) R.drawable.ic_leave else R.drawable.ic_cancel,
                    destructive = channel.isGroup,
                ) {
                    viewModel.close(channel)
                },
            ),
        )
    }

    CompositionLocalProvider(LocalAbsoluteTonalElevation provides 1.dp) {
        Surface(
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item(key = "header") {
                    Text(
                        text = stringResource(R.string.dms_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }

                if (viewModel.channels.isEmpty() && !viewModel.loaded) {
                    items(PLACEHOLDER_ROWS, key = { "placeholder$it" }) {
                        DirectMessagePlaceholder(modifier = Modifier.padding(horizontal = 8.dp))
                    }
                } else if (viewModel.channels.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = stringResource(R.string.dms_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }

                items(viewModel.channels, key = { it.id }) { channel ->
                    // The maps behind these change with anyone's presence or any read state; the
                    // row only redraws when its own answer does
                    val unread by remember(channel) { derivedStateOf { viewModel.isUnread(channel) } }
                    val mentionCount by remember(channel) { derivedStateOf { viewModel.mentionCount(channel) } }
                    val presence by remember(channel) { derivedStateOf { viewModel.presenceOf(channel) } }
                    DirectMessageItem(
                        channel = channel,
                        selected = channel.id == viewModel.selectedChannelId,
                        unread = unread,
                        mentionCount = mentionCount,
                        presence = presence,
                        onClick = {
                            viewModel.selectChannel(channel.id)
                            onChannelSelect()
                        },
                        onLongClick = { menuFor = channel },
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DirectMessageItem(
    channel: DomainPrivateChannel,
    selected: Boolean,
    unread: Boolean,
    mentionCount: Int,
    presence: DomainPresence?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        tonalElevation = if (selected) 5.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val avatarModifier = Modifier
                .size(36.dp)
                .clip(CircleShape)

            Box {
            if (channel.iconUrl != null) {
                OCImage(
                    url = channel.iconUrl,
                    size = OCSize(100, 100),
                    contentScale = ContentScale.Crop,
                    modifier = avatarModifier,
                )
            } else {
                Surface(
                    modifier = avatarModifier,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = channel.name.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
            presence?.status?.let { status ->
                StatusBadge(
                    status = status,
                    modifier = Modifier.align(Alignment.BottomEnd).size(13.dp),
                )
            }
            }

            // Read conversations are muted, like read channels in the channel list
            val emphasized = unread || selected
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (unread) FontWeight.Bold else null,
                    color = if (emphasized) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (channel.isGroup) {
                    Text(
                        text = stringResource(R.string.dms_group_members, channel.recipients.size + 1),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else activityText(presence)?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (mentionCount > 0) {
                MentionCountBadge(mentionCount = mentionCount)
            }
        }
    }
}

private const val PLACEHOLDER_ROWS = 8

/** A row's shape while the DMs load: an avatar and a name, shimmering */
@Composable
private fun DirectMessagePlaceholder(modifier: Modifier = Modifier) {
    val shimmer = rememberShimmer(shimmerBounds = ShimmerBounds.View)
    val color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    // Names of different lengths, so it reads as a list rather than a pattern
    val nameFraction = remember { listOf(0.35f, 0.5f, 0.6f, 0.45f).random() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .shimmer(shimmer)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(color),
        )
        Box(
            Modifier
                .fillMaxWidth(nameFraction)
                .height(14.dp)
                .clip(MaterialTheme.shapes.small)
                .background(color),
        )
    }
}
