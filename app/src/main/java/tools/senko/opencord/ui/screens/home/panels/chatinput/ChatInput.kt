package tools.senko.opencord.ui.screens.home.panels.chatinput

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
import tools.senko.opencord.ui.viewmodel.ChatInputViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ChatInput(
    modifier: Modifier = Modifier,
    hint: @Composable () -> Unit,
    viewModel: ChatInputViewModel = koinViewModel(),
) {
    val isEmpty by remember { derivedStateOf { viewModel.pendingContent.isEmpty() } }
    val sendEnabled by remember { derivedStateOf { !isEmpty && viewModel.sendEnabled } }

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

    Column(modifier = modifier.fillMaxWidth()) {
        ComposerModeBanner(
            mode = mode,
            onCancel = viewModel::cancelMode,
            onToggleMention = viewModel::toggleReplyMention,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OCBasicTextField(
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                value = viewModel.pendingContent,
                onValueChange = viewModel::setPendingMessage,
                maxLines = 7,
                decorationBox = { innerTextField ->
                    InputInnerTextField(
                        isEmpty = isEmpty,
                        hint = hint,
                        innerTextField = innerTextField,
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
) {
    // Raised above the chat behind it: lighter than it in light themes, and in dark ones too
    val colors = MaterialTheme.colorScheme
    val isLight = colors.surface.luminance() > 0.5f
    CompositionLocalProvider(LocalAbsoluteTonalElevation provides 0.dp) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = if (isLight) colors.surface else colors.surfaceContainerHighest,
        ) {
            Box(
                modifier = Modifier
                    .padding(16.dp),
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
