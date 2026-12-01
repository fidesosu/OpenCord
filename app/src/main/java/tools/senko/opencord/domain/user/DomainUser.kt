package tools.senko.opencord.domain.user

import androidx.compose.runtime.Immutable
import tools.senko.opencord.db.entity.user.EntityUser
import tools.senko.opencord.domain.Mentionable
import tools.senko.opencord.rest.models.user.ApiUser
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl

@Immutable
abstract class DomainUser : Mentionable {
    abstract val id: Long
    abstract val username: String
    abstract val discriminator: String
    abstract val globalName: String?
    abstract val avatarUrl: String
    abstract val bot: Boolean
    abstract val bio: String?
    abstract val flags: Int // TODO: implement bitfield

    override val formattedMention: String
        get() = "<@$id>"

    /** Users who moved to the 2023 unique usernames have the discriminator "0" */
    val hasLegacyDiscriminator: Boolean
        get() = discriminator != "0"

    /** The name to show: the display name, or the username when there is none */
    val displayName: String
        get() = globalName ?: username

    /** The line under the name: "#1234" for legacy users, "@username" otherwise */
    val formattedDiscriminator: String
        get() = if (hasLegacyDiscriminator) "#$discriminator" else "@$username"

    val tag: String
        get() = if (hasLegacyDiscriminator) "$username#$discriminator" else username

    companion object {
        /** Discord's default avatar for a user without one */
        fun defaultAvatarUrl(id: Long, discriminator: String): String {
            val index = if (discriminator != "0") {
                (discriminator.toIntOrNull() ?: 0) % 5
            } else {
                ((id ushr 22) % 6).toInt()
            }
            return DiscordCdnServiceImpl.getDefaultAvatarUrl(index)
        }
    }
}

fun ApiUser.toDomain(): DomainUser {
    val avatarUrl = avatar
        ?.let { DiscordCdnServiceImpl.getUserAvatarUrl(id.value, it) }
        ?: DomainUser.defaultAvatarUrl(id.value, discriminator)

    return when {
        locale != null -> DomainUserPrivate(
            id = id.value,
            username = username,
            discriminator = discriminator,
            globalName = globalName,
            avatarUrl = avatarUrl,
            bot = bot,
            bio = bio,
            flags = (publicFlags ?: 0) or (privateFlags ?: 0),
            pronouns = pronouns,
            mfaEnabled = mfaEnabled ?: false,
            verified = verified ?: false,
            email = email, // Phone-only accounts have none
            phone = phone,
            locale = locale,
            premiumType = premiumType ?: 0,
        )
        premium != null -> DomainUserPrivateReady(
            id = id.value,
            username = username,
            discriminator = discriminator,
            globalName = globalName,
            avatarUrl = avatarUrl,
            bot = bot,
            bio = bio,
            flags = privateFlags ?: 0,
            mfaEnabled = mfaEnabled ?: false,
            verified = verified ?: false,
            premium = premium,
            purchasedFlags = purchasedFlags ?: 0,
        )
        else -> DomainUserPublic(
            id = id.value,
            username = username,
            discriminator = discriminator,
            globalName = globalName,
            avatarUrl = avatarUrl,
            bot = bot,
            bio = bio,
            flags = (publicFlags ?: 0) or (privateFlags ?: 0),
            pronouns = pronouns,
        )
    }
}

fun EntityUser.toDomain(): DomainUser {
    val avatarUrl = avatarHash
        ?.let { DiscordCdnServiceImpl.getUserAvatarUrl(id, it) }
        ?: DomainUser.defaultAvatarUrl(id, discriminator)

    return DomainUserPublic(
        id = id,
        username = username,
        discriminator = discriminator,
        globalName = globalName,
        avatarUrl = avatarUrl,
        bot = bot,
        bio = bio,
        flags = publicFlags,
        pronouns = pronouns,
    )
}

/** When the account was made (from its snowflake id) */
val DomainUser.createdAt: kotlin.time.Instant
    get() = kotlin.time.Instant.fromEpochMilliseconds((id shr 22) + 1420070400000L)
