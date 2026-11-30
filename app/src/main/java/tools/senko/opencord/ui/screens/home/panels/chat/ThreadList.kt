package tools.senko.opencord.ui.screens.home.panels.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.koin.core.parameter.parametersOf
import tools.senko.opencord.R
import tools.senko.opencord.ui.components.message.MessageAvatar
import tools.senko.opencord.ui.util.getLocalViewModel
import tools.senko.opencord.ui.viewmodel.ThreadListViewModel

/** A forum channel's posts, shown in place of the chat */
@Composable
fun ForumPosts(
    channelId: Long,
    onOpen: (Long) -> Unit,
    onNewPost: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    key(channelId) {
        val viewModel: ThreadListViewModel = getLocalViewModel(parameters = { parametersOf(channelId) })
        Box(modifier = modifier) {
            ThreadListContent(
                viewModel = viewModel,
                onOpen = onOpen,
                emptyText = stringResource(R.string.forum_empty),
                modifier = Modifier.fillMaxSize(),
            )
            if (onNewPost != null) {
                ExtendedFloatingActionButton(
                    onClick = onNewPost,
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                    text = { Text(stringResource(R.string.forum_new_post)) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp),
                )
            }
        }
    }
}

/** A text channel's threads, from the chat's header */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadsSheet(
    channelId: Long,
    onOpen: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val viewModel: ThreadListViewModel = getLocalViewModel(parameters = { parametersOf(channelId) })
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = stringResource(R.string.threads_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        ThreadListContent(
            viewModel = viewModel,
            onOpen = {
                onDismiss()
                onOpen(it)
            },
            emptyText = stringResource(R.string.threads_empty),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 200.dp),
        )
    }
}

@Composable
private fun ThreadListContent(
    viewModel: ThreadListViewModel,
    onOpen: (Long) -> Unit,
    emptyText: String,
    modifier: Modifier = Modifier,
) {
    when (viewModel.state) {
        ThreadListViewModel.State.Loading -> Box(modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        ThreadListViewModel.State.Error -> Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(stringResource(R.string.threads_load_error))
            TextButton(onClick = viewModel::load) { Text(stringResource(R.string.action_retry)) }
        }
        ThreadListViewModel.State.Loaded -> {
            if (viewModel.active.isEmpty() && viewModel.archived.isEmpty()) {
                Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                return
            }
            LazyColumn(
                modifier = modifier,
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (viewModel.active.isNotEmpty()) {
                    item(key = "active_header") { ThreadListHeader(stringResource(R.string.threads_active)) }
                    items(viewModel.active, key = { it.thread.id }) { ThreadListItem(it, onOpen) }
                }
                if (viewModel.archived.isNotEmpty()) {
                    item(key = "archived_header") { ThreadListHeader(stringResource(R.string.threads_archived)) }
                    items(viewModel.archived, key = { it.thread.id }) { ThreadListItem(it, onOpen) }
                }
                if (viewModel.hasMoreArchived) {
                    item(key = "more") {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            if (viewModel.loadingMore) {
                                CircularProgressIndicator(Modifier.padding(8.dp))
                            } else {
                                TextButton(onClick = viewModel::loadMoreArchived) {
                                    Text(stringResource(R.string.threads_load_more))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadListHeader(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 2.dp),
    )
}

@Composable
private fun ThreadListItem(item: ThreadListViewModel.Item, onOpen: (Long) -> Unit) {
    val thread = item.thread
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen(thread.id) },
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = thread.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            item.firstMessage?.let { post ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(20.dp)) {
                        MessageAvatar(url = post.author.avatarUrl, modifier = Modifier.fillMaxSize())
                    }
                    Text(
                        text = post.author.displayName,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                if (post.content.isNotBlank()) {
                    Text(
                        text = post.contentRendered,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                thread.messageCount?.let {
                    Text(
                        text = stringResource(R.string.threads_messages, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (thread.locked) {
                    Text(
                        text = stringResource(R.string.threads_locked_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (thread.archived) {
                    Text(
                        text = stringResource(R.string.threads_archived_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Asks for a thread's name, and for forum posts its first message */
@Composable
fun CreateThreadDialog(
    title: String,
    initialName: String,
    withMessage: Boolean,
    onConfirm: (name: String, message: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName.take(100)) }
    var message by remember { mutableStateOf("") }
    val valid = name.isNotBlank() && (!withMessage || message.isNotBlank())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = {
                        Text(stringResource(if (withMessage) R.string.forum_post_title else R.string.threads_name))
                    },
                    singleLine = true,
                )
                if (withMessage) {
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text(stringResource(R.string.forum_post_message)) },
                        minLines = 3,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { onConfirm(name.trim(), message.trim()) },
            ) {
                Text(stringResource(if (withMessage) R.string.forum_post else R.string.threads_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
