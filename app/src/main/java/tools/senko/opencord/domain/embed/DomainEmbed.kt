package tools.senko.opencord.domain.embed

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import tools.senko.opencord.db.entity.message.EntityEmbed
import tools.senko.opencord.rest.models.ApiColor
import tools.senko.opencord.rest.models.embed.*
import tools.senko.opencord.rest.models.toColor
import tools.senko.opencord.ui.util.toUnsafeImmutableList
import kotlinx.collections.immutable.ImmutableList
import kotlin.time.Instant

@Immutable
data class DomainEmbed(
    val title: String?,
    val description: String?,
    val url: String?,
    val color: Color?,
    val author: ApiEmbedAuthor?,
    val footer: DomainEmbedFooter?,
    val thumbnail: ApiEmbedMedia?,
    val image: ApiEmbedMedia?,
    val video: ApiEmbedMedia?,
    val provider: ApiEmbedProvider?,
    val fields: ImmutableList<ApiEmbedField>?,
    /** "rich", "image", "gifv", "video", "link"... */
    val type: String? = null,
    val flags: Int = 0,
) {
    /** A GIF that Discord turned into a looping video (Tenor, Giphy, uploaded GIF links) */
    val isGifv: Boolean
        get() = type == "gifv"

    /** Discord's scan flagged the embed, or one of its pictures, as explicit media */
    val isExplicit: Boolean
        get() = (flags or (image?.flags ?: 0) or (thumbnail?.flags ?: 0) or (video?.flags ?: 0)) and
            tools.senko.opencord.rest.models.MEDIA_FLAG_EXPLICIT != 0

    // Determines that this should be displayed like an attachment
    val isVideoOnlyEmbed: Boolean
        get() = video?.proxyUrl != null

    /**
     * Only media, like Discord's "image" and "gifv" embeds for a linked picture or GIF:
     * shown as the media itself rather than as a card
     */
    val isMediaOnly: Boolean
        get() = title == null && description == null && author == null && footer == null &&
            fields.isNullOrEmpty() && (image != null || thumbnail != null || video != null)

    val isSpotifyEmbed: Boolean
        get() = provider?.url == "https://spotify.com/"

    val isSpotifyTrack: Boolean
        get() = url?.startsWith("https://open.spotify.com/track") ?: false

    val spotifyEmbedUrl: String? by lazy {
        if (!isSpotifyEmbed) return@lazy null

        url?.replace(
            "https://open.spotify.com/",
            "https://open.spotify.com/embed/",
        )
    }
}

fun ApiEmbed.toDomain(): DomainEmbed {
    return DomainEmbed(
        title = title,
        description = description,
        url = url,
        color = color?.toColor(),
        author = author,
        footer = footer?.toDomain(timestamp),
        thumbnail = thumbnail,
        image = image,
        video = video,
        provider = provider,
        fields = fields?.toUnsafeImmutableList(),
        type = type,
        flags = flags,
    )
}

fun EntityEmbed.toDomain(): DomainEmbed {
    return DomainEmbed(
        title = title,
        description = description,
        url = url,
        color = color?.let { ApiColor(it).toColor() },
        author = author,
        footer = footer?.toDomain(
            timestamp = timestamp?.let { Instant.fromEpochMilliseconds(it) },
        ),
        thumbnail = thumbnail,
        image = image,
        video = video,
        provider = provider,
        fields = fields?.toUnsafeImmutableList(),
        type = type,
        flags = flags,
    )
}
