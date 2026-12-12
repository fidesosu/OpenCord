package tools.senko.opencord.ui.screens.home.panels.currentuser.sheet

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel
import tools.senko.opencord.R
import tools.senko.opencord.db.entity.EntityAccount
import tools.senko.opencord.domain.usersettings.DomainUserStatus
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.components.emoji.EmojiGlyph
import tools.senko.opencord.ui.components.emoji.EmptyEmojiSlot
import tools.senko.opencord.ui.screens.profile.ProfileBanner
import tools.senko.opencord.ui.screens.profile.ProfileName
import tools.senko.opencord.ui.screens.profile.ProfileSection
import tools.senko.opencord.ui.screens.profile.profileAccent
import tools.senko.opencord.ui.viewmodel.CurrentUserViewModel

private data class StatusOption(val status: DomainUserStatus, @StringRes val label: Int, @DrawableRes val icon: Int)

private val statusOptions = listOf(
    StatusOption(DomainUserStatus.Online, R.string.status_online, R.drawable.ic_status_online),
    StatusOption(DomainUserStatus.Idle, R.string.status_idle, R.drawable.ic_status_idle),
    StatusOption(DomainUserStatus.Dnd, R.string.status_dnd, R.drawable.ic_status_dnd),
    StatusOption(DomainUserStatus.Invisible, R.string.status_invisible, R.drawable.ic_status_invisible),
)

/**
 * Your own profile card, from tapping the bar at the bottom of the channel list: who you are
 * at a glance, with your status, custom status and accounts to change right there.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrentUserSheet(
    onClose: () -> Unit,
    onViewProfile: () -> Unit,
    viewModel: CurrentUserViewModel = koinViewModel(),
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingCustomStatus by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.loadSheet() }

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        dragHandle = null,
    ) {
        AnimatedContent(
            targetState = editingCustomStatus,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "CurrentUserSheetPage",
        ) { editing ->
            if (editing) {
                CustomStatusEditor(
                    initial = viewModel.userCustomStatus,
                    onBack = { editingCustomStatus = false },
                    onSave = {
                        viewModel.setCustomStatus(it)
                        editingCustomStatus = false
                    },
                )
            } else {
                ProfileCard(
                    viewModel = viewModel,
                    onEditCustomStatus = { editingCustomStatus = true },
                    onViewProfile = onViewProfile,
                    onClose = onClose,
                )
            }
        }
    }
}

@Composable
private fun ProfileCard(
    viewModel: CurrentUserViewModel,
    onEditCustomStatus: () -> Unit,
    onViewProfile: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
    ) {
        ProfileBanner(
            bannerUrl = viewModel.bannerUrl,
            accentColor = profileAccent(viewModel.accentColor),
            avatarUrl = viewModel.avatarUrl,
            status = viewModel.userStatus,
            actions = {
                FilledTonalButton(onClick = onViewProfile) {
                    Text(stringResource(R.string.current_user_view_profile))
                }
            },
        )

        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProfileName(
                name = viewModel.username,
                username = viewModel.discriminator,
                pronouns = viewModel.pronouns,
                badges = viewModel.badges,
            )

            CustomStatusBubble(
                viewModel = viewModel,
                onClick = onEditCustomStatus,
            )

            ProfileSection(title = stringResource(R.string.current_user_status)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (option in statusOptions) {
                        StatusTile(
                            option = option,
                            selected = viewModel.userStatus == option.status,
                            onClick = { viewModel.setStatus(option.status) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            ProfileSection(title = stringResource(R.string.current_user_accounts)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    for (account in viewModel.accounts) {
                        val current = account.token == viewModel.currentToken
                        AccountTile(
                            account = account,
                            current = current,
                            onClick = {
                                if (!current) {
                                    onClose()
                                    viewModel.switchAccount(account.token)
                                }
                            },
                        )
                    }
                    AddAccountTile(
                        onClick = {
                            onClose()
                            viewModel.addAccount()
                        },
                    )
                }
            }
        }
    }
}

/** The custom status as a speech bubble under the name; tap to change it */
@Composable
private fun CustomStatusBubble(
    viewModel: CurrentUserViewModel,
    onClick: () -> Unit,
) {
    val status = viewModel.userCustomStatus
    val emoji = viewModel.customStatusEmoji

    Surface(
        onClick = onClick,
        // A tail at the top start, pointing at the avatar
        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(start = 14.dp, end = if (status != null) 4.dp else 16.dp),
        ) {
            if (emoji != null) {
                EmojiGlyph(emoji = emoji, size = 20.dp)
            } else if (status != null) {
                // A status without an emoji: an empty slot, not a stand-in emoji
                EmptyEmojiSlot(size = 22.dp)
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_set_custom_status),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = status?.text?.takeIf { it.isNotBlank() } ?: stringResource(R.string.current_user_set_status),
                style = MaterialTheme.typography.bodyMedium,
                color = if (status != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (status != null) {
                IconButton(onClick = { viewModel.setCustomStatus(null) }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_cancel),
                        contentDescription = stringResource(R.string.current_user_custom_status_clear),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/** One of the four statuses: its dot above its name; the chosen one is filled in */
@Composable
private fun StatusTile(
    option: StatusOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "StatusTileContainer",
    )
    val outline by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "StatusTileOutline",
    )

    Surface(
        onClick = onClick,
        selected = selected,
        shape = MaterialTheme.shapes.medium,
        color = container,
        contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.5.dp, outline),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
        ) {
            Icon(
                painter = painterResource(option.icon),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(option.label),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val AccountTileWidth = 68.dp

@Composable
private fun AccountTile(
    account: EntityAccount,
    current: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        modifier = Modifier.width(AccountTileWidth),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(vertical = 6.dp),
        ) {
            OCImage(
                url = account.avatarUrl,
                size = OCSize(96, 96),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    // The current account is ringed, with a gap so the ring reads on any avatar
                    .then(
                        if (current) {
                            Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape).padding(4.dp)
                        } else {
                            Modifier
                        },
                    )
                    .clip(CircleShape),
            )
            Text(
                text = account.displayName ?: account.username ?: stringResource(R.string.current_user_account_fallback),
                style = MaterialTheme.typography.labelMedium,
                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AddAccountTile(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        modifier = Modifier.width(AccountTileWidth),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(vertical = 6.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = stringResource(R.string.current_user_add_account_short),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
