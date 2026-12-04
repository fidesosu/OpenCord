package tools.senko.opencord.util

import android.content.Context
import androidx.core.app.LocaleManagerCompat
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.Locale

object DiscordLocale : KoinComponent {
    /**
     * The Discord locale for the app's language (the system's when the app follows it),
     * en-US when Discord has nothing close
     */
    fun getSystemDiscordLocale(): String {
        val context by inject<Context>()
        val locale = LocaleManagerCompat.getApplicationLocales(context).get(0)
            ?: context.resources.configuration.locales.get(0)
        return fromLocale(locale)
    }

    /** [locale] (a language tag) if Discord has it, else the closest Discord locale */
    fun checkDiscordLocale(locale: String): String =
        if (locale in DISCORD_LOCALES) locale else fromLocale(Locale.forLanguageTag(locale))

    /**
     * The Discord locale for [locale]: the same tag when Discord has it (fi, pt-BR), else
     * matched by language and region (de-DE -> de, es-MX -> es-419, pt-PT -> pt-BR,
     * zh-HK -> zh-TW), else en-US
     */
    fun fromLocale(locale: Locale): String {
        val tag = locale.toLanguageTag()
        if (tag in DISCORD_LOCALES) return tag

        // Java's old codes for Indonesian (in) and Norwegian Bokmål/Nynorsk
        val language = when (locale.language) {
            "in" -> "id"
            "nb", "nn" -> "no"
            else -> locale.language
        }
        val region = locale.country
        return when (language) {
            "en" -> if (region == "GB") "en-GB" else "en-US"
            "es" -> if (region.isEmpty() || region == "ES") "es-ES" else "es-419"
            "pt" -> "pt-BR"
            "sv" -> "sv-SE"
            "zh" -> if (locale.script == "Hant" || region in setOf("TW", "HK", "MO")) "zh-TW" else "zh-CN"
            else -> language.takeIf { it in DISCORD_LOCALES } ?: "en-US"
        }
    }

    private val DISCORD_LOCALES = arrayOf(
        "id",
        "da",
        "de",
        "en-GB",
        "en-US",
        "es-ES",
        "es-419",
        "fr",
        "hr",
        "it",
        "lt",
        "hu",
        "nl",
        "no",
        "pl",
        "pt-BR",
        "ro",
        "fi",
        "sv-SE",
        "vi",
        "tr",
        "cs",
        "el",
        "bg",
        "ru",
        "uk",
        "ja",
        "zh-TW",
        "th",
        "zh-CN",
        "ko",
        "hi",
    )
}
