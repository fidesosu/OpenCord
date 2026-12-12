package tools.senko.opencord.ui.screens.interaction

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import tools.senko.opencord.R
import tools.senko.opencord.store.DomainModal
import tools.senko.opencord.store.InteractionStore

/** Shows the form a bot opened, if any, and sends it back filled in */
@Composable
fun InteractionModalHost() {
    val interactions: InteractionStore = koinInject()
    val modal by interactions.modal.collectAsState()
    modal?.let { InteractionModalDialog(it, interactions) }
}

@Composable
private fun InteractionModalDialog(modal: DomainModal, interactions: InteractionStore) {
    val scope = rememberCoroutineScope()
    val values = remember(modal) { modal.inputs.map { mutableStateOf(it.value) } }
    var sending by remember(modal) { mutableStateOf(false) }

    val valid = modal.inputs.indices.all { i ->
        val input = modal.inputs[i]
        val length = values[i].value.trim().length
        (!input.required || length > 0) &&
            (length == 0 || length >= (input.minLength ?: 0)) &&
            length <= (input.maxLength ?: Int.MAX_VALUE)
    }

    AlertDialog(
        onDismissRequest = { if (!sending) interactions.dismissModal() },
        title = {
            Column {
                Text(modal.title)
                Text(
                    text = modal.applicationName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                modal.inputs.forEachIndexed { i, input ->
                    val value = values[i]
                    OutlinedTextField(
                        value = value.value,
                        onValueChange = { new ->
                            value.value = input.maxLength?.let { new.take(it) } ?: new
                        },
                        label = { Text(if (input.required) "${input.label} *" else input.label) },
                        placeholder = input.placeholder?.let { { Text(it) } },
                        singleLine = !input.paragraph,
                        minLines = if (input.paragraph) 3 else 1,
                        supportingText = input.maxLength?.let { max -> { Text("${value.value.length}/$max") } },
                        enabled = !sending,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid && !sending,
                onClick = {
                    sending = true
                    scope.launch {
                        val sent = interactions.submitModal(modal.inputs.mapIndexed { i, input -> input.customId to values[i].value })
                        if (!sent) sending = false
                    }
                },
            ) {
                Text(stringResource(R.string.interaction_modal_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = interactions::dismissModal, enabled = !sending) {
                Text(stringResource(R.string.interaction_modal_cancel))
            }
        },
    )
}
