package tools.senko.opencord.ui.screens.home.panels.currentuser.sheet

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import tools.senko.opencord.R
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.domain.emoji.DomainUnicodeEmoji
import tools.senko.opencord.domain.usersettings.DomainCustomStatus
import tools.senko.opencord.ui.components.emoji.EmojiGlyph
import tools.senko.opencord.ui.components.emoji.EmptyEmojiSlot
import tools.senko.opencord.ui.components.emoji.EmojiPickerSheet
import tools.senko.opencord.ui.viewmodel.emoji
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** When a custom status clears itself */
enum class ClearAfter(@StringRes val label: Int) {
    Never(R.string.custom_status_clear_never),
    HalfHour(R.string.custom_status_clear_30m),
    Hour(R.string.custom_status_clear_1h),
    FourHours(R.string.custom_status_clear_4h),
    Today(R.string.custom_status_clear_today);

    /** The moment the status clears, counting from [now]; null for never */
    fun expiry(now: Instant, zone: ZoneId = ZoneId.systemDefault()): Instant? {
        fun after(duration: Duration) = now + duration
        return when (this) {
            Never -> null
            HalfHour -> after(30.minutes)
            Hour -> after(1.hours)
            FourHours -> after(4.hours)
            Today -> {
                val midnight = java.time.Instant.ofEpochMilli(now.toEpochMilliseconds())
                    .atZone(zone)
                    .toLocalDate()
                    .plusDays(1)
                    .atStartOfDay(zone)
                Instant.fromEpochMilliseconds(midnight.toInstant().toEpochMilli())
            }
        }
    }
}

private const val MAX_LENGTH = 128

/** Changing the custom status: an emoji, the text, and when it clears */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomStatusEditor(
    initial: DomainCustomStatus?,
    onBack: () -> Unit,
    onSave: (DomainCustomStatus?) -> Unit,
) {
    var text by remember { mutableStateOf(initial?.text.orEmpty()) }
    var emoji by remember { mutableStateOf(initial?.emoji()) }
    // A status that already clears at some time keeps that time until another is chosen
    var clearAfter by remember { mutableStateOf(if (initial?.expiresAt != null) null else ClearAfter.Never) }
    var pickingEmoji by remember { mutableStateOf(false) }

    if (pickingEmoji) {
        EmojiPickerSheet(
            guildId = null,
            onPick = {
                emoji = it
                pickingEmoji = false
            },
            onDismiss = { pickingEmoji = false },
        )
    }

    val isEmpty = text.isBlank() && emoji == null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.navigation_back),
                )
            }
            Text(
                text = stringResource(R.string.current_user_custom_status_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val status = if (isEmpty) {
                        null
                    } else {
                        DomainCustomStatus(
                            text = text.trim().takeIf { it.isNotEmpty() },
                            expiresAt = clearAfter?.expiry(Clock.System.now()) ?: initial?.expiresAt,
                            emojiId = (emoji as? DomainGuildEmoji)?.id,
                            emojiName = when (val e = emoji) {
                                is DomainGuildEmoji -> e.name
                                is DomainUnicodeEmoji -> e.emoji
                                else -> null
                            },
                        )
                    }
                    onSave(status)
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            Surface(
                onClick = { pickingEmoji = true },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val current = emoji
                    if (current != null) {
                        EmojiGlyph(emoji = current, size = 28.dp)
                    } else {
                        EmptyEmojiSlot(
                            size = 36.dp,
                            contentDescription = stringResource(R.string.custom_status_choose_emoji),
                        )
                    }
                }
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(MAX_LENGTH) },
                placeholder = { Text(stringResource(R.string.current_user_custom_status_hint)) },
                singleLine = true,
                supportingText = { Text("${text.length}/$MAX_LENGTH") },
                trailingIcon = if (!isEmpty) {
                    {
                        IconButton(
                            onClick = {
                                text = ""
                                emoji = null
                            },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_cancel),
                                contentDescription = stringResource(R.string.current_user_custom_status_clear),
                            )
                        }
                    }
                } else null,
                modifier = Modifier.weight(1f),
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.custom_status_clear_after),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in ClearAfter.entries) {
                    FilterChip(
                        selected = clearAfter == option,
                        onClick = { clearAfter = option },
                        label = { Text(stringResource(option.label)) },
                    )
                }
            }
            val keptExpiry = initial?.expiresAt
            if (clearAfter == null && keptExpiry != null) {
                Text(
                    text = stringResource(R.string.custom_status_clears_at, formatExpiry(keptExpiry)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "14:30", or with the date when it isn't today */
private fun formatExpiry(instant: Instant): String {
    val zone = ZoneId.systemDefault()
    val time = java.time.Instant.ofEpochMilli(instant.toEpochMilliseconds()).atZone(zone)
    val sameDay = time.toLocalDate() == ZonedDateTime.now(zone).toLocalDate()
    val format = if (sameDay) {
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    } else {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
    }
    return time.format(format)
}
