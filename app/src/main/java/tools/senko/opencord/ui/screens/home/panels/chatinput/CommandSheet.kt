package tools.senko.opencord.ui.screens.home.panels.chatinput

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import tools.senko.opencord.R
import tools.senko.opencord.domain.command.Commands
import tools.senko.opencord.domain.command.DomainCommand
import tools.senko.opencord.domain.command.DomainCommandOption
import tools.senko.opencord.domain.command.DomainCommandOption.Type
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.viewmodel.ChatInputViewModel
import tools.senko.opencord.ui.viewmodel.ChatInputViewModel.CommandValue

/** What's been typed or picked for one option */
@Stable
private class OptionState {
    var text by mutableStateOf("")

    /** A picked choice, member, channel or role: what's shown, and the value sent */
    var picked by mutableStateOf<Pair<String, JsonPrimitive>?>(null)
    var file by mutableStateOf<CommandValue.File?>(null)
}

/** A slash command's options, filled in and sent */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandSheet(command: DomainCommand, viewModel: ChatInputViewModel) {
    val states = remember(command) { command.options.associate { it.name to OptionState() } }
    val scope = rememberCoroutineScope()
    var sending by remember(command) { mutableStateOf(false) }

    fun valueOf(option: DomainCommandOption): CommandValue? {
        val state = states.getValue(option.name)
        state.file?.let { return it }
        state.picked?.let { return CommandValue.Value(it.second) }
        // Users, channels, roles and choices have to be picked; the rest is typed
        val typed = option.choices.isEmpty() && option.type !in PICKED
        return if (typed) Commands.value(option, state.text)?.let { CommandValue.Value(it) } else null
    }

    val values = command.options.mapNotNull { option -> valueOf(option)?.let { option.name to it } }.toMap()
    val ready = command.options.all { !it.required || it.name in values } &&
        // Something typed that isn't valid blocks sending instead of being left out
        command.options.all { option ->
            val state = states.getValue(option.name)
            state.text.isBlank() || option.name in values || option.type in PICKED || option.choices.isNotEmpty()
        }

    ModalBottomSheet(onDismissRequest = { if (!sending) viewModel.closeCommand() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OCImage(
                    url = command.applicationIconUrl,
                    size = OCSize(64, 64),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(36.dp).clip(CircleShape),
                )
                Column(Modifier.weight(1f)) {
                    Text("/${command.name}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = listOf(command.description, command.applicationName).filter { it.isNotEmpty() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Required options first, like Discord asks for them
            for (option in command.options.sortedByDescending { it.required }) {
                key(option.name) {
                    OptionField(command, option, states.getValue(option.name), viewModel) { values }
                }
            }

            Button(
                enabled = ready && !sending,
                onClick = {
                    sending = true
                    scope.launch {
                        viewModel.runCommand(command, values)
                        sending = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (sending) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                else Text(stringResource(R.string.command_send))
            }
        }
    }
}

private val PICKED = setOf(Type.User, Type.Channel, Type.Role, Type.Mentionable, Type.Attachment, Type.Boolean)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionField(
    command: DomainCommand,
    option: DomainCommandOption,
    state: OptionState,
    viewModel: ChatInputViewModel,
    currentValues: () -> Map<String, CommandValue>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = option.name + if (option.required) " *" else "",
                style = MaterialTheme.typography.labelLarge,
            )
            if (option.description.isNotEmpty()) {
                Text(
                    text = option.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        when {
            option.choices.isNotEmpty() -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (choice in option.choices) {
                    val selected = state.picked?.second == choice.value
                    FilterChip(
                        selected = selected,
                        onClick = { state.picked = if (selected) null else choice.name to choice.value },
                        label = { Text(choice.name) },
                    )
                }
            }
            option.type == Type.Boolean -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (value in listOf(true, false)) {
                    val selected = state.picked?.second == JsonPrimitive(value)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            state.picked = if (selected) null
                            else (if (value) "true" else "false") to JsonPrimitive(value)
                        },
                        label = { Text(stringResource(if (value) R.string.command_true else R.string.command_false)) },
                    )
                }
            }
            option.type == Type.Attachment -> FilePicker(state, viewModel)
            option.type in setOf(Type.User, Type.Channel, Type.Role, Type.Mentionable) -> EntityPicker(option, state, viewModel)
            else -> TypedField(command, option, state, viewModel, currentValues)
        }
    }
}

