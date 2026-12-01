package tools.senko.opencord.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Immutable
data class SheetAction(
    val label: String,
    /** Null leaves the icon's space empty, e.g. for the unchecked options of a choice */
    @DrawableRes val icon: Int?,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/** A bottom sheet with a title and a list of actions, for long-press menus */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionSheet(
    title: String,
    actions: List<SheetAction>,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        )
        Column(modifier = Modifier.navigationBarsPadding().padding(bottom = 8.dp)) {
            for (action in actions) {
                val color = if (action.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            action.onClick()
                        }
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                ) {
                    if (action.icon != null) {
                        Icon(painterResource(action.icon), contentDescription = null, tint = color)
                    } else {
                        Spacer(Modifier.size(24.dp))
                    }
                    Text(action.label, style = MaterialTheme.typography.bodyLarge, color = color)
                }
            }
        }
    }
}
