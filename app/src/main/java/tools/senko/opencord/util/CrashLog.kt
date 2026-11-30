package tools.senko.opencord.util

import android.content.Context
import android.os.Build
import tools.senko.opencord.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.ZonedDateTime

/**
 * Keeps the last crash on disk so it can be read in settings without adb, along with the
 * log lines leading up to it. Only info/warn/error lines are kept: debug lines can hold
 * whole gateway payloads.
 */
object CrashLog {
    private const val MAX_RECENT_LINES = 50
    private val recentLines = ArrayDeque<String>(MAX_RECENT_LINES)

    private fun file(context: Context) = File(context.filesDir, "crash/last-crash.txt")

    fun record(level: Char, tag: String, message: String?, throwable: Throwable?) {
        val line = buildString {
            append(level).append('/').append(tag).append(": ").append(message.orEmpty())
            throwable?.let { append(" (").append(it.javaClass.simpleName).append(": ").append(it.message).append(')') }
        }
        synchronized(recentLines) {
            if (recentLines.size == MAX_RECENT_LINES) recentLines.removeFirst()
            recentLines.addLast(line)
        }
    }

    /** Writes uncaught exceptions to the crash file, then lets the system handle them as before */
    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { write(appContext, thread, throwable) }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun write(context: Context, thread: Thread, throwable: Throwable) {
        val trace = StringWriter().also { throwable.printStackTrace(PrintWriter(it)) }
        val recent = synchronized(recentLines) { recentLines.toList() }

        val text = buildString {
            appendLine("Time: ${ZonedDateTime.now()}")
            appendLine("OpenCord ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}${if (BuildConfig.DEBUG) ", debug" else ""})")
            appendLine("Discord ${BuildConfig.DISCORD_VERSION_NAME} (${BuildConfig.DISCORD_VERSION_CODE})")
            appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Thread: ${thread.name}")
            appendLine()
            append(trace)
            if (recent.isNotEmpty()) {
                appendLine()
                appendLine("Recent log:")
                recent.forEach(::appendLine)
            }
        }

        file(context).apply {
            parentFile?.mkdirs()
            writeText(text)
        }
    }

    fun read(context: Context): String? =
        file(context).takeIf { it.exists() }?.readText()

    fun clear(context: Context) {
        file(context).delete()
    }
}
