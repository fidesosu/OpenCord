package tools.senko.opencord.domain.emoji

/** Which custom emoji the user may send or react with */
object EmojiRules {
    /**
     * @param from the server [emoji] belongs to, null when it isn't from one of the user's servers
     * @param guildId where it would be used, null in DMs
     * @param externalAllowed whether Use External Emojis is allowed there (ignored in DMs)
     */
    fun canUse(
        emoji: DomainGuildEmoji,
        from: Long?,
        guildId: Long?,
        hasNitro: Boolean,
        externalAllowed: Boolean,
    ): Boolean = when {
        from == null -> false
        // A server's own emoji; animated ones need Nitro
        from == guildId -> hasNitro || !emoji.animated
        // Another server's: Nitro, and in servers also the channel's Use External Emojis
        else -> hasNitro && (guildId == null || externalAllowed)
    }
}
