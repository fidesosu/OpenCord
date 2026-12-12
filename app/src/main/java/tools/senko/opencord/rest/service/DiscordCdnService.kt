package tools.senko.opencord.rest.service

import tools.senko.opencord.BuildConfig

interface DiscordCdnService

class DiscordCdnServiceImpl : DiscordCdnService {
    companion object {
        private const val BASE = BuildConfig.URL_CDN

        fun getDefaultAvatarUrl(avatar: Int): String {
            return "$BASE/embed/avatars/$avatar.png"
        }

        fun getChannelIconUrl(channelId: Long, iconHash: String): String {
            return "$BASE/channel-icons/$channelId/$iconHash.webp?size=100"
        }

        fun getUserAvatarUrl(userId: Long, avatarHash: String): String {
            return "$BASE/avatars/${userId}/$avatarHash.webp?size=100"
        }

        fun getApplicationIconUrl(applicationId: Long, iconHash: String): String {
            return "$BASE/app-icons/$applicationId/$iconHash.webp?size=64"
        }

        fun getBadgeIconUrl(iconHash: String): String {
            return "$BASE/badge-icons/$iconHash.png"
        }

        fun getUserBannerUrl(userId: Long, bannerHash: String): String {
            return "$BASE/banners/$userId/$bannerHash.webp?size=600"
        }

        fun getGuildIconUrl(guildId: Long, iconHash: String): String {
            return "$BASE/icons/$guildId/$iconHash.webp?size=128"
        }

        fun getGuildBannerUrl(guildId: Long, iconHash: String): String {
            return "$BASE/banners/$guildId/$iconHash.webp?size=1024"
        }

        /** The invite background of a server */
        fun getGuildSplashUrl(guildId: Long, splashHash: String): String {
            return "$BASE/splashes/$guildId/$splashHash.webp?size=480"
        }

        /** Longest side asked of the media proxy for pictures in chat; the viewer loads the original */
        const val MAX_PREVIEW_SIDE = 1280

        /** [width]×[height] scaled down to fit [maxSide], keeping the aspect ratio */
        fun previewSize(width: Int, height: Int, maxSide: Int = MAX_PREVIEW_SIDE): Pair<Int, Int> {
            val w = width.coerceAtLeast(1)
            val h = height.coerceAtLeast(1)
            val scale = minOf(1f, maxSide.toFloat() / maxOf(w, h))
            return (w * scale).toInt().coerceAtLeast(1) to (h * scale).toInt().coerceAtLeast(1)
        }

        /**
         * A media proxy URL resized by Discord to at most [maxSide], so a photo in chat
         * isn't downloaded and decoded at full resolution
         */
        fun getMediaPreviewUrl(proxyUrl: String, width: Int, height: Int, maxSide: Int = MAX_PREVIEW_SIDE): String {
            val (w, h) = previewSize(width, height, maxSide)
            val separator = if ('?' in proxyUrl) '&' else '?'
            return "$proxyUrl${separator}width=$w&height=$h"
        }

        fun getGuildEmojiUrl(emojiId: Long, animated: Boolean): String {
            val ext = if (animated) "gif" else "webp"
            return "$BASE/emojis/$emojiId.$ext?size=64&quality=lossless"
        }
    }
}
