package tools.senko.opencord.ui.screens.invite

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import tools.senko.opencord.ui.components.InviteCard

/** An invite opened from a link: the invite card, with where it leads and who sent it */
@Composable
fun InviteDialog(
    code: String,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        InviteCard(
            code = code,
            detailed = true,
            onOpened = onDismiss,
            modifier = Modifier.padding(8.dp),
        )
    }
}
