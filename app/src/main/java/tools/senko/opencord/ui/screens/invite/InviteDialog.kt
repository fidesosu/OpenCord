package tools.senko.opencord.ui.screens.invite

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import tools.senko.opencord.R
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.rest.models.ApiInvite
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize

/** An invite opened from a link: what it's for, and a button to join */
@Composable
fun InviteDialog(
    code: String,
    onDismiss: () -> Unit,
) {
    val api: DiscordApiService = koinInject()
    val toasts: ToastManager = koinInject()
    val scope = rememberCoroutineScope()
    var invite by remember { mutableStateOf<ApiInvite?>(null) }
    var failed by remember { mutableStateOf(false) }
    var joining by remember { mutableStateOf(false) }

    LaunchedEffect(code) {
        try {
            invite = api.getInvite(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.invite_title)) },
        text = {
            val current = invite
            when {
                failed -> Text(stringResource(R.string.invite_invalid))
                current == null -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                else -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val guild = current.guild
                    if (guild?.icon != null) {
                        OCImage(
                            url = DiscordCdnServiceImpl.getGuildIconUrl(guild.id.value, guild.icon),
                            size = OCSize(128, 128),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)),
                        )
                    }
                    Text(
                        text = guild?.name ?: current.channel?.name ?: code,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    if (current.approximateMemberCount != null) {
                        Text(
                            text = stringResource(
                                R.string.invite_counts,
                                current.approximatePresenceCount ?: 0,
                                current.approximateMemberCount,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = invite != null && !joining,
                onClick = {
                    joining = true
                    scope.launch {
                        try {
                            api.joinInvite(code)
                            toasts.showToast(R.string.invite_joined)
                            onDismiss()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            toasts.showToast(R.string.invite_join_failed)
                            joining = false
                        }
                    }
                },
            ) { Text(stringResource(R.string.invite_join)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