@Composable
private fun TypedField(
    command: DomainCommand,
    option: DomainCommandOption,
    state: OptionState,
    viewModel: ChatInputViewModel,
    currentValues: () -> Map<String, CommandValue>,
) {
    var suggestions by remember { mutableStateOf<List<DomainCommandOption.Choice>>(emptyList()) }
    val invalid = state.text.isNotBlank() && state.picked == null && Commands.value(option, state.text) == null

    if (option.autocomplete) {
        // Asks the bot while typing, a moment after the last key
        LaunchedEffect(state.text) {
            if (state.picked != null) return@LaunchedEffect
            delay(AUTOCOMPLETE_DELAY_MS)
            suggestions = viewModel.autocomplete(command, option, state.text, currentValues())
        }
    }

    OutlinedTextField(
        value = state.text,
        onValueChange = {
            state.text = it
            state.picked = null
        },
        singleLine = true,
        isError = invalid,
        supportingText = when {
            invalid -> { -> Text(rangeHint(option)) }
            option.maxLength != null && option.type == Type.String -> { -> Text("${state.text.length}/${option.maxLength}") }
            else -> null
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = when (option.type) {
                Type.Integer -> KeyboardType.Number
                Type.Number -> KeyboardType.Decimal
                else -> KeyboardType.Text
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    if (suggestions.isNotEmpty() && state.picked == null) {
        PickList(suggestions.map { it.name to it }) { choice ->
            state.text = choice.name
            state.picked = choice.name to choice.value
            suggestions = emptyList()
        }
    }
}

@Composable
private fun rangeHint(option: DomainCommandOption): String = when (option.type) {
    Type.Integer, Type.Number -> when {
        option.minValue != null && option.maxValue != null ->
            stringResource(R.string.command_range, fmt(option.minValue), fmt(option.maxValue))
        else -> stringResource(R.string.command_number)
    }
    else -> when {
        option.minLength != null -> stringResource(R.string.command_min_length, option.minLength)
        else -> stringResource(R.string.command_too_long)
    }
}

private fun fmt(n: Double) = if (n % 1.0 == 0.0) n.toLong().toString() else n.toString()

@Composable
private fun EntityPicker(option: DomainCommandOption, state: OptionState, viewModel: ChatInputViewModel) {
    val picked = state.picked
    if (picked != null) {
        InputChip(
            selected = true,
            onClick = { state.picked = null },
            label = { Text(picked.first) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_cancel), contentDescription = null, modifier = Modifier.size(16.dp)) },
        )
        return
    }

    var matches by remember { mutableStateOf<List<Pair<String, JsonPrimitive>>>(emptyList()) }
    LaunchedEffect(state.text) {
        delay(PICKER_DELAY_MS)
        val text = state.text.trim().removePrefix("@").removePrefix("#")
        matches = when (option.type) {
            Type.User -> viewModel.commandUsers(text).map { "@" + (it.nick ?: it.user.displayName) to JsonPrimitive(it.user.id.toString()) }
            Type.Channel -> viewModel.commandChannels(text, option.channelTypes).map { "#" + it.channel.name to JsonPrimitive(it.channel.id.toString()) }
            Type.Role -> viewModel.commandRoles(text).map { "@" + it.second to JsonPrimitive(it.first.toString()) }
            else -> viewModel.commandUsers(text).map { "@" + (it.nick ?: it.user.displayName) to JsonPrimitive(it.user.id.toString()) } +
                viewModel.commandRoles(text).map { "@" + it.second to JsonPrimitive(it.first.toString()) }
        }
    }

    OutlinedTextField(
        value = state.text,
        onValueChange = { state.text = it },
        singleLine = true,
        placeholder = {
            Text(
                stringResource(
                    when (option.type) {
                        Type.Channel -> R.string.command_pick_channel
                        Type.Role -> R.string.command_pick_role
                        else -> R.string.command_pick_member
                    },
                ),
            )
        },
        modifier = Modifier.fillMaxWidth(),
    )
    if (matches.isNotEmpty()) {
        PickList(matches.take(5).map { it.first to it }) { state.picked = it }
    }
}

@Composable
private fun FilePicker(state: OptionState, viewModel: ChatInputViewModel) {
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch {
            viewModel.describeFile(uri)?.let { state.file = CommandValue.File(it) }
        }
    }
    val file = state.file
    if (file != null) {
        InputChip(
            selected = true,
            onClick = { state.file = null },
            label = { Text(file.attachment.filename, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_cancel), contentDescription = null, modifier = Modifier.size(16.dp)) },
        )
    } else {
        OutlinedButton(onClick = { launcher.launch("*/*") }) {
            Text(stringResource(R.string.command_pick_file))
        }
    }
}

@Composable
private fun <T> PickList(items: List<Pair<String, T>>, onPick: (T) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 4.dp)) {
            for ((label, item) in items) {
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(item) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}

private const val AUTOCOMPLETE_DELAY_MS = 300L
private const val PICKER_DELAY_MS = 150L
