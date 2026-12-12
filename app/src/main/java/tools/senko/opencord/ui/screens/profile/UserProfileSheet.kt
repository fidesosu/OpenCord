package tools.senko.opencord.ui.screens.profile

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import tools.senko.opencord.rest.models.user.ApiConnectedAccount
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf
import tools.senko.opencord.R
import tools.senko.opencord.domain.user.toDomain
import tools.senko.opencord.domain.user.createdAt
import tools.senko.opencord.store.DomainRelationship
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.components.indicator.StatusBadge
import tools.senko.opencord.ui.components.message.MessageContent
import tools.senko.opencord.ui.util.getLocalViewModel
import tools.senko.opencord.ui.viewmodel.UserProfileViewModel
import tools.senko.opencord.util.SimpleAstParser
import tools.senko.simpleast.render
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** A user's profile, from tapping their name or avatar */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserProfileSheet(
    userId: Long,
    guildId: Long?,
    onDismiss: () -> Unit,
) {
    val viewModel: UserProfileViewModel = getLocalViewModel(parameters = { parametersOf(userId, guildId) })
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val developerMode = tools.senko.opencord.ui.util.rememberDeveloperMode()

    LaunchedEffect(viewModel.navigatedAway) {
        if (viewModel.navigatedAway) onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
    ) {
        when (val state = viewModel.state) {
            UserProfileViewModel.State.Loading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            UserProfileViewModel.State.Error -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.profile_load_error))
                TextButton(onClick = viewModel::load) { Text(stringResource(R.string.action_retry)) }
            }

            is UserProfileViewModel.State.Loaded -> {
                val profile = state.profile
                val user = remember(profile) { profile.user.toDomain() }
                val parser: SimpleAstParser = koinInject()
                val bio = remember(profile) {
                    (profile.guildMemberProfile?.bio?.takeIf { it.isNotBlank() } ?: profile.profile?.bio)
                        ?.takeIf { it.isNotBlank() }
                        ?.let { parser.render(it, null, null).toAnnotatedString() }
                }
                val accent = profileAccent(profile.profile?.accentColor)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding(),
                ) {
                    ProfileBanner(
                        bannerUrl = viewModel.bannerUrl,
                        accentColor = accent,
                        avatarUrl = user.avatarUrl,
                        status = viewModel.presence?.status,
                    )

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ProfileName(
                            name = profile.guildMember?.nick ?: user.displayName,
                            username = user.username,
                            pronouns = profile.profile?.pronouns,
                            badges = profile.badges,
                        )

                        activityText(viewModel.presence)?.let {
                            Text(text = it, style = MaterialTheme.typography.bodyMedium)
                        }

                        if (!viewModel.isSelf) {
                            ProfileActions(viewModel)
                        }

                        if (bio != null) {
                            ProfileSection(stringResource(R.string.profile_about)) {
                                MessageContent(text = bio)
                            }
                        }

                        if (viewModel.memberRoles.isNotEmpty()) {
                            ProfileSection(stringResource(R.string.profile_roles)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    for (role in viewModel.memberRoles) {
                                        RoleChip(role)
                                    }
                                }
                            }
                        }

                        val memberSince = remember(profile) { profile.guildMember?.joinedAt?.let(::formatDate) }
                        ProfileSection(stringResource(R.string.profile_member_since)) {
                            Text(
                                text = buildString {
                                    append(stringResource(R.string.profile_since_discord, formatDate(user.createdAt)))
                                    memberSince?.let { append("\n").append(stringResource(R.string.profile_since_server, it)) }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }

                        // On your own profile, every server would be "mutual"
                        if (!viewModel.isSelf && viewModel.mutualGuilds.isNotEmpty()) {
                            ProfileSection(stringResource(R.string.profile_mutual_servers, viewModel.mutualGuilds.size)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    for (guild in viewModel.mutualGuilds) {
                                        MutualGuildChip(guild, onClick = { viewModel.openGuild(guild.id) })
                                    }
                                }
                            }
                        }

                        if (profile.connectedAccounts.isNotEmpty()) {
                            ProfileSection(stringResource(R.string.profile_connections)) {
                                for (account in profile.connectedAccounts) {
                                    ConnectionRow(account)
                                }
                            }
                        }

                        // IDs are for developers: only with Discord's developer mode on
                        if (developerMode) {
                            TextButton(onClick = viewModel::copyId) {
                                Text(stringResource(R.string.message_action_copy_id))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileActions(viewModel: UserProfileViewModel) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = viewModel::sendMessage) {
            Text(stringResource(R.string.profile_message))
        }
        when (viewModel.relationship) {
            null -> FilledTonalButton(onClick = viewModel::addFriend) {
                Text(stringResource(R.string.profile_add_friend))
            }
            DomainRelationship.Type.Incoming -> FilledTonalButton(onClick = viewModel::addFriend) {
                Text(stringResource(R.string.friends_accept))
            }
            DomainRelationship.Type.Outgoing -> OutlinedButton(onClick = viewModel::removeFriend) {
                Text(stringResource(R.string.friends_cancel_request))
            }
            DomainRelationship.Type.Friend -> OutlinedButton(onClick = viewModel::removeFriend) {
                Text(stringResource(R.string.friends_remove))
            }
            DomainRelationship.Type.Blocked -> OutlinedButton(onClick = viewModel::removeFriend) {
                Text(stringResource(R.string.friends_unblock))
            }
        }
    }
}

/** A server both users are in: its icon (or initials) and name; tapping it shows the server */
@Composable
private fun MutualGuildChip(guild: UserProfileViewModel.MutualGuild, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            ) {
                if (guild.iconUrl != null) {
                    OCImage(
                        url = guild.iconUrl,
                        size = OCSize(64, 64),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = guild.name.split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1) },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            Text(guild.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** A linked account: where it is, its name, and whether that service verified it */
@Composable
private fun ConnectionRow(account: ApiConnectedAccount) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(vertical = 2.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                text = account.type.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Text(
            text = account.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (account.verified) {
            Icon(
                painter = painterResource(R.drawable.ic_verified),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun RoleChip(role: UserProfileViewModel.Role) {
    val color = if (role.color != 0) Color(0xFF000000 or role.color.toLong()) else MaterialTheme.colorScheme.outline
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            Text(role.name, style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun formatDate(iso: String): String = try {
    OffsetDateTime.parse(iso).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
} catch (e: Exception) {
    iso
}

private fun formatDate(instant: kotlin.time.Instant): String =
    java.time.Instant.ofEpochMilli(instant.toEpochMilliseconds())
        .atZone(java.time.ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
