package tools.senko.opencord.ui.screens.home.panels.currentuser.sheet

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel
import tools.senko.opencord.R
import tools.senko.opencord.db.entity.EntityAccount
import tools.senko.opencord.domain.usersettings.DomainCustomStatus
import tools.senko.opencord.domain.usersettings.DomainUserStatus
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.viewmodel.CurrentUserViewModel

private data class StatusOption(val status: DomainUserStatus, @StringRes val label: Int, @DrawableRes val icon: Int)

private val statusOptions = listOf(
    StatusOption(DomainUserStatus.Online, R.string.status_online, R.drawable.ic_status_online),
    StatusOption(DomainUserStatus.Idle, R.string.status_idle, R.drawable.ic_status_idle),
    StatusOption(DomainUserStatus.Dnd, R.string.status_dnd, R.drawable.ic_status_dnd),
    StatusOption(DomainUserStatus.Invisible, R.string.status_invisible, R.drawable.ic_status_invisible),
)

@Composable
fun CurrentUserSheet(
    onClose: () -> Unit,
    viewModel: CurrentUserViewModel = koinViewModel(),
) {
    var editingCustomStatus by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.loadAccounts() }

    if (editingCustomStatus) {
        CustomStatusDialog(
            initial = viewModel.userCustomStatus?.text.orEmpty(),
            onDismiss = { editingCustomStatus = false },
            onSave = { text ->
                editingCustomStatus = false
                viewModel.setCustomStatus(
                    text.takeIf { it.isNotBlank() }?.let {
                        DomainCustomStatus(text = it.trim(), expiresAt = null, emojiId = null, emojiName = null)
                    },
                )
            },
        )
    }

    ModalBottomSheet(onDismissRequest = onClose) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Who's logged in
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                OCImage(
                    url = viewModel.avatarUrl,
                    size = OCSize(128, 128),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = viewModel.username,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = viewModel.userCustomStatus?.text ?: viewModel.discriminator,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            SheetSection(title = stringResource(R.string.current_user_status)) {
                for (option in statusOptions) {
                    SheetRow(
                        title = stringResource(option.label),
                        selected = viewModel.userStatus == option.status,
                        onClick = {
                            viewModel.setStatus(option.status)
                            onClose()
                        },
                        leading = {
                            Icon(
                                painter = painterResource(option.icon),
                                contentDescription = null,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SheetRow(
                    title = stringResource(
                        if (viewModel.userCustomStatus != null) R.string.current_user_custom_status_edit else R.string.current_user_set_status,
                    ),
                    subtitle = viewModel.userCustomStatus?.text,
                    onClick = { editingCustomStatus = true },
                    leading = {
                        Icon(
                            painter = painterResource(R.drawable.ic_set_custom_status),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailing = if (viewModel.userCustomStatus != null) {
                        {
                            IconButton(onClick = { viewModel.setCustomStatus(null) }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_cancel),
                                    contentDescription = stringResource(R.string.current_user_custom_status_clear),
                                )
                            }
                        }
                    } else null,
                )
            }

            SheetSection(title = stringResource(R.string.current_user_accounts)) {
                for (account in viewModel.accounts) {
                    AccountRow(
                        account = account,
                        current = account.token == viewModel.currentToken,
                        onClick = {
                            if (account.token != viewModel.currentToken) {
                                onClose()
                                viewModel.switchAccount(account.token)
                            }
                        },
                    )
                }
                SheetRow(
                    title = stringResource(R.string.current_user_add_account),
                    onClick = {
                        onClose()
                        viewModel.addAccount()
                    },
                    leading = {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SheetSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp),
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun SheetRow(
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    selected: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Surface(
        onClick = onClick,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (leading != null) {
                Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) { leading() }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

@Composable
private fun AccountRow(
    account: EntityAccount,
    current: Boolean,
    onClick: () -> Unit,
) {
    SheetRow(
        title = account.displayName ?: account.username ?: stringResource(R.string.current_user_account_fallback),
        subtitle = if (current) stringResource(R.string.current_user_current_account) else account.username?.let { "@$it" },
        selected = current,
        onClick = onClick,
        leading = {
            OCImage(
                url = account.avatarUrl,
                size = OCSize(96, 96),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape),
            )
        },
    )
}

@Composable
private fun CustomStatusDialog(
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.current_user_custom_status_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(128) },
                placeholder = { Text(stringResource(R.string.current_user_custom_status_hint)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
