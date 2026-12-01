package tools.senko.opencord.ui.screens.home.panels.chatinput

import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.manager.PendingAttachment
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Add
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import android.net.Uri
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.layout.Column

import tools.senko.opencord.R

import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.res.painterResource

import androidx.compose.material3.Text

import androidx.compose.material3.IconButton

import androidx.compose.material3.TextButton

import tools.senko.opencord.store.ComposerMode

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tools.senko.opencord.ui.components.OCBasicTextField
import tools.senko.opencord.ui.components.emoji.EmojiPickerSheet
import tools.senko.opencord.ui.viewmodel.ChatInputViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ChatInput(
    modifier: Modifier = Modifier,
    hint: @Composable () -> Unit,
    viewModel: ChatInputViewModel = koinViewModel(),
) {
    val isEmpty by remember { derivedStateOf { viewModel.pendingContent.isEmpty() } }
    val sendEnabled by remember { derivedStateOf { viewModel.canSend } }

    // Replying or editing means typing next, so focus the input and bring up the keyboard
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val mode = viewModel.mode
    LaunchedEffect(mode) {
        if (mode !is ComposerMode.Normal) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    var showEmojiPicker by remember { mutableStateOf(false) }
    if (showEmojiPicker) {
        EmojiPickerSheet(
            guildId = viewModel.openGuildId,
            onPick = {
                showEmojiPicker = false
                viewModel.insertEmoji(it)
                focusRequester.requestFocus()
            },
            onDismiss = { showEmojiPicker = false },
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        AnimatedVisibility(visible = viewModel.suggestions.isNotEmpty()) {
            SuggestionList(
                suggestions = viewModel.suggestions,
                onPick = viewModel::pickSuggestion,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }

        ComposerModeBanner(
            mode = mode,
            onCancel = viewModel::cancelMode,
            onToggleMention = viewModel::toggleReplyMention,
        )

        AnimatedVisibility(visible = viewModel.attachments.isNotEmpty() && mode !is ComposerMode.Edit) {
            AttachmentPreviews(
                attachments = viewModel.attachments,
                uploading = viewModel.uploading,
                onRemove = viewModel::removeAttachment,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AnimatedVisibility(visible = mode !is ComposerMode.Edit) {
                AttachButton(onPicked = viewModel::addAttachments)
            }

            // The text lives in the view model; the cursor here, moved when the view model
            // changes the text (a suggestion picked, an edit started, the message sent)
            var field by remember { mutableStateOf(TextFieldValue(viewModel.pendingContent)) }
            val content = viewModel.pendingContent
            if (field.text != content) {
                val cursor = viewModel.cursorRequest ?: content.length
                field = TextFieldValue(content, TextRange(cursor.coerceIn(0, content.length)))
                viewModel.consumeCursorRequest()
            }
            OCBasicTextField(
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                value = field,
                onValueChange = {
                    field = it
                    viewModel.setPendingMessage(it.text, it.selection.end)
                },
                maxLines = 7,
                decorationBox = { innerTextField ->
                    InputInnerTextField(
                        isEmpty = isEmpty,
                        hint = hint,
                        innerTextField = innerTextField,
                        trailing = {
                            IconButton(onClick = { showEmojiPicker = true }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mood),
                                    contentDescription = stringResource(R.string.composer_emoji),
                                    tint = LocalContentColor.current.copy(alpha = 0.7f),
                                )
                            }
                        },
                    )
                },
            )

            AnimatedSendButton(
                visible = sendEnabled,
                enabled = viewModel.sendEnabled,
                onClick = viewModel::sendMessage,
            )
        }
    }
}

/** "Replying to ..." or "Editing message" above the input, with a way out */
@Composable
private fun ComposerModeBanner(
    mode: ComposerMode,
    onCancel: () -> Unit,
    onToggleMention: () -> Unit,
) {
    AnimatedVisibility(visible = mode !is ComposerMode.Normal) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            tonalElevation = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            ) {
                Text(
                    text = when (mode) {
                        is ComposerMode.Reply -> stringResource(R.string.composer_replying_to, mode.message.author.displayName)
                        is ComposerMode.Edit -> stringResource(R.string.composer_editing)
                        ComposerMode.Normal -> ""
                    },
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (mode is ComposerMode.Reply) {
                    val toggleLabel = stringResource(R.string.composer_mention_toggle)
                    TextButton(
                        onClick = onToggleMention,
                        modifier = Modifier.semantics { contentDescription = toggleLabel },
                    ) {
                        Text(
                            text = stringResource(if (mode.mention) R.string.composer_mention_on else R.string.composer_mention_off),
                            color = if (mode.mention) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onCancel) {
                    Icon(
                        painter = painterResource(R.drawable.ic_cancel),
                        contentDescription = stringResource(R.string.action_cancel),
                    )
                }
            }
        }
    }
}

@Composable
private fun InputInnerTextField(
    isEmpty: Boolean,
    hint: @Composable () -> Unit,
    innerTextField: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
) {
    // Raised above the chat behind it: lighter than it in light themes, and in dark ones too
    val colors = MaterialTheme.colorScheme
    val isLight = colors.surface.luminance() > 0.5f
    CompositionLocalProvider(LocalAbsoluteTonalElevation provides 0.dp) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = if (isLight) colors.surface else colors.surfaceContainerHighest,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp, top = 16.dp, bottom = 16.dp),
                ) {
                    innerTextField()
                    CompositionLocalProvider(
                        LocalContentColor provides LocalContentColor.current.copy(alpha = 0.7f),
                        LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                    ) {
                        if (isEmpty) {
                            hint()
                        }
                    }
                }
                trailing()
            }
        }
    }
}

