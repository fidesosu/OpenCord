package tools.senko.opencord.ui.components.guild.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tools.senko.opencord.R
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.viewmodel.GuildsViewModel.GuildItem

/** A folder's color (Discord's RGB), or the theme's when it has none */
@Composable
@ReadOnlyComposable
fun folderColor(rgb: Int?): Color =
    if (rgb == null) MaterialTheme.colorScheme.primary else Color(0xFF000000.toInt() or rgb)

/**
 * The folder itself: closed, a 2x2 preview of its first servers on a tint of its color;
 * open, a folder icon in its color (its servers follow in the list).
 */
@Composable
fun GuildsListFolderIcon(folder: GuildItem.Folder) {
    val color = folderColor(folder.color)
    Surface(
        color = color.copy(alpha = if (folder.expanded) 0f else 0.3f),
        modifier = Modifier.size(48.dp),
    ) {
        if (folder.expanded) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_folder),
                    contentDescription = folder.name,
                    tint = color,
                    modifier = Modifier.size(26.dp),
                )
            }
        } else {
            val preview = folder.guilds.take(4)
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.fillMaxSize().padding(6.dp),
            ) {
                for (row in preview.chunked(2)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (guild in row) MiniGuildIcon(guild)
                    }
                }
                if (preview.size <= 2) Spacer(Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun MiniGuildIcon(item: GuildItem.Guild) {
    val guild = item.data
    val shape = RoundedCornerShape(5.dp)
    if (guild.iconUrl != null) {
        OCImage(
            url = guild.iconUrl,
            size = OCSize(64, 64),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(16.5.dp).clip(shape),
        )
    } else {
        Surface(shape = shape, tonalElevation = 3.dp, modifier = Modifier.size(16.5.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text(guild.iconText.take(1), fontSize = 9.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/**
 * The tinted column behind an open folder: from its folder icon ([top]) down to its last
 * server ([bottom]), reaching over the list's [gap] so it reads as one piece.
 */
fun Modifier.folderBackground(color: Color, top: Boolean, bottom: Boolean, gap: Dp): Modifier = drawBehind {
    val width = 56.dp.toPx()
    val left = (size.width - width) / 2
    val pad = 4.dp.toPx()
    val radius = CornerRadius(16.dp.toPx())
    val startY = if (top) -pad else 0f
    val endY = size.height + if (bottom) pad else gap.toPx()
    val path = Path().apply {
        addRoundRect(
            RoundRect(
                rect = androidx.compose.ui.geometry.Rect(Offset(left, startY), Size(width, endY - startY)),
                topLeft = if (top) radius else CornerRadius.Zero,
                topRight = if (top) radius else CornerRadius.Zero,
                bottomLeft = if (bottom) radius else CornerRadius.Zero,
                bottomRight = if (bottom) radius else CornerRadius.Zero,
            ),
        )
    }
    drawPath(path, color)
}
