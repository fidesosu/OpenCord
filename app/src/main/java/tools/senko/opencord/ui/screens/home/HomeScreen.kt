package tools.senko.opencord.ui.screens.home

import androidx.compose.runtime.withFrameNanos
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import tools.senko.opencord.ui.navigation.PinsScreenData
import tools.senko.opencord.ui.screens.home.panels.HomeNavButtons
import tools.senko.opencord.ui.screens.home.panels.channel.ChannelsList
import tools.senko.opencord.ui.screens.home.panels.chat.Chat
import tools.senko.opencord.ui.screens.home.panels.currentuser.CurrentUser
import tools.senko.opencord.ui.screens.home.panels.guild.GuildsList
import tools.senko.opencord.ui.screens.home.panels.member.MembersList
import tools.senko.opencord.ui.util.animateCornerBasedShapeAsState
import tools.senko.opencord.ui.viewmodel.ChannelsViewModel
import tools.senko.opencord.ui.viewmodel.ChatViewModel
import tools.senko.opencord.ui.viewmodel.DirectMessagesViewModel
import tools.senko.opencord.ui.viewmodel.MembersViewModel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import org.koin.compose.koinInject
import tools.senko.opencord.store.ChatNavigator
import tools.senko.opencord.ui.screens.home.panels.dm.DirectMessagesList
import tools.senko.opencord.ui.viewmodel.CurrentUserViewModel
import tools.senko.opencord.ui.viewmodel.GuildsViewModel
import io.github.materiiapps.panels.SwipePanels
import io.github.materiiapps.panels.SwipePanelsValue
import io.github.materiiapps.panels.rememberSwipePanelsState
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeScreen(
    onSettingsClick: () -> Unit,
    onPinsClick: (PinsScreenData) -> Unit,
    onSearchClick: () -> Unit,
    onMentionsClick: () -> Unit,
    onFriendsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentUserViewModel: CurrentUserViewModel = koinViewModel()
    val chatViewModel: ChatViewModel = koinViewModel()
    val guildsViewModel: GuildsViewModel = koinViewModel()
    val channelsViewModel: ChannelsViewModel = koinViewModel()
    val directMessagesViewModel: DirectMessagesViewModel = koinViewModel()
    val membersViewModel: MembersViewModel = koinViewModel()

    // The member list follows the open channel, like the official client
    LaunchedEffect(chatViewModel.state, chatViewModel.channelName) {
        if (chatViewModel.state == ChatViewModel.State.Loaded) {
            membersViewModel.load()
        }
    }

    val channelsListState = rememberLazyListState()
    val panelState = rememberSwipePanelsState()

    // Nothing open yet (e.g. right after logging in): start in the drawer to pick something
    LaunchedEffect(Unit) {
        if (chatViewModel.state != ChatViewModel.State.Unselected) return@LaunchedEffect
        // The panels only know where they can move to after their first layout
        repeat(2) { withFrameNanos { } }
        panelState.openStart()
    }

    // Back from a thread to where it was opened; the drawer's handler below goes first
    // A server picked elsewhere (a profile's mutual servers): select it and show its channels
    val navigator: ChatNavigator = koinInject()
    val showGuild by navigator.showGuild.collectAsState()
    LaunchedEffect(showGuild) {
        val guildId = showGuild ?: return@LaunchedEffect
        navigator.consumeShowGuild(guildId)
        guildsViewModel.selectGuild(guildId)
        channelsViewModel.load()
        repeat(2) { withFrameNanos { } }
        panelState.openStart()
    }

    BackHandler(enabled = chatViewModel.canGoBack) {
        chatViewModel.goBack()
    }

    BackHandler(enabled = panelState.currentValue != SwipePanelsValue.Center) {
        panelState.close()
    }

    SwipePanels(
        state = panelState,
        inBetweenPadding = 6.dp,
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .fillMaxSize(),
        start = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .clip(MaterialTheme.shapes.medium)
                    .padding(start = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                ) {
                    GuildsList(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(72.dp),
                        onGuildSelect = channelsViewModel::load,
                        onDirectMessagesSelect = {},
                        viewModel = guildsViewModel,
                    )
                    if (guildsViewModel.directMessagesSelected) {
                        DirectMessagesList(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(1f),
                            onChannelSelect = {
                                chatViewModel.clearBackStack()
                                chatViewModel.load()
                                panelState.close()
                            },
                            viewModel = directMessagesViewModel,
                        )
                    } else {
                        ChannelsList(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(1f),
                            onChannelSelect = {
                                chatViewModel.clearBackStack()
                                chatViewModel.load()
                                panelState.close()
                            },
                            viewModel = channelsViewModel,
                            lazyListState = channelsListState,
                        )
                    }
                }
                CurrentUser(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp),
                    viewModel = currentUserViewModel,
                    onSettingsClick = onSettingsClick,
                )
            }

        },
        center = {
            if (panelState.currentValue != SwipePanelsValue.Center) {
                Box(
                    modifier = Modifier
                        .zIndex(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = panelState::close,
                        ),
                )
            }

            val centerPanelShape by animateCornerBasedShapeAsState(
                if (panelState.currentValue != SwipePanelsValue.Center || panelState.targetValue != SwipePanelsValue.Center) {
                    MaterialTheme.shapes.large
                } else {
                    RoundedCornerShape(0.dp)
                },
            )

            Chat(
                onChannelsButtonClick = panelState::openStart,
                onMembersButtonClick = panelState::openEnd,
                onPinsButtonClick = {
                    onPinsClick(PinsScreenData(chatViewModel.channelId))
                },
                viewModel = chatViewModel,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(centerPanelShape),
            )

        },
        end = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .clip(MaterialTheme.shapes.medium)
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MembersList(
                    viewModel = membersViewModel,
                    guildId = chatViewModel.guildId.takeIf { it > 0 },
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                )
                HomeNavButtons(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .height(60.dp)
                        .fillMaxWidth(),
                    onFriendsClick = onFriendsClick,
                    onMentionsClick = onMentionsClick,
                    onSearchClick = onSearchClick,
                )
            }
        },
    )
}
