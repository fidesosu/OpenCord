package tools.senko.opencord.util

/** Links to Discord that OpenCord opens itself instead of in the browser */
sealed interface DiscordLink {
    /** discord.com/channels/{guild or @me}/{channel}[/{message}] */
    data class Channel(val guildId: Long?, val channelId: Long, val messageId: Long?) : DiscordLink

    /** discord.gg/{code} or discord.com/invite/{code} */
    data class Invite(val code: String) : DiscordLink
}

object DiscordLinks {
    private val HOSTS = setOf(
        "discord.com", "www.discord.com", "ptb.discord.com", "canary.discord.com",
        "discordapp.com", "www.discordapp.com",
    )
    private val INVITE_HOSTS = setOf("discord.gg", "www.discord.gg")
    private val CODE = Regex("""[A-Za-z0-9-]{2,32}""")

    private val URL = Regex("""https?://[^\s<>()]+""")

    /** The invite codes linked in [text], in order and without repeats */
    fun inviteCodes(text: String): List<String> =
        URL.findAll(text)
            .mapNotNull { (parse(it.value.trimEnd('.', ',', '!', '?', ')', '>')) as? DiscordLink.Invite)?.code }
            .distinct()
            .toList()

    fun parse(url: String): DiscordLink? {
        val uri = runCatching { java.net.URI(url.trim()) }.getOrNull() ?: return null
        if (uri.scheme != "https" && uri.scheme != "http" && uri.scheme != "discord") return null
        val host = uri.host?.lowercase() ?: return null
        val parts = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }

        if (host in INVITE_HOSTS) {
            val code = parts.firstOrNull()?.takeIf { CODE.matches(it) } ?: return null
            return DiscordLink.Invite(code)
        }
        if (host !in HOSTS) return null

        return when (parts.firstOrNull()) {
            "invite" -> parts.getOrNull(1)?.takeIf { CODE.matches(it) }?.let { DiscordLink.Invite(it) }
            "channels" -> {
                val guild = parts.getOrNull(1) ?: return null
                val channelId = parts.getOrNull(2)?.toLongOrNull() ?: return null
                val guildId = if (guild == "@me") null else guild.toLongOrNull() ?: return null
                DiscordLink.Channel(guildId, channelId, parts.getOrNull(3)?.toLongOrNull())
            }
            else -> null
        }
    }
}
