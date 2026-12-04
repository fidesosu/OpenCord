package tools.senko.opencord.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import tools.senko.opencord.R
import tools.senko.opencord.domain.user.toDomain
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.rest.models.ApiInvite
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl
import tools.senko.opencord.store.ChatNavigator
import tools.senko.opencord.store.GuildStore
import tools.senko.opencord.store.InviteStore

private val OnlineGreen = Color(0xFF23A55A)

/**
 * An invite as a card, like Discord's: the server's splash or banner, icon, name and badge,
 * online and member counts, and Join. Servers the user is in say Joined and open instead.
 *
 * @param detailed also shows the channel it leads to and who sent it (the invite dialog)
 * @param onOpened after joining or opening the server, e.g. to close a dialog
 */
@Composable
fun InviteCard(
    code: String,
    modifier: Modifier = Modifier,
    detailed: Boolean = false,
    onOpened: () -> Unit = {},
) {
    val store: InviteStore = koinInject()
    val guildStore: GuildStore = koinInject()
    val api: DiscordApiService = koinInject()
    val navigator: ChatNavigator = koinInject()
    val toasts: ToastManager = koinInject()
    val scope = rememberCoroutineScope()

    var invite by remember(code) { mutableStateOf(store.cached(code)) }
    var loaded by remember(code) { mutableStateOf(invite != null) }
    var joined by remember(code) { mutableStateOf(false) }
    var joining by remember(code) { mutableStateOf(false) }

    LaunchedEffect(code) {
        if (!loaded) {
            invite = store.get(code)
            loaded = true
        }
        invite?.guild?.let { joined = guildStore.fetchGuild(it.id.value) != null }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.widthIn(max = 400.dp).fillMaxWidth(),
    ) {
        val current = invite
        when {
            !loaded -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            current == null -> Text(
                text = stringResource(R.string.invite_invalid),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
            else -> InviteContent(
                invite = current,
                detailed = detailed,
                joined = joined,
                joining = joining,
                onJoin = {
                    joining = true
                    scope.launch {
                        try {
                            api.joinInvite(code)
                            joined = true
                            toasts.showToast(R.string.invite_joined)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            toasts.showToast(R.string.invite_join_failed)
                        } finally {
                            joining = false
                        }
                    }
                },
                onOpen = {
                    val guild = current.guild
                    val channel = current.channel
                    if (guild != null && channel != null) {
                        navigator.open(guild.id.value, channel.id.value)
                        onOpened()
                    }
                },
            )
        }
    }
}

@Composable
private fun InviteContent(
    invite: ApiInvite,
    detailed: Boolean,
    joined: Boolean,
    joining: Boolean,
    onJoin: () -> Unit,
    onOpen: () -> Unit,
) {
    val guild = invite.guild
    Column {
        val header = guild?.splash?.let { DiscordCdnServiceImpl.getGuildSplashUrl(guild.id.value, it) }
            ?: guild?.banner?.let { DiscordCdnServiceImpl.getGuildBannerUrl(guild.id.value, it) }
        if (header != null) {
            OCImage(
                url = header,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(if (detailed) 120.dp else 72.dp),
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GuildIcon(
                    name = guild?.name ?: invite.channel?.name.orEmpty(),
                    url = guild?.icon?.let { DiscordCdnServiceImpl.getGuildIconUrl(guild.id.value, it) },
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val features = guild?.features.orEmpty()
                        val badge = when {
                            "VERIFIED" in features -> R.string.invite_verified
                            "PARTNERED" in features -> R.string.invite_partnered
                            else -> null
                        }
                        if (badge != null) {
                            Icon(
                                painter = painterResource(R.drawable.ic_verified),
                                contentDescription = stringResource(badge),
                                tint = if (badge == R.string.invite_verified) OnlineGreen else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = guild?.name ?: invite.channel?.name ?: stringResource(R.string.invite_group_dm),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (invite.approximateMemberCount != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CountDot(OnlineGreen)
                            Text(
                                text = pluralStringResource(
                                    R.plurals.invite_online,
                                    invite.approximatePresenceCount ?: 0,
                                    formatCount(invite.approximatePresenceCount ?: 0),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(12.dp))
                            CountDot(MaterialTheme.colorScheme.outline)
                            Text(
                                text = pluralStringResource(
                                    R.plurals.invite_members,
                                    invite.approximateMemberCount,
                                    formatCount(invite.approximateMemberCount),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (detailed) {
                guild?.description?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
                val channelName = invite.channel?.name?.takeIf { guild != null }
                val inviter = invite.inviter?.toDomain()
                if (channelName != null || inviter != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        channelName?.let {
                            Text(
                                text = stringResource(R.string.invite_to_channel, it),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        inviter?.let {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OCImage(
                                    url = it.avatarUrl,
                                    size = OCSize(64, 64),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(18.dp).clip(CircleShape),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.invite_invited_by, it.displayName),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (joined) {
                FilledTonalButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.invite_open))
                }
            } else {
                Button(onClick = onJoin, enabled = !joining, modifier = Modifier.fillMaxWidth()) {
                    if (joining) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = LocalContentColor.current,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(stringResource(R.string.invite_join))
                    }
                }
            }
        }
    }
}

/** The server's icon, or its first letter when it has none */
@Composable
private fun GuildIcon(name: String, url: String?) {
    val shape = RoundedCornerShape(16.dp)
    if (url != null) {
        OCImage(
            url = url,
            size = OCSize(128, 128),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(52.dp).clip(shape),
        )
    } else {
        Surface(shape = shape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(52.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

/** 51373 -> "51,373" in the user's locale */
private fun formatCount(count: Int): String = java.text.NumberFormat.getIntegerInstance().format(count)

@Composable
private fun CountDot(color: Color) {
    Box(
        Modifier
            .padding(end = 4.dp)
            .size(8.dp)
            .background(color, CircleShape),
    )
}
