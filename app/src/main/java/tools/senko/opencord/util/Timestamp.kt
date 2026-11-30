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
}
