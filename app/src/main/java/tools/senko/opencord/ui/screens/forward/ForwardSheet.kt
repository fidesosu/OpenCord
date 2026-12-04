package tools.senko.opencord.ui.screens.forward

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import tools.senko.opencord.R
import tools.senko.opencord.domain.channel.DomainAnnouncementChannel
import tools.senko.opencord.domain.channel.DomainTextChannel
import tools.senko.opencord.domain.message.DomainMessage
import tools.senko.opencord.domain.permissions.DomainPermission
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.rest.body.MessageBody
import tools.senko.opencord.rest.body.MessageReferenceBody
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.store.ChannelStore
import tools.senko.opencord.store.GuildStore
import tools.senko.opencord.store.PermissionStore
import tools.senko.opencord.store.PrivateChannelStore
import tools.senko.opencord.store.can
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize

/** Somewhere a message can be forwarded to: a DM or a server's text channel */
private data class Destination(
    val channelId: Long,
    val title: String,
    /** The server's name, null for DMs */
    val subtitle: String?,
    val iconUrl: String?,
    val isChannel: Boolean,
)

/**
 * Forwards [message] to DMs or channels, with an optional note sent after it, like Discord's
 * forward sheet. Each destination has its own Send, so one message can go to several places.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForwardSheet(
    message: DomainMessage,
    onDismiss: () -> Unit,
) {
    val api: DiscordApiService = koinInject()
    val toasts: ToastManager = koinInject()
    val privateChannels: PrivateChannelStore = koinInject()
    val guildStore: GuildStore = koinInject()
    val channelStore: ChannelStore = koinInject()
    val permissions: PermissionStore = koinInject()
    val scope = rememberCoroutineScope()

    var destinations by remember { mutableStateOf<List<Destination>?>(null) }
    var query by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val sending = remember { mutableStateListOf<Long>() }
    val sent = remember { mutableStateListOf<Long>() }

    LaunchedEffect(Unit) {
        // Recent DMs first, then each server's text channels where the user may write
        val dms = privateChannels.channels.value
            .sortedByDescending { it.lastMessageId ?: it.id }
            .map { Destination(it.id, it.name, null, it.iconUrl, isChannel = false) }
        val channels = guildStore.fetchGuilds().flatMap { guild ->
            channelStore.fetchChannels(guild.id)
                .filter { it is DomainTextChannel || it is DomainAnnouncementChannel }
                .filter { permissions.can(it.id, DomainPermission.SEND_MESSAGES) }
                .map { Destination(it.id, it.name, guild.name, guild.iconUrl, isChannel = true) }
        }
        destinations = dms + channels
    }

    fun send(destination: Destination) {
        val channelId = destination.channelId
        sending += channelId
        val text = note.trim()
        scope.launch {
            try {
                api.postChannelMessage(
                    channelId = channelId,
                    body = MessageBody(
                        content = "",
                        messageReference = MessageReferenceBody(
                            channelId = message.channelId.toString(),
                            messageId = message.id.toString(),
                            guildId = message.guildId?.toString(),
                            type = MessageReferenceBody.TYPE_FORWARD,
                        ),
                    ),
                )
                if (text.isNotEmpty()) api.postChannelMessage(channelId, MessageBody(content = text))
                sent += channelId
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toasts.showToast(R.string.forward_failed)
            } finally {
                sending -= channelId
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxHeight(0.9f)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            Text(stringResource(R.string.forward_title), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.forward_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            val all = destinations
            if (all == null) {
                Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                val shown = remember(all, query) {
                    val q = query.trim()
                    if (q.isEmpty()) all
                    else all.filter { it.title.contains(q, ignoreCase = true) || it.subtitle?.contains(q, ignoreCase = true) == true }
                }
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(shown, key = { it.channelId }) { destination ->
                        DestinationRow(
                            destination = destination,
                            sending = destination.channelId in sending,
                            sent = destination.channelId in sent,
                            onSend = { send(destination) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(2000) },
                placeholder = { Text(stringResource(R.string.forward_note)) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun DestinationRow(
    destination: Destination,
    sending: Boolean,
    sent: Boolean,
    onSend: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        val shape = if (destination.isChannel) RoundedCornerShape(12.dp) else CircleShape
        if (destination.iconUrl != null) {
            OCImage(
                url = destination.iconUrl,
                size = OCSize(64, 64),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(36.dp).clip(shape),
            )
        } else {
            Surface(shape = shape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(36.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    if (destination.isChannel) {
                        Icon(painterResource(R.drawable.ic_tag), contentDescription = null, modifier = Modifier.size(18.dp))
                    } else {
                        Text(destination.title.take(1).uppercase())
                    }
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = if (destination.isChannel) "#${destination.title}" else destination.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            destination.subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        when {
            sent -> OutlinedButton(onClick = {}, enabled = false) { Text(stringResource(R.string.forward_sent)) }
            sending -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            }
            else -> FilledTonalButton(onClick = onSend) { Text(stringResource(R.string.forward_send)) }
        }
    }
}
