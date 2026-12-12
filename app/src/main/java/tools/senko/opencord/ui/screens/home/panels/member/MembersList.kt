package tools.senko.opencord.ui.screens.home.panels.member

import androidx.compose.ui.res.stringResource
import tools.senko.opencord.R
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import tools.senko.opencord.ui.screens.profile.UserProfileSheet
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tools.senko.opencord.store.MemberListRow
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.components.indicator.UserStatusIcon
import tools.senko.opencord.ui.viewmodel.MembersViewModel

@Composable
fun MembersList(
    viewModel: MembersViewModel,
    modifier: Modifier = Modifier,
    /** The guild the list is for, so profiles show roles there (null in DMs) */
    guildId: Long? = null,
) {
    val listState = rememberLazyListState()
    var profileUserId by remember { mutableStateOf<Long?>(null) }
    profileUserId?.let { userId ->
        UserProfileSheet(userId = userId, guildId = guildId, onDismiss = { profileUserId = null })
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex + listState.layoutInfo.visibleItemsInfo.size }
            .collect { viewModel.onRowVisible(it) }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 1.dp,
        modifier = modifier,
    ) {
        if (viewModel.size == 0) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.members_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Surface
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            // Rows are positions in Discord's synced list, so they keep positional keys;
            // the content type still lets headers and members reuse their own layouts
            items(
                count = viewModel.size,
                contentType = { index ->
                    when (viewModel.rows[index]) {
                        is MemberListRow.Group -> 0
                        is MemberListRow.Member -> 1
                        null -> 2
                    }
                },
            ) { index ->
                when (val row = viewModel.rows[index]) {
                    is MemberListRow.Group -> MemberGroupHeader(row)
                    is MemberListRow.Member -> MemberItem(row, onClick = { profileUserId = row.user.id })
                    null -> MemberPlaceholder()
                }
            }
        }
    }
}

@Composable
private fun MemberGroupHeader(group: MemberListRow.Group) {
    Text(
        text = "${group.name.uppercase()} — ${group.count}",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun MemberItem(member: MemberListRow.Member, onClick: () -> Unit) {
    val offline = member.presenceKnown && member.status == null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.size(36.dp)) {
            OCImage(
                url = member.user.avatarUrl,
                size = OCSize(100, 100),
                contentScale = ContentScale.Crop,
                alpha = if (offline) 0.5f else 1f,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
            if (member.status != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .size(14.dp)
                        .align(Alignment.BottomEnd),
                ) {
                    UserStatusIcon(
                        userStatus = member.status,
                        isStreaming = false,
                        modifier = Modifier.padding(2.dp),
                    )
                }
            }
        }
        Text(
            text = member.name,
            style = MaterialTheme.typography.titleSmall,
            color = member.color?.let { Color(0xFF000000 or it.toLong()) }
                ?: MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun MemberPlaceholder() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = CircleShape,
            tonalElevation = 3.dp,
        ) {}
        Surface(
            modifier = Modifier
                .height(14.dp)
                .width(96.dp),
            shape = MaterialTheme.shapes.small,
            tonalElevation = 3.dp,
        ) {}
    }
}
