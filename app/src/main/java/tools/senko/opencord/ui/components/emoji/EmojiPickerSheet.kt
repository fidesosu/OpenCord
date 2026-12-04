package tools.senko.opencord.ui.components.emoji

import android.view.ContextThemeWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.emoji2.emojipicker.EmojiPickerView
import org.koin.compose.koinInject
import tools.senko.opencord.R
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.domain.emoji.DomainUnicodeEmoji
import tools.senko.opencord.domain.emoji.EmojiRules
import tools.senko.opencord.domain.guild.DomainGuild
import tools.senko.opencord.manager.EmojiFrecency
import tools.senko.opencord.manager.Frecency
import tools.senko.opencord.store.CurrentUserStore
import tools.senko.opencord.store.EmojiStore
import tools.senko.opencord.store.GuildStore
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize

/**
 * Picks an emoji: frequently used ones, each server's custom emoji, and every unicode emoji
 * (AndroidX's picker, with categories and skin tones).
 *
 * Custom emoji the user can't use in [guildId] (null in DMs) are greyed out: without Nitro
 * that's every other server's emoji and all animated ones; without [externalEmoji] (the
 * channel's Use External Emojis) every other server's.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmojiPickerSheet(
    guildId: Long?,
    onPick: (DomainEmoji) -> Unit,
    onDismiss: () -> Unit,
    externalEmoji: Boolean = true,
) {
    val emojiStore = koinInject<EmojiStore>()
    val frecency = koinInject<EmojiFrecency>()
    val currentUserStore = koinInject<CurrentUserStore>()
    val guildStore = koinInject<GuildStore>()

    val allEmojis by emojiStore.emojis.collectAsState()
    val frequent by frecency.frequent.collectAsState()
    val hasNitro = currentUserStore.hasNitro

    var guilds by remember { mutableStateOf<List<DomainGuild>>(emptyList()) }
    LaunchedEffect(Unit) { guilds = guildStore.fetchGuilds() }

    // The open server first, then the others that have emoji
    val emojiGuilds = remember(guilds, allEmojis, guildId) {
        guilds.filter { !allEmojis[it.id].isNullOrEmpty() }
            .sortedByDescending { it.id == guildId }
    }
    val guildOfEmoji = remember(allEmojis) {
        buildMap { allEmojis.forEach { (guild, emojis) -> emojis.forEach { put(it.id, guild) } } }
    }

    fun usable(emoji: DomainEmoji): Boolean = when (emoji) {
        is DomainGuildEmoji -> EmojiRules.canUse(emoji, guildOfEmoji[emoji.id], guildId, hasNitro, externalEmoji)
        else -> true
    }

    // Callers record the pick in EmojiFrecency (reactions also come from the quick row)
    fun pick(emoji: DomainEmoji) = onPick(emoji)

    // Tab 0: frequent, 1..n: servers, last: unicode
    var tab by rememberSaveable { mutableStateOf(0) }
    val unicodeTab = emojiGuilds.size + 1

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(Modifier.navigationBarsPadding()) {
            PrimaryScrollableTabRow(
                selectedTabIndex = tab.coerceAtMost(unicodeTab),
                edgePadding = 8.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Tab(selected = tab == 0, onClick = { tab = 0 }) {
                    TabIcon(stringResource(R.string.emoji_picker_frequent)) {
                        Icon(painterResource(R.drawable.ic_schedule), contentDescription = null)
                    }
                }
                emojiGuilds.forEachIndexed { index, guild ->
                    Tab(selected = tab == index + 1, onClick = { tab = index + 1 }) {
                        TabIcon(guild.name) { GuildTabIcon(guild) }
                    }
                }
                Tab(selected = tab == unicodeTab, onClick = { tab = unicodeTab }) {
                    TabIcon(stringResource(R.string.emoji_picker_unicode)) {
                        Icon(painterResource(R.drawable.ic_mood), contentDescription = null)
                    }
                }
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(420.dp),
            ) {
                when {
                    tab == 0 -> EmojiGrid(
                        // Custom emoji from servers the user has left can't be shown or sent
                        emojis = frequent.filter { it !is DomainGuildEmoji || guildOfEmoji.containsKey(it.id) },
                        usable = ::usable,
                        onPick = ::pick,
                    )
                    tab < unicodeTab -> EmojiGrid(
                        emojis = allEmojis[emojiGuilds[tab - 1].id].orEmpty(),
                        usable = ::usable,
                        onPick = ::pick,
                    )
                    else -> UnicodePicker(onPick = { pick(DomainUnicodeEmoji(it)) })
                }
            }
        }
    }
}

@Composable
private fun TabIcon(label: String, content: @Composable () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(vertical = 12.dp)
            .size(28.dp)
            .semantics { contentDescription = label },
    ) { content() }
}

@Composable
private fun GuildTabIcon(guild: DomainGuild) {
    if (guild.iconUrl != null) {
        OCImage(
            url = guild.iconUrl,
            size = OCSize(64, 64),
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape),
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
        ) {
            Text(
                text = guild.iconText,
                fontSize = 10.sp,
                maxLines = 1,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun EmojiGrid(
    emojis: List<DomainEmoji>,
    usable: (DomainEmoji) -> Boolean,
    onPick: (DomainEmoji) -> Unit,
) {
    val lockedLabel = stringResource(R.string.emoji_picker_locked)
    LazyVerticalGrid(
        columns = GridCells.Fixed(8),
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(emojis, key = { Frecency.keyOf(it) ?: it.toString() }) { emoji ->
            val enabled = usable(emoji)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = enabled) { onPick(emoji) }
                    .alpha(if (enabled) 1f else 0.3f)
                    .semantics {
                        contentDescription = when (emoji) {
                            is DomainGuildEmoji -> ":${emoji.name}:" + if (enabled) "" else ", $lockedLabel"
                            is DomainUnicodeEmoji -> emoji.emoji
                            else -> ""
                        }
                    },
            ) {
                when (emoji) {
                    is DomainGuildEmoji -> OCImage(
                        url = emoji.url,
                        size = OCSize(96, 96),
                        modifier = Modifier.size(32.dp),
                    )
                    is DomainUnicodeEmoji -> Text(text = emoji.emoji, fontSize = 26.sp)
                    else -> {}
                }
            }
        }
    }
}

@Composable
private fun UnicodePicker(onPick: (String) -> Unit) {
    // The picker is a View and styles itself from its Context's theme, so give it one that
    // matches the app's light/dark colors (not the system setting, which may differ)
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    AndroidView(
        factory = { context ->
            val theme = if (dark) {
                androidx.appcompat.R.style.Theme_AppCompat_NoActionBar
            } else {
                androidx.appcompat.R.style.Theme_AppCompat_Light_NoActionBar
            }
            EmojiPickerView(ContextThemeWrapper(context, theme)).apply {
                emojiGridColumns = 8
                setOnEmojiPickedListener { onPick(it.emoji) }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}
