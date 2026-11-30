package tools.senko.opencord.util

import android.content.Context
import android.text.format.DateFormat
import tools.senko.opencord.R
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.*

object Timestamp : KoinComponent {
    private val context: Context by inject()

    /** The user's time format (12/24 hour and locale) */
    private val timeOnlyFormat
        get() = DateFormat.getTimeFormat(context)

    /** The user's short date format (e.g. 30/11/2026 or 11/30/2026) */
    private val dateOnlyFormat
        get() = DateFormat.getDateFormat(context)

    /** A long date, like "November 30, 2026" in the user's locale */
    private val longDateFormat
        get() = DateFormat.getLongDateFormat(context)

    private fun localDate(instant: Instant): LocalDate =
        instant.toLocalDateTime(TimeZone.currentSystemDefault()).date

    /** Days from [target]'s date to today; negative for future dates */
    private fun daysAgo(target: Instant): Long {
        val today = localDate(Clock.System.now()).toEpochDays().toLong()
        return today - localDate(target).toEpochDays().toLong()
    }

    fun getFormattedTimestamp(target: Instant): String {
        val date = Date(target.toEpochMilliseconds())

        return when (daysAgo(target)) {
            -1L -> context.getString(R.string.timestamp_tomorrow, timeOnlyFormat.format(date))
            0L -> context.getString(R.string.timestamp_today, timeOnlyFormat.format(date))
            1L -> context.getString(R.string.timestamp_yesterday, timeOnlyFormat.format(date))
            else -> dateOnlyFormat.format(date)
        }
    }

    /** Just the time, for places that already show the date (like a merged message) */
    fun getFormattedTime(target: Instant): String =
        timeOnlyFormat.format(Date(target.toEpochMilliseconds()))

    /** "Today", "Yesterday" or a long date, for separators between days */
    fun getDayLabel(target: Instant): String {
        return when (daysAgo(target)) {
            0L -> context.getString(R.string.date_today)
            1L -> context.getString(R.string.date_yesterday)
            else -> longDateFormat.format(Date(target.toEpochMilliseconds()))
        }
    }

    fun isSameDay(a: Instant, b: Instant): Boolean = localDate(a) == localDate(b)

    /**
     * A `<t:seconds:style>` timestamp from message text. Styles: t/T time, d/D date,
     * f/F date and time (the default is f), R relative ("in 2 hours").
     */
    fun formatMarkdownTimestamp(epochSeconds: Long, style: Char?): String {
        val millis = epochSeconds * 1000
        val date = Date(millis)
        val locale = context.resources.configuration.locales[0]
        return when (style) {
            't' -> timeOnlyFormat.format(date)
            'T' -> java.text.DateFormat.getTimeInstance(java.text.DateFormat.MEDIUM, locale).format(date)
            'd' -> dateOnlyFormat.format(date)
            'D' -> longDateFormat.format(date)
            'F' -> java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.FULL, java.text.DateFormat.SHORT, locale).format(date)
            'R' -> android.text.format.DateUtils.getRelativeTimeSpanString(
                millis,
                System.currentTimeMillis(),
                android.text.format.DateUtils.MINUTE_IN_MILLIS,
            ).toString()
            else -> "${longDateFormat.format(date)} ${timeOnlyFormat.format(date)}"
        }
    }
}
