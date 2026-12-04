package tools.senko.opencord.ui.components

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import org.koin.compose.koinInject
import tools.senko.opencord.R
import tools.senko.opencord.manager.ClipboardManager
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.rest.service.DiscordApiService

/** How long a new invite lasts, in seconds; 0 never expires */
private val inviteAges = listOf(
    7 * 24 * 3600 to R.string.invite_create_expires_7d,
    24 * 3600 to R.string.invite_create_expires_1d,
    0 to R.string.invite_create_expires_never,
)

/**
 * Makes an invite to [channelId] and offers to copy or share it. A new one is made whenever
 * the expiry changes, like Discord's own invite sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InviteSheet(
    channelId: Long,
    title: String,
    onDismiss: () -> Unit,
) {
    val api: DiscordApiService = koinInject()
    val clipboard: ClipboardManager = koinInject()
    val toasts: ToastManager = koinInject()
    val context = LocalContext.current

    var maxAge by rememberSaveable { mutableStateOf(inviteAges.first().first) }
    var link by rememberSaveable { mutableStateOf<String?>(null) }
    var failed by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(channelId, maxAge) {
        link = null
        failed = false
        try {
            link = "https://discord.gg/" + api.createInvite(channelId, maxAge).code
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.invite_create_title, title),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    val current = link
                    when {
                        current != null -> Text(current, style = MaterialTheme.typography.bodyLarge)
                        failed -> Text(
                            text = stringResource(R.string.invite_create_failed),
                            color = MaterialTheme.colorScheme.error,
                        )
                        else -> CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.padding(4.dp))
                    }
                }
            }

            Text(
                text = stringResource(R.string.invite_create_expires),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((age, label) in inviteAges) {
                    FilterChip(
                        selected = maxAge == age,
                        onClick = { maxAge = age },
                        label = { Text(stringResource(label)) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(
                    onClick = {
                        link?.let {
                            clipboard.setLink(it)
                            toasts.showToast(R.string.toast_copied_link)
                        }
                    },
                    enabled = link != null,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.invite_create_copy)) }
                Button(
                    onClick = {
                        val current = link ?: return@Button
                        val send = Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, current)
                        context.startActivity(Intent.createChooser(send, null))
                    },
                    enabled = link != null,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.invite_create_share)) }
            }
        }
    }
}
