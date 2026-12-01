package tools.senko.opencord.ui.screens.home.panels.channel

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tools.senko.opencord.R
import tools.senko.opencord.domain.channel.DomainTextChannel
import tools.senko.opencord.domain.channel.DomainVoiceChannel
import tools.senko.opencord.domain.channel.DomainAnnouncementChannel
import tools.senko.opencord.domain.channel.DomainForumChannel
import tools.senko.opencord.domain.channel.DomainThreadChannel
import androidx.compose.runtime.key
import androidx.compose.ui.text.style.TextOverflow
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.channel.list.ChannelListCategoryItem
import tools.senko.opencord.ui.components.channel.list.ChannelListRegularItem
import tools.senko.opencord.ui.util.ContentAlpha
import tools.senko.opencord.ui.util.ProvideContentAlpha
import tools.senko.opencord.ui.viewmodel.ChannelsViewModel

@Composable
fun ChannelsListLoaded(
    onChannelSelect: (Long) -> Unit,
    onCategoryClick: (Long) -> Unit,
    selectedChannelId: Long,
    bannerUrl: String?,
    boostLevel: Int,
    guildName: String,
    categoryChannels: SnapshotStateMap<Long, ChannelsViewModel.CategoryItemData>,
    noCategoryChannels: SnapshotStateMap<Long, ChannelsViewModel.ChannelItemData>,
    modifier: Modifier = Modifier,
    lazyListState: LazyListState = rememberLazyListState(),
    onChannelLongClick: (ChannelsViewModel.ChannelItemData) -> Unit = {},
) {
    val sortedCategoryChannels by remember(categoryChannels) {
        derivedStateOf {
            categoryChannels.values.sortedWith { a, b -> a.channel compareTo b.channel }
        }
    }
    val sortedNoCategoryChannels by remember(noCategoryChannels) {
        derivedStateOf {
            noCategoryChannels.values.sortedWith { a, b -> a.channel compareTo b.channel }
        }
    }

    LazyColumn(
        modifier = modifier,
        state = lazyListState,
    ) {
        item(key = "CHANNEL_HEADER") {
            Box(
                modifier = Modifier
                    .fillParentMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(bottom = 8.dp),
            ) {
                if (bannerUrl != null) {
                    OCImage(
                        url = bannerUrl,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillParentMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .height(150.dp),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillParentMaxWidth()
                            .background(
                                brush = Brush.verticalGradient(
                                    // A scrim over the banner image, not a theme color
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.55f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopStart)
                        .padding(top = 14.dp, start = 18.dp, end = 18.dp),
                ) {
                    val boostIcon = when (boostLevel to (bannerUrl != null)) {
                        1 to false -> R.drawable.ic_guild_badge_premium_tier_1
                        1 to true -> R.drawable.ic_guild_badge_premium_tier_1_banner
                        2 to false -> R.drawable.ic_guild_badge_premium_tier_2
                        2 to true -> R.drawable.ic_guild_badge_premium_tier_2_banner
                        3 to false -> R.drawable.ic_guild_badge_premium_tier_3
                        3 to true -> R.drawable.ic_guild_badge_premium_tier_3_banner
                        else -> null
                    }
                    if (boostIcon != null) {
                        Icon(
                            painter = painterResource(id = boostIcon),
                            contentDescription = stringResource(R.string.guild_boost_level),
                            modifier = Modifier.size(20.dp),
                            tint = Color.Unspecified,
                        )
                    }
                    // Over a banner the name sits on a dark scrim, so it's always light there
                    Text(
                        text = guildName,
                        fontWeight = FontWeight.SemiBold,
                        color = if (bannerUrl != null) Color.White else Color.Unspecified,
                        style = if (bannerUrl != null) {
                            MaterialTheme.typography.titleLarge.copy(
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.6f),
                                    offset = Offset(0f, 2f),
                                    blurRadius = 6f,
                                ),
                            )
                        } else {
                            MaterialTheme.typography.titleLarge
                        },
                    )
                }
            }
        }

        items(sortedNoCategoryChannels, key = { it.channel.id }) { itemChannel ->
            ChannelItem(
                itemData = itemChannel,
                isSelected = selectedChannelId == itemChannel.channel.id,
                onClick = { onChannelSelect(itemChannel.channel.id) },
                selectedChannelId = selectedChannelId,
                onThreadClick = onChannelSelect,
                onLongClick = onChannelLongClick,
            )
        }

        for (categoryItem in sortedCategoryChannels) {
            item(key = categoryItem.channel.id) {
                ProvideContentAlpha(ContentAlpha.medium) {
                    val iconRotation by animateFloatAsState(
                        targetValue = if (categoryItem.collapsed) -90f else 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow,
                        ),
                    )
                    ChannelListCategoryItem(
                        modifier = Modifier.padding(
                            top = 14.dp,
                            bottom = 2.dp,
                        ),
                        title = {
                            Text(categoryItem.channel.name.uppercase())
                        },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                                contentDescription = stringResource(R.string.channels_collapse_category),
                                modifier = Modifier.rotate(iconRotation),
                            )
                        },
                        onClick = {
                            onCategoryClick(categoryItem.channel.id)
                        },
                    )
                }
            }

            if (!categoryItem.collapsed) {
                items(
                    items = categoryItem.channelsSorted,
                    key = { it.channel.id },
                ) { itemChannel ->
                    ChannelItem(
                        itemData = itemChannel,
                        isSelected = selectedChannelId == itemChannel.channel.id,
                        onClick = { onChannelSelect(itemChannel.channel.id) },
                        selectedChannelId = selectedChannelId,
                        onThreadClick = onChannelSelect,
                        onLongClick = onChannelLongClick,
                    )
                }
            }
        }
    }
}

@Composable
fun ChannelItem(
    itemData: ChannelsViewModel.ChannelItemData,
    isSelected: Boolean,
    onClick: () -> Unit,
    selectedChannelId: Long = 0L,
    onThreadClick: (Long) -> Unit = {},
    onLongClick: (ChannelsViewModel.ChannelItemData) -> Unit = {},
) {
    val channel = itemData.channel
    val icon = when (channel) {
        is DomainTextChannel -> R.drawable.ic_tag
        is DomainAnnouncementChannel -> R.drawable.ic_channel_announcements
        is DomainForumChannel -> R.drawable.ic_forum
        is DomainVoiceChannel -> if (channel.isStage) R.drawable.ic_stage else R.drawable.ic_volume_up
        is DomainThreadChannel -> R.drawable.ic_thread
        else -> return
    }
    val isVoice = channel is DomainVoiceChannel

    Column {
        ChannelListRegularItem(
            modifier = Modifier
                .padding(bottom = 2.dp)
                .then(if (channel is DomainThreadChannel) Modifier.padding(start = 24.dp) else Modifier),
            title = {
                Text(
                    text = channel.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            icon = {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = if (channel is DomainThreadChannel) Modifier.size(18.dp) else Modifier,
                )
            },
            // Voice channels can't be joined yet
            selected = !isVoice && isSelected,
            showUnread = !isVoice && itemData.isUnread,
            muted = itemData.muted,
            mentionCount = if (isVoice) 0 else itemData.mentionCount,
            onClick = if (isVoice) ({}) else onClick,
            onLongClick = { onLongClick(itemData) },
        )

        for (thread in itemData.threadsSorted) {
            key(thread.channel.id) {
                ChannelItem(
                    itemData = thread,
                    isSelected = selectedChannelId == thread.channel.id,
                    onClick = { onThreadClick(thread.channel.id) },
                    onLongClick = onLongClick,
                )
            }
        }
    }
}
