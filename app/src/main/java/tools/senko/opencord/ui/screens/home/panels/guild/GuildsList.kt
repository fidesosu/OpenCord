package tools.senko.opencord.ui.screens.home.panels.guild

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.koin.compose.koinInject
import tools.senko.opencord.manager.ClipboardManager
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.ui.components.ActionSheet
import tools.senko.opencord.ui.components.SheetAction
import tools.senko.opencord.ui.components.InviteSheet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import tools.senko.opencord.ui.components.rememberNotificationMenu
import tools.senko.opencord.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import tools.senko.opencord.ui.viewmodel.GuildsViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun GuildsList(
    onGuildSelect: () -> Unit,
    onDirectMessagesSelect: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GuildsViewModel = koinViewModel(),
) {
    val clipboard: ClipboardManager = koinInject()
    val toasts: ToastManager = koinInject()
    val developerMode = tools.senko.opencord.ui.util.rememberDeveloperMode()
    var menuFor by remember { mutableStateOf<GuildsViewModel.GuildItem.Guild?>(null) }
    var inviteTo by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var leaving by remember { mutableStateOf<Pair<Long, String>?>(null) }
    val notificationMenu = rememberNotificationMenu()
    notificationMenu.Sheets()
    inviteTo?.let { (channelId, name) ->
        InviteSheet(channelId = channelId, title = name, onDismiss = { inviteTo = null })
    }
    leaving?.let { (guildId, name) ->
        AlertDialog(
            onDismissRequest = { leaving = null },
            title = { Text(stringResource(R.string.guild_leave_title, name)) },
            text = { Text(stringResource(R.string.guild_leave_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        leaving = null
                        viewModel.leaveGuild(guildId)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.guild_action_leave)) }
            },
            dismissButton = {
                TextButton(onClick = { leaving = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    menuFor?.let { item ->
        val guild = item.data
        val inviteChannel = remember(guild.id) { viewModel.inviteChannel(guild.id) }
        ActionSheet(
            title = guild.name,
            onDismiss = { menuFor = null },
            actions = listOf(
                SheetAction(stringResource(R.string.guild_action_mark_read), R.drawable.ic_mark_unread) {
                    viewModel.markGuildRead(guild.id)
                },
            ) + listOfNotNull(
                inviteChannel?.let {
                    SheetAction(stringResource(R.string.action_invite_people), R.drawable.ic_person_add) {
                        inviteTo = it to guild.name
                    }
                },
            ) + notificationMenu.menuActions(guild.id, null, guild.name) + listOfNotNull(
                SheetAction(stringResource(R.string.channel_action_copy_link), R.drawable.ic_link) {
                    clipboard.setLink("https://discord.com/channels/${guild.id}")
                    toasts.showToast(R.string.toast_copied_link)
                },
                // IDs are for developers: only with Discord's developer mode on, like the official app
                if (developerMode) {
                    SheetAction(stringResource(R.string.channel_action_copy_id), R.drawable.ic_file_copy) {
                        clipboard.setText(guild.id.toString())
                        toasts.showToast(R.string.toast_copied_id)
                    }
                } else null,
                SheetAction(stringResource(R.string.guild_action_leave), R.drawable.ic_leave, destructive = true) {
                    leaving = guild.id to guild.name
                },
            ),
        )
    }

    when (viewModel.state) {
        GuildsViewModel.State.Loading -> {
            GuildsListLoading(modifier = modifier)
        }
        GuildsViewModel.State.Loaded -> {
            GuildsListLoaded(
                items = viewModel.listItems,
                modifier = modifier,
                directMessagesMentions = viewModel.directMessagesMentions,
                onGuildSelect = {
                    viewModel.selectGuild(it)
                    onGuildSelect()
                },
                onDirectMessagesSelect = {
                    viewModel.selectDirectMessages()
                    onDirectMessagesSelect()
                },
                directMessagesSelected = viewModel.directMessagesSelected,
                onGuildLongClick = { menuFor = it },
                onFolderClick = viewModel::toggleFolder,
            )
        }
        GuildsViewModel.State.Error -> {
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_error),
                    contentDescription = stringResource(R.string.guilds_load_error),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