@Composable
private fun AnimatedSendButton(
    visible: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally { it * 2 },
        exit = slideOutHorizontally { it * 2 },
    ) {
        FilledIconButton(
            onClick = onClick,
            enabled = enabled,
        ) {
            Icon(
                imageVector = Icons.Rounded.Send,
                contentDescription = stringResource(R.string.composer_send),
            )
        }
    }
}

/** Opens the photo picker or the file picker, from a small menu */
@Composable
private fun AttachButton(onPicked: (List<Uri>) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    val pickMedia = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10),
    ) { uris -> if (uris.isNotEmpty()) onPicked(uris) }
    val pickFiles = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris -> if (uris.isNotEmpty()) onPicked(uris) }

    Box {
        FilledTonalIconButton(onClick = { menuOpen = true }) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.composer_attach),
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.composer_attach_media)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_image), contentDescription = null) },
                onClick = {
                    menuOpen = false
                    pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.composer_attach_files)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_description), contentDescription = null) },
                onClick = {
                    menuOpen = false
                    pickFiles.launch(arrayOf("*/*"))
                },
            )
        }
    }
}

/** The picked files above the input, each removable, with upload progress while sending */
@Composable
private fun AttachmentPreviews(
    attachments: List<PendingAttachment>,
    uploading: Boolean,
    onRemove: (PendingAttachment) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(attachments, key = { it.key }) { attachment ->
            Box(modifier = Modifier.size(80.dp).animateItem()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (attachment.isImage || attachment.isVideo) {
                        OCImage(
                            url = attachment.uri.toString(),
                            size = OCSize(240, 240),
                            contentScale = ContentScale.Crop,
                            contentDescription = attachment.filename,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_description),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = attachment.filename,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                if (uploading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            progress = { attachment.progress },
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                } else {
                    // Small remove button in the corner, with a bigger touch target than it looks
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(32.dp)
                            .clickable(
                                onClickLabel = stringResource(R.string.composer_remove_attachment, attachment.filename),
                                onClick = { onRemove(attachment) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.inverseSurface,
                            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.size(20.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.composer_remove_attachment, attachment.filename),
                                modifier = Modifier.padding(3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
