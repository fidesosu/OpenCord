package tools.senko.opencord.ui.screens.home.panels.chatinput

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import tools.senko.opencord.R
import androidx.compose.ui.unit.dp
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.screens.home.panels.chat.channelIcon
import tools.senko.opencord.ui.viewmodel.Suggestion

/** Users, channels or emoji matching what's being typed, above the input */
@Composable
fun SuggestionList(
    suggestions: List<Suggestion>,
    onPick: (Suggestion) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        LazyColumn(
            modifier = Modifier.heightIn(max = 240.dp),
            contentPadding = PaddingValues(vertical = 6.dp),
        ) {
            items(suggestions, key = { it.key }) { suggestion ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(suggestion) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    when (suggestion) {
                        is Suggestion.User -> {
                            OCImage(
                                url = suggestion.user.avatarUrl,
                                size = OCSize(64, 64),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(28.dp).clip(CircleShape),
                            )
                            Text(
                                text = suggestion.nick ?: suggestion.user.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text = suggestion.user.username,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        is Suggestion.Channel -> {
                            Icon(
                                painter = painterResource(channelIcon(suggestion.channel)),
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = suggestion.channel.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        is Suggestion.MassMention -> {
                            Text(
                                text = suggestion.display,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(
                                    if (suggestion.name == "here") R.string.autocomplete_here else R.string.autocomplete_everyone,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        is Suggestion.Command -> {
                            val command = suggestion.command
                            OCImage(
                                url = command.applicationIconUrl,
                                size = OCSize(64, 64),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(28.dp).clip(CircleShape),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = suggestion.display,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (command.description.isNotEmpty()) {
                                    Text(
                                        text = command.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                text = command.applicationName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        is Suggestion.Emoji -> {
                            OCImage(
                                url = suggestion.emoji.url,
                                size = OCSize(64, 64),
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = suggestion.display,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
