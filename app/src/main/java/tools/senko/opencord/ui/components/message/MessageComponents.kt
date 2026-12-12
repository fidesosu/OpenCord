package tools.senko.opencord.ui.components.message

import tools.senko.opencord.ui.components.attachment.isGifUrl
import tools.senko.opencord.ui.util.chatDisplay

import tools.senko.opencord.rest.service.DiscordCdnServiceImpl
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject
import tools.senko.opencord.R
import tools.senko.opencord.domain.message.DomainComponent
import tools.senko.opencord.store.InteractionState
import tools.senko.opencord.store.InteractionStore
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.components.attachment.AttachmentFile
import tools.senko.opencord.ui.components.attachment.AttachmentPicture
import tools.senko.opencord.util.MessageRenderContext
import tools.senko.opencord.util.SimpleAstParser
import tools.senko.simpleast.render

/**
 * A bot message's components: buttons and select menus, and the layout components (containers,
 * text, sections, galleries, files, separators).
 *
 * @param states the interactions on their way or failed, by [InteractionStore.componentKey]
 */
@Composable
fun MessageComponents(
    messageId: Long,
    components: List<DomainComponent>,
    states: Map<String, InteractionState>,
    onButton: (DomainComponent.Button) -> Unit,
    onSelect: (DomainComponent.Select, List<String>) -> Unit,
    onOpenMedia: (url: String) -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = ComponentScope(messageId, states, onButton, onSelect, onOpenMedia, onLongClick)
    val failed = states.any { (key, state) -> state == InteractionState.Failed && key.startsWith("$messageId:") }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (component in components) scope.Component(component)
        if (failed) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    stringResource(R.string.interaction_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

private class ComponentScope(
    val messageId: Long,
    val states: Map<String, InteractionState>,
    val onButton: (DomainComponent.Button) -> Unit,
    val onSelect: (DomainComponent.Select, List<String>) -> Unit,
    val onOpenMedia: (String) -> Unit,
    val onLongClick: () -> Unit,
) {
    fun state(customId: String?) = customId?.let { states[InteractionStore.componentKey(messageId, it)] }

    @Composable
    fun Component(component: DomainComponent) {
        when (component) {
            is DomainComponent.ActionRow -> FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (child in component.children) Component(child)
            }
            is DomainComponent.Button -> ComponentButton(component, state(component.customId) == InteractionState.Sending, onButton)
            is DomainComponent.Select -> ComponentSelect(component, state(component.customId), onSelect)
            is DomainComponent.TextDisplay -> ComponentText(component.content)
            is DomainComponent.Section -> Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (child in component.children) Component(child)
                }
                when (val accessory = component.accessory) {
                    is DomainComponent.Thumbnail -> Thumbnail(accessory, Modifier.size(84.dp))
                    null -> {}
                    else -> Component(accessory)
                }
            }
            is DomainComponent.Thumbnail -> Thumbnail(component, Modifier.heightIn(max = 300.dp))
            is DomainComponent.MediaGallery -> Gallery(component)
            is DomainComponent.File -> AttachmentFile(
                url = component.media.url,
                filename = component.name ?: component.media.url.substringAfterLast('/').substringBefore('?'),
                size = (component.size ?: 0L).toInt(),
            )
            is DomainComponent.Separator -> {
                val space = if (component.large) 12.dp else 4.dp
                if (component.divider) HorizontalDivider(Modifier.padding(vertical = space))
                else Spacer(Modifier.height(space * 2))
            }
            is DomainComponent.Container -> Container(component)
            is DomainComponent.Unknown -> {}
        }
    }

    @Composable
    fun Container(container: DomainComponent.Container) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.height(IntrinsicSize.Min)) {
                if (container.accentColor != null) {
                    Box(
                        Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(Color(0xFF000000 or container.accentColor.toLong())),
                    )
                }
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (child in container.children) Component(child)
                }
            }
        }
    }

    @Composable
    fun Thumbnail(thumbnail: DomainComponent.Thumbnail, modifier: Modifier) {
        val media = thumbnail.media
        AttachmentPicture(
            url = media.previewUrl(chatDisplay.previewMaxSide),
            width = media.width ?: 500,
            height = media.height ?: 500,
            modifier = modifier,
            viewerUrl = media.url,
            onClick = { onOpenMedia(media.url) },
            onLongClick = onLongClick,
            isGif = isGifUrl(media.url),
        )
    }

    @Composable
    fun Gallery(gallery: DomainComponent.MediaGallery) {
        if (gallery.items.size == 1) {
            Thumbnail(gallery.items.first(), Modifier.heightIn(max = 400.dp))
            return
        }
        // Two to a row, cropped to squares like Discord's mosaic
        val tileSide = chatDisplay.scaled(GALLERY_TILE_SIDE)
        val animate = chatDisplay.autoplayGifs
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (row in gallery.items.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (item in row) {
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onOpenMedia(item.media.url) },
                        ) {
                            OCImage(
                                url = item.media.previewUrl(tileSide),
                                size = OCSize(tileSide, tileSide),
                                animate = animate,
                                contentScale = ContentScale.Crop,
                                contentDescription = item.description,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ComponentText(content: String) {
    val parser: SimpleAstParser = koinInject()
    val text = remember(content) {
        render(nodes = parser.parse(content, null), renderContext = MessageRenderContext(emptyMap())).toAnnotatedString()
    }
    MessageContent(text = text)
}

@Composable
private fun ComponentButton(
    button: DomainComponent.Button,
    sending: Boolean,
    onButton: (DomainComponent.Button) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val enabled = !button.disabled && button.style != DomainComponent.Button.Style.Premium
    val onClick: () -> Unit = {
        if (button.style == DomainComponent.Button.Style.Link) {
            button.url?.let { runCatching { uriHandler.openUri(it) } }
        } else if (!sending) {
            onButton(button)
        }
    }
    val padding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
    val modifier = Modifier.heightIn(min = 36.dp)
    val content: @Composable RowScope.() -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            // The label keeps its space while the spinner shows, so the button doesn't jump
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.alpha(if (sending) 0f else 1f),
            ) {
                button.emoji?.let { ComponentEmoji(it) }
                button.label?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                if (button.style == DomainComponent.Button.Style.Link) {
                    Icon(painterResource(R.drawable.ic_open_in_new), contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
            if (sending) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
        }
    }

    when (button.style) {
        DomainComponent.Button.Style.Primary ->
            Button(onClick, modifier, enabled, contentPadding = padding, content = content)
        DomainComponent.Button.Style.Success -> Button(
            onClick, modifier, enabled,
            // Discord's green: it's the bot's choice of meaning, not a theme color
            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.White),
            contentPadding = padding, content = content,
        )
        DomainComponent.Button.Style.Danger -> Button(
            onClick, modifier, enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
            contentPadding = padding, content = content,
        )
        DomainComponent.Button.Style.Link ->
            OutlinedButton(onClick, modifier, enabled, contentPadding = padding, content = content)
        DomainComponent.Button.Style.Secondary, DomainComponent.Button.Style.Premium ->
            FilledTonalButton(onClick, modifier, enabled, contentPadding = padding, content = content)
    }
}

@Composable
private fun ComponentEmoji(emoji: DomainComponent.Emoji) {
    val url = emoji.url
    if (url != null) {
        OCImage(
            url = url,
            size = OCSize(64, 64),
            modifier = Modifier.size(18.dp),
            contentDescription = emoji.name,
            animate = chatDisplay.animateEmoji,
        )
    } else if (emoji.name != null) {
        Text(emoji.name)
    }
}

@Composable
private fun ComponentSelect(
    select: DomainComponent.Select,
    state: InteractionState?,
    onSelect: (DomainComponent.Select, List<String>) -> Unit,
) {
    val sending = state == InteractionState.Sending
    val defaults = remember(select) { select.options.filter { it.default }.map { it.value } }
    // What was last chosen here, shown until the bot changes the message
    var chosen by remember(select) { mutableStateOf(defaults) }
    // A choice the bot never got isn't the message's state: back to what it was
    LaunchedEffect(state) {
        if (state == InteractionState.Failed) chosen = defaults
    }
    var open by remember { mutableStateOf(false) }
    val supported = select.kind == DomainComponent.Select.Kind.Text
    val enabled = supported && !select.disabled && !sending

    val label = when {
        !supported -> stringResource(R.string.component_select_unsupported)
        chosen.isNotEmpty() -> select.options.filter { it.value in chosen }.joinToString { it.label }
        else -> select.placeholder ?: stringResource(R.string.component_select_placeholder)
    }

    OutlinedCard(
        onClick = { open = true },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        ) {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (chosen.isEmpty() || !supported) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (sending) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
    }

    if (open) {
        SelectSheet(
            select = select,
            initial = chosen,
            onDismiss = { open = false },
            onDone = { values ->
                open = false
                chosen = values
                onSelect(select, values)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectSheet(
    select: DomainComponent.Select,
    initial: List<String>,
    onDismiss: () -> Unit,
    onDone: (List<String>) -> Unit,
) {
    val single = select.maxValues <= 1
    var picked by remember { mutableStateOf(initial) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 16.dp)) {
            Text(
                text = select.placeholder ?: stringResource(R.string.component_select_placeholder),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            if (!single) {
                Text(
                    text = stringResource(R.string.component_select_range, select.minValues, select.maxValues),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
            LazyColumn(Modifier.weight(1f, fill = false)) {
                items(select.options, key = { it.value }) { option ->
                    val selected = option.value in picked
                    ListItem(
                        headlineContent = { Text(option.label) },
                        supportingContent = option.description?.let { { Text(it) } },
                        leadingContent = option.emoji?.let { { ComponentEmoji(it) } },
                        trailingContent = {
                            if (single) RadioButton(selected = selected, onClick = null)
                            else Checkbox(checked = selected, onCheckedChange = null)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable {
                            if (single) {
                                onDone(listOf(option.value))
                            } else {
                                picked = if (selected) picked - option.value
                                else if (picked.size < select.maxValues) picked + option.value
                                else picked
                            }
                        },
                    )
                }
            }
            if (!single) {
                Button(
                    onClick = { onDone(picked) },
                    enabled = picked.size in select.minValues..select.maxValues,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                ) {
                    Text(stringResource(R.string.component_select_done))
                }
            }
        }
    }
}

/** "Only you can see this · Dismiss" under a bot's ephemeral answer */
@Composable
fun MessageEphemeralNote(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(R.drawable.ic_visibility),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = stringResource(R.string.message_ephemeral),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        Text(
            text = " · ",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.message_ephemeral_dismiss),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clip(MaterialTheme.shapes.extraSmall)
                .clickable(onClick = onDismiss)
                .padding(horizontal = 2.dp, vertical = 4.dp),
        )
    }
}

/** "Bot is thinking…" for a deferred answer that hasn't come yet */
@Composable
fun MessageThinking(name: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
        Text(
            text = stringResource(R.string.message_thinking, name),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val SuccessGreen = Color(0xFF248046)

/** Longest side, in pixels, asked for each square of a gallery (two to a row) */
private const val GALLERY_TILE_SIDE = 512

/** The media proxy's resized copy when there is one; the original otherwise */
private fun DomainComponent.Media.previewUrl(maxSide: Int = DiscordCdnServiceImpl.MAX_PREVIEW_SIDE): String {
    val proxy = proxyUrl ?: return url
    return DiscordCdnServiceImpl.getMediaPreviewUrl(proxy, width ?: maxSide, height ?: maxSide, maxSide)
}
