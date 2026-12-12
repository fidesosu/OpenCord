package tools.senko.opencord.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.foundation.clickable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import tools.senko.opencord.rest.models.user.ApiProfileBadge
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tools.senko.opencord.domain.usersettings.DomainUserStatus
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.components.indicator.StatusBadge

/** A profile's accent color (RGB from Discord) as a Compose color */
fun profileAccent(rgb: Int?): Color? = rgb?.let { Color(0xFF000000 or it.toLong()) }

/**
 * The top of a profile: the banner (or the accent color when there is none), with the avatar
 * overlapping its bottom edge. [actions] sit at the bottom end, beside the avatar.
 */
@Composable
fun ProfileBanner(
    bannerUrl: String?,
    accentColor: Color?,
    avatarUrl: String,
    status: DomainUserStatus?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Box(modifier = modifier.fillMaxWidth().height(150.dp)) {
        if (bannerUrl != null) {
            OCImage(
                url = bannerUrl,
                size = OCSize(600, 240),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(110.dp),
            )
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(accentColor ?: MaterialTheme.colorScheme.primaryContainer),
            )
        }
        Box(
            modifier = Modifier
                .padding(start = 16.dp)
                .align(Alignment.BottomStart)
                .size(84.dp),
        ) {
            // A ring in the sheet's color separates the avatar from the banner
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(5.dp),
            ) {
                OCImage(
                    url = avatarUrl.replace("size=100", "size=256"),
                    size = OCSize(256, 256),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
            }
            // Outside the clipped circle, so the whole dot shows
            if (status != null) {
                StatusBadge(
                    status = status,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-2).dp, y = (-2).dp)
                        .size(24.dp),
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 4.dp),
            content = actions,
        )
    }
}

/** The name, with the username and pronouns under it, and the user's badges beside them */
@Composable
fun ProfileName(
    name: String,
    username: String,
    pronouns: String?,
    modifier: Modifier = Modifier,
    badges: List<ApiProfileBadge> = emptyList(),
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        NameAndHandle(name, username, pronouns, Modifier.weight(1f))
        if (badges.isNotEmpty()) {
            ProfileBadges(badges)
        }
    }
}

@Composable
private fun NameAndHandle(name: String, username: String, pronouns: String?, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(
            text = name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = buildString {
                append(username)
                pronouns?.takeIf { it.isNotBlank() }?.let { append(" • ").append(it) }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A titled card, the building block of the profile sheets */
@Composable
fun ProfileSection(
    title: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
        }
    }
}

/** The badges in a small pill; tapping one says what it is */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileBadges(badges: List<ApiProfileBadge>) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .widthIn(max = 148.dp)
                .padding(horizontal = 6.dp, vertical = 5.dp),
        ) {
            for (badge in badges) {
                Badge(badge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Badge(badge: ApiProfileBadge) {
    val tooltip = rememberTooltipState()
    val scope = rememberCoroutineScope()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(badge.description) } },
        state = tooltip,
    ) {
        OCImage(
            url = DiscordCdnServiceImpl.getBadgeIconUrl(badge.icon),
            size = OCSize(64, 64),
            contentDescription = badge.description,
            modifier = Modifier
                .size(22.dp)
                .clickable { scope.launch { tooltip.show() } },
        )
    }
}
