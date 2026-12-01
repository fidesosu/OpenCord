package tools.senko.opencord.ui.screens.home.panels.guild

import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import tools.senko.opencord.ui.components.guild.list.GuildsListHeaderItem
import tools.senko.opencord.ui.components.guild.list.GuildsListItemImage
import tools.senko.opencord.ui.components.guild.list.GuildsListTextItem
import tools.senko.opencord.ui.components.guild.list.RegularGuildItem
import tools.senko.opencord.ui.viewmodel.GuildsViewModel.GuildItem

@Composable
fun GuildsListLoaded(
    items: SnapshotStateList<GuildItem>,
    onGuildSelect: (Long) -> Unit,
    onDirectMessagesSelect: () -> Unit,
    directMessagesSelected: Boolean,
    modifier: Modifier = Modifier,
    directMessagesMentions: Int = 0,
    onGuildLongClick: (GuildItem.Guild) -> Unit = {},
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        items(items, key = { it.key }) { item ->
            when (item) {
                is GuildItem.Header -> {
                    RegularGuildItem(
                        modifier = Modifier.fillParentMaxWidth(),
                        selected = directMessagesSelected,
                        showIndicator = false,
                        mentionCount = directMessagesMentions,
                        onClick = onDirectMessagesSelect,
                    ) {
                        GuildsListHeaderItem()
                    }
                }

                is GuildItem.Divider -> {
                    Divider(
                        modifier = Modifier
                            .fillParentMaxWidth(0.55f)
                            .padding(bottom = 4.dp, top = 2.dp)
                            .clip(MaterialTheme.shapes.medium),
                        thickness = 2.dp,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }

                is GuildItem.Guild -> {
                    val guild = item.data

                    RegularGuildItem(
                        modifier = Modifier.fillParentMaxWidth(),
                        selected = item.selected,
                        showIndicator = item.unread,
                        mentionCount = item.mentionCount,
                        onClick = { onGuildSelect(guild.id) },
                        onLongClick = { onGuildLongClick(item) },
                    ) {
                        // Muted servers fade back, like in the official client
                        Box(Modifier.alpha(if (item.muted && !item.selected) 0.4f else 1f)) {
                            if (guild.iconUrl != null) {
                                GuildsListItemImage(
                                    url = guild.iconUrl,
                                )
                            } else {
                                GuildsListTextItem(
                                    iconText = guild.iconText,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
