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

        fun getUserBannerUrl(userId: Long, bannerHash: String): String {
            return "$BASE/banners/$userId/$bannerHash.webp?size=600"
        }

        fun getGuildIconUrl(guildId: Long, iconHash: String): String {
            return "$BASE/icons/$guildId/$iconHash.webp?size=128"
        }

        fun getGuildBannerUrl(guildId: Long, iconHash: String): String {
            return "$BASE/banners/$guildId/$iconHash.webp?size=1024"
        }

        fun getGuildEmojiUrl(emojiId: Long, animated: Boolean): String {
            val ext = if (animated) "gif" else "webp"
            return "$BASE/emojis/$emojiId.$ext?size=64&quality=lossless"
        }
    }
}
