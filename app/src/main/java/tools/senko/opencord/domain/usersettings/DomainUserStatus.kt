package tools.senko.opencord.domain.usersettings

import androidx.compose.runtime.Immutable

@Immutable
enum class DomainUserStatus(val value: String) {
    Online("online"),
    Idle("idle"),
    Dnd("dnd"),
    Invisible("invisible");

    companion object
}

private val domainUserStatusByValue = DomainUserStatus.entries.associateBy { it.value }

fun DomainUserStatus.Companion.fromValue(value: String): DomainUserStatus? = domainUserStatusByValue[value]
