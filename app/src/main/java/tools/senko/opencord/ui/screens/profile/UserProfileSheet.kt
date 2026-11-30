package tools.senko.opencord.ui.screens.profile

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

    LaunchedEffect(viewModel.openedDm) {
        if (viewModel.openedDm) onDismiss()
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
                val accent = profile.profile?.accentColor?.let { Color(0xFF000000 or it.toLong()) }
                    ?: MaterialTheme.colorScheme.primaryContainer

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding(),
                ) {
                    // Banner, with the avatar overlapping its bottom edge
                    Box(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                        val banner = viewModel.bannerUrl
                        if (banner != null) {
                            OCImage(
                                url = banner,
                                size = OCSize(600, 240),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(110.dp),
                            )
                        } else {
                            Box(Modifier.fillMaxWidth().height(110.dp).background(accent))
                        }
                        Box(
                            modifier = Modifier
                                .padding(start = 16.dp)
                                .align(Alignment.BottomStart)
                                .size(84.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(5.dp),
                        ) {
                            OCImage(
                                url = user.avatarUrl.replace("size=100", "size=256"),
                                size = OCSize(256, 256),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                            )
                            viewModel.presence?.status?.let { status ->
                                StatusBadge(
                                    status = status,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(22.dp),
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column {
                            Text(
                                text = profile.guildMember?.nick ?: user.displayName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            val handle = buildString {
                                append(user.username)
                                profile.profile?.pronouns?.takeIf { it.isNotBlank() }?.let { append(" • ").append(it) }
                            }
                            Text(
                                text = handle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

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

                        if (viewModel.mutualGuildNames.isNotEmpty()) {
                            ProfileSection(stringResource(R.string.profile_mutual_servers, viewModel.mutualGuildNames.size)) {
                                Text(
                                    text = viewModel.mutualGuildNames.joinToString(", "),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }

                        if (profile.connectedAccounts.isNotEmpty()) {
                            ProfileSection(stringResource(R.string.profile_connections)) {
                                for (account in profile.connectedAccounts) {
                                    Text(
                                        text = "${account.type.replaceFirstChar { it.uppercase() }}: ${account.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }

                        TextButton(onClick = viewModel::copyId) {
                            Text(stringResource(R.string.message_action_copy_id))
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

@Composable
private fun ProfileSection(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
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
