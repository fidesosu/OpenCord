package tools.senko.opencord.domain.usersettings

import androidx.compose.runtime.Immutable

@Immutable
enum class DomainThemeSetting(val value: String) {
    Dark("dark"),
    Light("light");

    companion object
}

private val domainThemeSettingByValue = DomainThemeSetting.entries.associateBy { it.value }

fun DomainThemeSetting.Companion.fromValue(value: String): DomainThemeSetting? = domainThemeSettingByValue[value]
