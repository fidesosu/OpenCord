package tools.senko.opencord.ui.screens.home.panels.channel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import tools.senko.opencord.R
import org.koin.compose.koinInject
import tools.senko.opencord.manager.ClipboardManager
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.ui.components.ActionSheet
import tools.senko.opencord.ui.components.SheetAction
import tools.senko.opencord.ui.components.InviteSheet
import tools.senko.opencord.ui.components.rememberNotificationMenu
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalAbsoluteTonalElevation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tools.senko.opencord.ui.viewmodel.ChannelsViewModel

@Composable
fun ChannelsList(
    onChannelSelect: () -> Unit,
    viewModel: ChannelsViewModel,
    modifier: Modifier = Modifier,
    lazyListState: LazyListState = rememberLazyListState(),
) {
    val clipboard: ClipboardManager = koinInject()
    val toasts: ToastManager = koinInject()
    val developerMode = tools.senko.opencord.ui.util.rememberDeveloperMode()
    var menuFor by remember { mutableStateOf<ChannelsViewModel.ChannelItemData?>(null) }
    var inviteTo by remember { mutableStateOf<Pair<Long, String>?>(null) }
    val notificationMenu = rememberNotificationMenu()
    notificationMenu.Sheets()
    inviteTo?.let { (channelId, name) ->
        InviteSheet(channelId = channelId, title = "#$name", onDismiss = { inviteTo = null })
    }
    menuFor?.let { item ->
        val channel = item.channel
        ActionSheet(
            title = channel.name,
            onDismiss = { menuFor = null },
            actions = listOf(
                SheetAction(stringResource(R.string.channel_action_mark_read), R.drawable.ic_mark_unread) {
                    viewModel.markChannelRead(channel.id)
                },
            ) + listOfNotNull(
                if (viewModel.canInvite(channel.id)) {
                    SheetAction(stringResource(R.string.action_invite_people), R.drawable.ic_person_add) {
                        inviteTo = channel.id to channel.name
                    }
                } else null,
            ) + notificationMenu.menuActions(channel.guildId, channel.id, channel.name) + listOfNotNull(
                SheetAction(stringResource(R.string.channel_action_copy_link), R.drawable.ic_link) {
                    clipboard.setLink("https://discord.com/channels/${channel.guildId}/${channel.id}")
                    toasts.showToast(R.string.toast_copied_link)
                },
                // IDs are for developers: only with Discord's developer mode on, like the official app
                if (developerMode) {
                    SheetAction(stringResource(R.string.channel_action_copy_id), R.drawable.ic_file_copy) {
                        clipboard.setText(channel.id.toString())
                        toasts.showToast(R.string.toast_copied_id)
                    }
                } else null,
            ),
        )
    }

    CompositionLocalProvider(LocalAbsoluteTonalElevation provides 1.dp) {
        Surface(
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
        ) {
            when (viewModel.state) {
                is ChannelsViewModel.State.Unselected -> {
                    ChannelsListUnselected(
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                is ChannelsViewModel.State.Loading -> {
                    ChannelsListLoading(
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                is ChannelsViewModel.State.Loaded -> {
                    ChannelsListLoaded(
                        modifier = Modifier.fillMaxSize(),
                        onChannelSelect = {
                            viewModel.selectChannel(it)
                            onChannelSelect()
                        },
                        onCategoryClick = {
                            viewModel.toggleCategory(it)
                        },
                        bannerUrl = viewModel.guildBannerUrl,
                        boostLevel = viewModel.guildBoostLevel,
                        guildName = viewModel.guildName,
                        selectedChannelId = viewModel.selectedChannelId,
                        categoryChannels = viewModel.categoryChannels,
                        noCategoryChannels = viewModel.noCategoryChannels,
                        lazyListState = lazyListState,
                        onChannelLongClick = { menuFor = it },
                    )
                }
                is ChannelsViewModel.State.Error -> {

                }
            }
        }
    }
}
