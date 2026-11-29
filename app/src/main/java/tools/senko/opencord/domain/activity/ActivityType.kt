package tools.senko.opencord.domain.activity

import androidx.compose.runtime.Immutable

@Immutable
enum class ActivityType(val value: Int) {
    Game(0),
    Streaming(1),
    Listening(2),
    Watching(3),
    Custom(4),
    Competing(5),
    Unknown(-1);

    companion object
}

private val activityTypeByValue = ActivityType.entries.associateBy { it.value }

fun ActivityType.Companion.fromValue(value: Int): ActivityType? = activityTypeByValue[value]
