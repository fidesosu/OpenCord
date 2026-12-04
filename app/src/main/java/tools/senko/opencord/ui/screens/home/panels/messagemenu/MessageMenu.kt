package tools.senko.opencord.ui.screens.home.panels.messagemenu

import tools.senko.opencord.domain.message.DomainMessage
import tools.senko.opencord.ui.components.emoji.EmojiPickerSheet
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import tools.senko.opencord.ui.util.getLocalViewModel
import tools.senko.opencord.ui.viewmodel.MessageMenuViewModel
import kotlinx.coroutines.launch
import org.koin.core.parameter.parametersOf

@Composable
fun MessageMenu(
    messageId: Long,
    onDismiss: (() -> Unit)? = null,
    onCreateThread: ((DomainMessage) -> Unit)? = null,
    sheetState: SheetState = rememberModalBottomSheetState(),
    viewModel: MessageMenuViewModel =
        getLocalViewModel(parameters = { parametersOf(messageId) }),
) {
    val coroutineScope = rememberCoroutineScope()
    var firstRender by remember { mutableStateOf(true) }
    var showEmojiPicker by remember { mutableStateOf(false) }

    if (showEmojiPicker) {
        EmojiPickerSheet(
            guildId = viewModel.message?.guildId,
            onPick = { emoji ->
                showEmojiPicker = false
                viewModel.onReact(emoji)
            },
            onDismiss = { showEmojiPicker = false },
            externalEmoji = viewModel.canUseExternalEmoji,
        )
    }

    LaunchedEffect(sheetState.isVisible) {
        if (firstRender) {
            firstRender = false
        } else if (!sheetState.isVisible) {
            onDismiss?.invoke()
        }
    }

    LaunchedEffect(viewModel.state) {
        if (viewModel.state == MessageMenuViewModel.State.Closing) {
            val message = viewModel.message
            if (viewModel.threadRequested && message != null) onCreateThread?.invoke(message)
            onDismiss?.invoke()
        }
    }

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = {
            coroutineScope.launch {
                onDismiss?.invoke()
            }
        },
    ) {
        when (viewModel.state) {
            MessageMenuViewModel.State.Loading -> MessageMenuLoading()
            MessageMenuViewModel.State.Loaded -> MessageMenuLoaded(
                viewModel = viewModel,
                onAddReaction = { showEmojiPicker = true },
            )
            MessageMenuViewModel.State.Closing -> {
                LaunchedEffect(Unit) {
                    sheetState.hide()
                }
            }
        }
    }
}
