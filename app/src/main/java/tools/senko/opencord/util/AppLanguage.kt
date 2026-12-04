package tools.senko.opencord.util

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import tools.senko.opencord.BuildConfig
import java.util.Locale

/**
 * The app's own language, apart from the system's: Android 13+ keeps it per app (also set from
 * the system settings), older versions through AppCompat's stored locales.
 */
object AppLanguage {
    /** The translations to choose from, as language tags (fi-FI) */
    val available: List<String> get() = BuildConfig.APP_LOCALES.toList()

    /** The chosen language's tag, null to follow the system */
    val current: String?
        get() = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()

    /** Switches the app to [tag]'s language, or back to the system's with null; activities restart */
    fun set(tag: String?) {
        AppCompatDelegate.setApplicationLocales(
            if (tag == null) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
        )
    }

    /**
     * [tag]'s language named in itself ("Suomi"), with the country only where two translations
     * share the language ("Português (Brasil)")
     */
    fun displayName(tag: String): String {
        val locale = Locale.forLanguageTag(tag)
        val shared = available.count { Locale.forLanguageTag(it).language == locale.language } > 1
        val name = if (shared) locale.getDisplayName(locale) else locale.getDisplayLanguage(locale)
        return name.replaceFirstChar { it.titlecase(locale) }
    }
}
