package tools.senko.opencord.ui.components.attachment

import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import tools.senko.opencord.R
import tools.senko.opencord.manager.DownloadManager
import tools.senko.opencord.manager.ToastManager

/** A file that isn't a picture or video: its name and size, and a button to download it */
@Composable
fun AttachmentFile(
    url: String,
    filename: String,
    size: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val downloads: DownloadManager = koinInject()
    val toasts: ToastManager = koinInject()
    val scope = rememberCoroutineScope()

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.widthIn(max = 400.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_description),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = filename,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
                Text(
                    text = Formatter.formatShortFileSize(context, size.toLong()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = {
                    scope.launch {
                        toasts.showToast(R.string.media_downloading)
                        try {
                            downloads.downloadToDownloads(url.toUri(), filename)
                            toasts.showToast(R.string.media_saved)
                        } catch (e: Exception) {
                            toasts.showToast(R.string.media_download_failed)
                        }
                    }
                },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_download),
                    contentDescription = stringResource(R.string.media_download),
                )
            }
        }
    }
}
