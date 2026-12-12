package tools.senko.opencord.rest.body

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class InteractionPayloadTest {
    private val context = InteractionPayload.Context(
        applicationId = 100,
        guildId = 200,
        channelId = 300,
        sessionId = "session",
        nonce = "1234",
    )

    @Test
    fun buttonPress() {
        val payload = InteractionPayload.component(context, messageId = 400, messageFlags = 64, componentType = 2, customId = "go")
        assertEquals(
            Json.parseToJsonElement(
                """{"type":3,"application_id":"100","guild_id":"200","channel_id":"300","session_id":"session",
                   "nonce":"1234","message_flags":64,"message_id":"400","data":{"component_type":2,"custom_id":"go"}}""",
            ),
            payload,
        )
    }

    @Test
    fun selectChoiceAndNoGuildInDms() {
        val payload = InteractionPayload.component(
            context.copy(guildId = null), messageId = 400, messageFlags = 0, componentType = 3, customId = "pick",
            values = listOf("a", "b"),
        )
        assertNull(payload["guild_id"])
        val data = payload["data"]!!.jsonObject
        assertEquals(3, data["type"]!!.jsonPrimitive.content.toInt())
        assertEquals(listOf("a", "b"), data["values"]!!.jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun commandWithSubcommandKeepsTheWholeCommand() {
        val command = Json.parseToJsonElement(
            """{"id":"10","application_id":"100","version":"11","type":1,"name":"group","description":"d",
               "default_member_permissions":null,"options":[{"type":1,"name":"add","options":[]}]}""",
        ).jsonObject
        val options = CommandOptions.nest(
            path = listOf("add" to 1),
            values = listOf(
                CommandOptions.option(4, "a", JsonPrimitive(1)),
                CommandOptions.option(4, "b", JsonPrimitive(2)),
            ),
        )
        val payload = InteractionPayload.command(context, command, options)

        assertEquals(2, payload["type"]!!.jsonPrimitive.content.toInt())
        val data = payload["data"]!!.jsonObject
        assertEquals("11", data["version"]!!.jsonPrimitive.content)
        assertEquals("10", data["id"]!!.jsonPrimitive.content)
        assertEquals("group", data["name"]!!.jsonPrimitive.content)
        // Sent back exactly as the index gave it, unknown fields too
        assertEquals(command, data["application_command"])
        assertEquals(
            Json.parseToJsonElement("""[{"type":1,"name":"add","options":[{"type":4,"name":"a","value":1},{"type":4,"name":"b","value":2}]}]"""),
            data["options"],
        )
        assertEquals(0, data["attachments"]!!.jsonArray.size)
    }

    @Test
    fun autocompleteMarksTheFocusedOption() {
        val command = Json.parseToJsonElement("""{"id":"10","version":"11","type":1,"name":"fruit"}""").jsonObject
        val options = CommandOptions.nest(emptyList(), listOf(CommandOptions.option(3, "name", JsonPrimitive("ap"), focused = true)))
        val payload = InteractionPayload.command(context, command, options, autocomplete = true)
        assertEquals(4, payload["type"]!!.jsonPrimitive.content.toInt())
        val option = payload["data"]!!.jsonObject["options"]!!.jsonArray.single().jsonObject
        assertEquals("true", option["focused"]!!.jsonPrimitive.content)
        assertFalse(payload.containsKey("message_id"))
    }

    @Test
    fun modalSubmit() {
        val payload = InteractionPayload.modalSubmit(context, modalId = 500, customId = "form", values = listOf("name" to "Senko", "about" to ""))
        assertEquals(5, payload["type"]!!.jsonPrimitive.content.toInt())
        val data = payload["data"]!!.jsonObject
        assertEquals("500", data["id"]!!.jsonPrimitive.content)
        val rows = data["components"]!!.jsonArray.map { it.jsonObject }
        assertEquals(2, rows.size)
        val input = rows[0]["components"]!!.jsonArray.single() as JsonObject
        assertEquals(
            Json.parseToJsonElement("""{"type":4,"custom_id":"name","value":"Senko"}"""),
            input,
        )
    }
}
