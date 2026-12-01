package tools.senko.opencord.domain.user

import androidx.compose.runtime.Immutable

@Immutable
data class DomainUserPrivate(
    override val id: Long,
    override val username: String,
    override val discriminator: String,
    override val globalName: String?,
    override val avatarUrl: String,
    override val bot: Boolean,
    override val bio: String?,
    override val flags: Int,
    val pronouns: String?,
    val mfaEnabled: Boolean,
    val verified: Boolean,
    val email: String?,
    val phone: String?, // TODO: verify this is nullable
    val locale: String,
    /** 0: none, 1: Nitro Classic, 2: Nitro, 3: Nitro Basic; all of them unlock emoji everywhere */
    val premiumType: Int = 0,
) : DomainUser()
