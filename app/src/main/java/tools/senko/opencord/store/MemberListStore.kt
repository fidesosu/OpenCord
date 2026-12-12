package tools.senko.opencord.store

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.domain.user.toDomain
import tools.senko.opencord.domain.usersettings.DomainUserStatus
import tools.senko.opencord.domain.usersettings.fromValue
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.GuildMemberListUpdateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.notifications.AppVisibility
import tools.senko.opencord.rest.models.user.ApiUser
import tools.senko.opencord.util.Logger
import java.util.TreeMap

@Immutable
sealed interface MemberListRow {
    @Immutable
    data class Group(val id: String, val name: String, val count: Int) : MemberListRow

    @Immutable
    data class Member(
        val user: DomainUser,
        val nick: String?,
        /** RGB of the member's highest colored role */
        val color: Int?,
        /** Null when offline */
        val status: DomainUserStatus?,
        /** False where Discord sends no presence (DM recipients), so null [status] doesn't mean offline */
        val presenceKnown: Boolean = true,
    ) : MemberListRow {
        val name: String
            get() = nick ?: user.displayName
    }
}

@Immutable
data class MemberListState(
    val guildId: Long,
    val channelId: Long,
    /** Number of rows (group headers and members); rows not received yet are missing from [rows] */
    val size: Int,
    val rows: Map<Int, MemberListRow>,
)

/**
 * The member list (sidebar) of one guild channel at a time, kept up to date by the
 * gateway the same way as in the official client: a subscription (op 37) for ranges
 * of list positions, then GUILD_MEMBER_LIST_UPDATE operations on those positions.
 */
interface MemberListStore {
    val state: StateFlow<MemberListState?>

    suspend fun subscribe(guildId: Long, channelId: Long)

    /** Makes sure the rows around [index] are subscribed to */
    suspend fun ensureLoaded(index: Int)

    fun clear()
}

