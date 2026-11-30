package tools.senko.opencord.util

import android.util.Log
import tools.senko.opencord.BuildConfig

interface Logger {
    fun error(tag: String, message: String?, throwable: Throwable?)
    fun warn(tag: String, message: String, throwable: Throwable?)
    fun info(tag: String, message: String)
    fun debug(tag: String, message: String)
}

class LoggerImpl : Logger {
    private val fieldRegex = """"(login|password|email|phone|token)"\s*:\s*"[^"]+"""".toRegex()

    private fun clean(message: String): String {
        return message.replace(fieldRegex) {
            "\"${it.groupValues[1]}\":\"[OpenCord censored]\""
        }
    }

    override fun error(tag: String, message: String?, throwable: Throwable?) {
        if (message != null || throwable != null) {
            Log.e(tag, message, throwable)
            CrashLog.record('E', tag, message?.let(::clean), throwable)
        }
    }

    override fun warn(tag: String, message: String, throwable: Throwable?) {
        Log.w(tag, message, throwable)
        CrashLog.record('W', tag, clean(message), throwable)
    }

    override fun info(tag: String, message: String) {
        Log.i(tag, message)
        CrashLog.record('I', tag, clean(message), null)
    }

    override fun debug(tag: String, message: String) {
        if (!BuildConfig.DEBUG) return

        for (part in clean(message).chunked(4000)) {
            Log.d(tag, part)
        }
    }
}
