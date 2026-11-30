package tools.senko.opencord.ui.screens.home.panels.chat

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import tools.senko.opencord.R
import tools.senko.opencord.domain.message.DomainMessageSystem
import tools.senko.opencord.rest.models.message.ApiMessageType

/** The line shown for a system message, worded like the official client */
@Composable
fun systemMessageText(message: DomainMessageSystem): String {
    val author = message.author.displayName
    val target = message.mentions.firstOrNull()
    val targetName = target?.displayName ?: stringResource(R.string.chat_system_someone)
    return when (message.kind) {
        ApiMessageType.RecipientAdd -> stringResource(R.string.chat_system_recipient_add, author, targetName)
        ApiMessageType.RecipientRemove ->
            if (target == null || target.id == message.author.id) {
                stringResource(R.string.chat_system_recipient_left, target?.displayName ?: author)
            } else {
                stringResource(R.string.chat_system_recipient_remove, author, targetName)
            }
        ApiMessageType.Call -> stringResource(R.string.chat_system_call, author)
        ApiMessageType.ChannelNameChange -> stringResource(R.string.chat_system_channel_name, author, message.content)
        ApiMessageType.ChannelIconChange -> stringResource(R.string.chat_system_channel_icon, author)
        ApiMessageType.ChannelPinnedMessage -> stringResource(R.string.chat_system_pinned, author)
        ApiMessageType.GuildBoost -> {
            // The content is the number of boosts when more than one was used at once
            val times = message.content.toIntOrNull()
            if (times != null && times > 1) {
                stringResource(R.string.chat_system_boost_times, author, times.toString())
            } else {
                stringResource(R.string.chat_system_boost, author)
            }
        }
        ApiMessageType.GuildBoostTier1 -> stringResource(R.string.chat_system_boost_tier, author, 1)
        ApiMessageType.GuildBoostTier2 -> stringResource(R.string.chat_system_boost_tier, author, 2)
        ApiMessageType.GuildBoostTier3 -> stringResource(R.string.chat_system_boost_tier, author, 3)
        ApiMessageType.ChannelFollowAdd -> stringResource(R.string.chat_system_follow, author, message.content)
        ApiMessageType.ThreadCreated -> stringResource(R.string.chat_system_thread, author, message.content)
        ApiMessageType.StageStart -> stringResource(R.string.chat_system_stage_start, author, message.content)
        ApiMessageType.StageEnd -> stringResource(R.string.chat_system_stage_end, author, message.content)
        ApiMessageType.StageSpeaker -> stringResource(R.string.chat_system_stage_speaker, author)
        ApiMessageType.StageTopic -> stringResource(R.string.chat_system_stage_topic, author, message.content)
        else -> message.content
    }
}

fun systemMessageIcon(message: DomainMessageSystem): ImageVector = when (message.kind) {
    ApiMessageType.Call -> Icons.Filled.Call
    ApiMessageType.ChannelNameChange, ApiMessageType.ChannelIconChange,
    ApiMessageType.StageTopic -> Icons.Filled.Edit
    ApiMessageType.ChannelPinnedMessage, ApiMessageType.ChannelFollowAdd -> Icons.Filled.Notifications
    ApiMessageType.GuildBoost, ApiMessageType.GuildBoostTier1,
    ApiMessageType.GuildBoostTier2, ApiMessageType.GuildBoostTier3 -> Icons.Filled.Star
    ApiMessageType.ThreadCreated -> Icons.AutoMirrored.Filled.List
    else -> Icons.AutoMirrored.Filled.ArrowForward
}