class MemberListStoreImpl(
    private val gateway: DiscordGateway,
    private val json: Json,
    private val roleStore: RoleStore,
    private val logger: Logger,
) : MemberListStore {
    private val lock = Any()
    private val rows = TreeMap<Int, MemberListRow>()
    private var size = 0
    /** Member counts of the groups, which group items themselves leave out */
    private val groupCounts = mutableMapOf<String, Int>()
    private var guildId = 0L
    private var channelId = 0L
    private var ranges = listOf(0..99)
    /** The subscription was ended while the app was in the background; renewed when it's back */
    private var paused = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<MemberListState?>(null)
    override val state = _state.asStateFlow()

    override suspend fun subscribe(guildId: Long, channelId: Long) {
        synchronized(lock) {
            if (this.guildId == guildId && this.channelId == channelId && !paused) return
            paused = false
            this.guildId = guildId
            this.channelId = channelId
            rows.clear()
            groupCounts.clear()
            size = 0
            ranges = listOf(0..99)
            publish()
        }
        gateway.subscribeToMemberList(guildId, channelId, ranges)
    }

    override suspend fun ensureLoaded(index: Int) {
        val (guild, channel, newRanges) = synchronized(lock) {
            if (guildId == 0L || paused) return
            // Like the official client: the first page plus the pages around what's visible
            val page = index / PAGE_SIZE
            val wanted = (listOf(0) + listOf(page, page + 1))
                .distinct()
                .take(3)
                .map { it * PAGE_SIZE until (it + 1) * PAGE_SIZE }
            if (wanted == ranges) return
            ranges = wanted
            Triple(guildId, channelId, wanted)
        }
        gateway.subscribeToMemberList(guild, channel, newRanges)
    }

    override fun clear() {
        synchronized(lock) {
            guildId = 0L
            channelId = 0L
            paused = false
            rows.clear()
            size = 0
            _state.value = null
        }
    }

    private fun publish() {
        _state.value = if (guildId == 0L) null else MemberListState(
            guildId = guildId,
            channelId = channelId,
            size = size,
            rows = rows.mapValues { (_, row) ->
                if (row is MemberListRow.Group) row.copy(count = groupCounts[row.id] ?: row.count) else row
            },
        )
    }

    private fun apply(data: JsonObject) {
        val eventGuildId = data["guild_id"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: return

        synchronized(lock) {
            if (eventGuildId != guildId) return
            val roles = roleStore.getRoles(guildId)

            data["groups"]?.jsonArray?.let { groups ->
                groupCounts.clear()
                for (group in groups) {
                    val id = group.jsonObject["id"]?.jsonPrimitive?.contentOrNull ?: continue
                    groupCounts[id] = group.jsonObject["count"]?.jsonPrimitive?.intOrNull ?: 0
                }
                size = groupCounts.values.sumOf { if (it > 0) it + 1 else 0 }
            }

            for (opElement in data["ops"]?.jsonArray.orEmpty()) {
                val op = opElement.jsonObject
                when (op["op"]?.jsonPrimitive?.contentOrNull) {
                    "SYNC" -> {
                        val range = op["range"]!!.jsonArray
                        val start = range[0].jsonPrimitive.int
                        val end = range[1].jsonPrimitive.int
                        val items = op["items"]?.jsonArray.orEmpty()
                        rows.subMap(start, true, end, true).clear()
                        items.forEachIndexed { i, item ->
                            parseItem(item.jsonObject, roles)?.let { rows[start + i] = it }
                        }
                    }
                    "INSERT" -> {
                        val index = op["index"]!!.jsonPrimitive.int
                        shift(fromIndex = index, by = 1)
                        parseItem(op["item"]!!.jsonObject, roles)?.let { rows[index] = it }
                    }
                    "UPDATE" -> {
                        val index = op["index"]!!.jsonPrimitive.int
                        parseItem(op["item"]!!.jsonObject, roles)?.let { rows[index] = it }
                    }
                    "DELETE" -> {
                        val index = op["index"]!!.jsonPrimitive.int
                        rows.remove(index)
                        shift(fromIndex = index + 1, by = -1)
                    }
                    "INVALIDATE" -> {
                        val range = op["range"]!!.jsonArray
                        rows.subMap(range[0].jsonPrimitive.int, true, range[1].jsonPrimitive.int, true).clear()
                    }
                }
            }

            publish()
        }
    }

    /** Moves every row at [fromIndex] or after by [by] positions */
    private fun shift(fromIndex: Int, by: Int) {
        val moved = rows.tailMap(fromIndex, true).entries.map { it.key to it.value }
        moved.forEach { rows.remove(it.first) }
        moved.forEach { (index, row) -> rows[index + by] = row }
    }

    private fun parseItem(
        item: JsonObject,
        roles: Map<Long, tools.senko.opencord.rest.models.ApiRole>,
    ): MemberListRow? {
        item["group"]?.jsonObject?.let { group ->
            val id = group["id"]!!.jsonPrimitive.content
            val name = when (id) {
                "online" -> "Online"
                "offline" -> "Offline"
                else -> id.toLongOrNull()?.let { roles[it]?.name } ?: "Members"
            }
            return MemberListRow.Group(
                id = id,
                name = name,
                count = group["count"]?.jsonPrimitive?.intOrNull ?: 0,
            )
        }

        val member = item["member"]?.jsonObject ?: return null
        return try {
            val user = json.decodeFromJsonElement(ApiUser.serializer(), member["user"]!!).toDomain()
            val memberRoles = member["roles"]?.jsonArray.orEmpty()
                .mapNotNull { roles[it.jsonPrimitive.content.toLongOrNull()] }
            val status = member["presence"]?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull
                ?.let { DomainUserStatus.fromValue(it) }

            MemberListRow.Member(
                user = user,
                nick = member["nick"]?.jsonPrimitive?.contentOrNull,
                color = memberRoles.filter { it.color != 0 }.maxByOrNull { it.position }?.color,
                status = status,
            )
        } catch (e: Exception) {
            logger.error("MemberList", "Failed to parse member", e)
            null
        }
    }

    init {
        gateway.onEvent<GuildMemberListUpdateEvent> { apply(it.data) }

        // A new session forgets the subscription
        gateway.onEvent<ReadyEvent> {
            val (guild, channel, currentRanges) = synchronized(lock) {
                if (guildId == 0L || paused) return@onEvent
                if (!AppVisibility.activityAlive) {
                    // Only the notification service is connected: a member list subscription
                    // would stream presence changes nobody sees. The next screen subscribes again.
                    guildId = 0L
                    channelId = 0L
                    rows.clear()
                    _state.value = null
                    return@onEvent
                }
                rows.clear()
                Triple(guildId, channelId, ranges)
            }
            gateway.subscribeToMemberList(guild, channel, currentRanges)
        }

        // Out of sight, the member list is a steady stream of presence and member updates for
        // nothing (the background connection only needs messages), so it's ended after a short
        // grace period that covers quick app switches, and asked for again on return
        scope.launch {
            AppVisibility.foreground.drop(1).collectLatest { foreground ->
                if (foreground) resume() else {
                    delay(BACKGROUND_GRACE_MS)
                    pause()
                }
            }
        }
    }

    private suspend fun pause() {
        val guild = synchronized(lock) {
            if (guildId == 0L || paused) return
            paused = true
            guildId
        }
        runCatching { gateway.unsubscribeFromGuild(guild) }
            .onFailure { logger.error("MemberList", "Couldn't end the member list subscription", it) }
    }

    private suspend fun resume() {
        val (guild, channel, currentRanges) = synchronized(lock) {
            if (guildId == 0L || !paused) return
            paused = false
            // What happened meanwhile wasn't received: start over from a fresh SYNC
            rows.clear()
            Triple(guildId, channelId, ranges)
        }
        runCatching { gateway.subscribeToMemberList(guild, channel, currentRanges) }
            .onFailure { logger.error("MemberList", "Couldn't renew the member list subscription", it) }
    }

    private companion object {
        const val PAGE_SIZE = 100
        const val BACKGROUND_GRACE_MS = 30_000L
    }
}
