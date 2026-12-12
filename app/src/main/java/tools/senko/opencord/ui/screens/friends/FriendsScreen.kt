package tools.senko.opencord.ui.screens.friends

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel
import tools.senko.opencord.R
import tools.senko.opencord.store.DomainRelationship
import tools.senko.opencord.domain.usersettings.DomainUserStatus
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.components.indicator.StatusBadge
import tools.senko.opencord.ui.screens.profile.UserProfileSheet
import tools.senko.opencord.ui.screens.profile.activityText
import tools.senko.opencord.ui.viewmodel.FriendsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsScreen(
    onBackClick: () -> Unit,
    /** A DM was opened: go back to the chat */
    onOpenChat: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FriendsViewModel = koinViewModel(),
) {
    var showAdd by remember { mutableStateOf(false) }
    var profileUserId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(viewModel.openedDm) {
        if (viewModel.openedDm) onOpenChat()
    }

    profileUserId?.let { userId ->
        UserProfileSheet(userId = userId, guildId = null, onDismiss = { profileUserId = null })
    }
    if (showAdd) {
        AddFriendDialog(
            onSend = { username, onDone -> viewModel.sendRequest(username, onDone) },
            onDismiss = { showAdd = false },
        )
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.friends_title)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.threads_back))
                    }
                },
                actions = {
                    IconButton(onClick = { showAdd = true }) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.friends_add))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            val tabs = FriendsViewModel.Tab.entries
            PrimaryTabRow(selectedTabIndex = tabs.indexOf(viewModel.tab)) {
                for (tab in tabs) {
                    Tab(
                        selected = viewModel.tab == tab,
                        onClick = { viewModel.tab = tab },
                        text = {
                            val label = stringResource(
                                when (tab) {
                                    FriendsViewModel.Tab.Online -> R.string.friends_tab_online
                                    FriendsViewModel.Tab.All -> R.string.friends_tab_all
                                    FriendsViewModel.Tab.Pending -> R.string.friends_tab_pending
                                    FriendsViewModel.Tab.Blocked -> R.string.friends_tab_blocked
                                },
                            )
                            val count = viewModel.pendingCount
                            Text(if (tab == FriendsViewModel.Tab.Pending && count > 0) "$label ($count)" else label)
                        },
                    )
                }
            }

            val shown = viewModel.shown
            if (shown.isEmpty() && !viewModel.loaded) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.friends_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(shown, key = { it.user.id }) { relationship ->
                        FriendItem(
                            relationship = relationship,
                            viewModel = viewModel,
                            onClick = { profileUserId = relationship.user.id },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendItem(
    relationship: DomainRelationship,
    viewModel: FriendsViewModel,
    onClick: () -> Unit,
) {
    val user = relationship.user
    val presence = viewModel.presences[user.id]
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Box(Modifier.size(40.dp)) {
                OCImage(
                    url = user.avatarUrl,
                    size = OCSize(100, 100),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
                presence?.status?.let {
                    StatusBadge(
                    status = it,
                    modifier = Modifier.align(Alignment.BottomEnd).size(14.dp),
                )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = relationship.nickname ?: user.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = when (relationship.type) {
                    DomainRelationship.Type.Incoming -> stringResource(R.string.friends_incoming)
                    DomainRelationship.Type.Outgoing -> stringResource(R.string.friends_outgoing)
                    DomainRelationship.Type.Blocked -> user.username
                    DomainRelationship.Type.Friend -> activityText(presence)
                        ?: stringResource(
                            when (presence?.status) {
                                DomainUserStatus.Online -> R.string.friends_online
                                DomainUserStatus.Idle -> R.string.status_idle
                                DomainUserStatus.Dnd -> R.string.status_dnd
                                else -> R.string.friends_offline
                            },
                        )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when (relationship.type) {
                DomainRelationship.Type.Incoming -> {
                    IconButton(onClick = { viewModel.accept(user.id) }) {
                        Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.friends_accept))
                    }
                    IconButton(onClick = { viewModel.remove(user.id) }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.friends_ignore))
                    }
                }
                DomainRelationship.Type.Outgoing -> IconButton(onClick = { viewModel.remove(user.id) }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.friends_cancel_request))
                }
                DomainRelationship.Type.Blocked -> TextButton(onClick = { viewModel.remove(user.id) }) {
                    Text(stringResource(R.string.friends_unblock))
                }
                DomainRelationship.Type.Friend -> IconButton(onClick = { viewModel.message(user.id) }) {
                    Icon(painterResource(R.drawable.ic_thread), contentDescription = stringResource(R.string.profile_message))
                }
            }
        }
    }
}

@Composable
private fun AddFriendDialog(
    onSend: (String, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.friends_add)) },
        text = {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text(stringResource(R.string.friends_add_hint)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                enabled = username.isNotBlank() && !sending,
                onClick = {
                    sending = true
                    onSend(username) { ok ->
                        sending = false
                        if (ok) onDismiss()
                    }
                },
            ) { Text(stringResource(R.string.friends_add_send)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
