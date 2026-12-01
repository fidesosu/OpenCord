package tools.senko.opencord.util

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import tools.senko.opencord.notifications.AppVisibility
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Counts what the gateway connection does over time (connections, full READYs vs resumes, why
 * connections ended, bytes received), split by whether the app was open or only the background
 * service was running. It's for measuring the background connection's cost on a real phone
 * without adb logs, which don't keep a whole night. Shown in Settings → About.
 */
object GatewayStats {
    private const val PREFS = "gateway_stats"
    private const val SINCE = "since"

    @Volatile
    private var prefs: SharedPreferences? = null

    fun install(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).also {
            if (!it.contains(SINCE)) it.edit { putLong(SINCE, System.currentTimeMillis()) }
        }
    }

    private fun scope() = if (AppVisibility.activityAlive) "app" else "bg"

    private fun add(key: String, amount: Long = 1) {
        val p = prefs ?: return
        synchronized(this) {
            p.edit { putLong(key, p.getLong(key, 0) + amount) }
        }
    }

    fun connecting() = add("${scope()}.connects")
    fun ready(bytes: Int) {
        add("${scope()}.readies")
        add("${scope()}.readyBytes", bytes.toLong())
    }

    fun resumed() = add("${scope()}.resumes")
    fun invalidSession() = add("${scope()}.invalidSessions")
    fun zombie() = add("${scope()}.zombies")
    fun failed() = add("${scope()}.failures")
    fun closed(code: Int?) = add("${scope()}.close.${code ?: "none"}")

    /** Compressed bytes as they came over the network */
    fun received(bytes: Int) = add("${scope()}.bytesIn", bytes.toLong())

    fun summary(): String? {
        val p = prefs ?: return null
        val all = p.all
        val format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())
        return buildString {
            appendLine("Since ${format.format(Instant.ofEpochMilli(p.getLong(SINCE, 0)))}")
            for (scope in listOf("app", "bg")) {
                appendLine()
                appendLine(if (scope == "app") "App open:" else "Background only:")
                fun count(name: String) = (all["$scope.$name"] as? Long) ?: 0L
                appendLine("  connections: ${count("connects")}")
                appendLine("  READY: ${count("readies")} (${count("readyBytes") / 1024} KiB inflated)")
                appendLine("  resumed: ${count("resumes")}")
                appendLine("  invalid sessions: ${count("invalidSessions")}")
                appendLine("  heartbeat timeouts: ${count("zombies")}")
                appendLine("  failed to connect: ${count("failures")}")
                appendLine("  received: ${count("bytesIn") / 1024} KiB")
                val closes = all.keys.filter { it.startsWith("$scope.close.") }.sorted()
                if (closes.isNotEmpty()) {
                    appendLine("  close codes: " + closes.joinToString { "${it.substringAfterLast('.')}×${all[it]}" })
                }
            }
        }.trimEnd()
    }

    fun reset() {
        prefs?.edit { clear(); putLong(SINCE, System.currentTimeMillis()) }
    }
}
