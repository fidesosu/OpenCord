package tools.senko.opencord.gateway.dto

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MessageDeleteDataTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun aDmDeleteHasNoGuild() {
        val data = json.decodeFromString(MessageDeleteData.serializer(), """{"id":"2","channel_id":"1"}""")
        assertEquals(2L, data.messageId.value)
        assertNull(data.guildId)
    }

    @Test
    fun bulkDeleteSplitsIntoSingleDeletes() {
        val data = json.decodeFromString(
            MessageDeleteBulkData.serializer(),
            """{"ids":["10","11","12"],"channel_id":"5","guild_id":"9"}""",
        )
        val single = data.split()
        assertEquals(listOf(10L, 11L, 12L), single.map { it.messageId.value })
        assertEquals(setOf(5L), single.map { it.channelId.value }.toSet())
        assertEquals(setOf(9L), single.map { it.guildId?.value }.toSet())
    }
}
