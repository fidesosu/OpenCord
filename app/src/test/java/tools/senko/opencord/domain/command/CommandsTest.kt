package tools.senko.opencord.domain.command

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tools.senko.opencord.rest.models.command.ApiCommandIndex

class CommandsTest {
    private val json = Json { ignoreUnknownKeys = true }

    private val index = json.decodeFromString(
        ApiCommandIndex.serializer(),
        """{
          "applications":[{"id":"1","name":"Test bot","icon":"abc"}],
          "application_commands":[
            {"id":"10","application_id":"1","version":"100","type":1,"name":"echo","description":"Repeats",
             "options":[{"type":3,"name":"text","description":"t","required":true,"max_length":5},
                        {"type":4,"name":"times","description":"n","choices":[{"name":"once","value":1}]},
                        {"type":99,"name":"future","description":"?"}]},
            {"id":"11","application_id":"1","version":"101","type":1,"name":"group","description":"g",
             "options":[{"type":1,"name":"hello","description":"Says hello"},
                        {"type":2,"name":"math","description":"m","options":[
                          {"type":1,"name":"add","description":"Adds","options":[{"type":10,"name":"a","description":"a","min_value":0,"max_value":10}]}]}]},
            {"id":"12","application_id":"1","version":"102","type":2,"name":"Profile","description":""},
            {"id":"13","application_id":"2","version":"103","type":1,"name":"about","description":"From an app not in the list"}
          ]}""",
    )

    private val commands = Commands.fromIndex(index)

    @Test
    fun subcommandsBecomeTheirOwnEntriesAndContextMenusAreLeftOut() {
        assertEquals(listOf("about", "echo", "group hello", "group math add"), commands.map { it.name })

        val add = commands.single { it.name == "group math add" }
        assertEquals(listOf("math" to 2, "add" to 1), add.path)
        assertEquals("Adds", add.description)
        assertEquals(DomainCommandOption.Type.Number, add.options.single().type)

        val echo = commands.single { it.name == "echo" }
        // Unknown option types are dropped
        assertEquals(listOf("text", "times"), echo.options.map { it.name })
        assertEquals("Test bot", echo.applicationName)
        assertTrue(echo.applicationIconUrl!!.contains("/app-icons/1/abc"))
        assertEquals("100", (echo.raw["version"] as JsonPrimitive).content)

        assertEquals("", commands.single { it.name == "about" }.applicationName)
    }

    @Test
    fun searchPrefersPrefixes() {
        assertEquals(listOf("group hello", "group math add"), Commands.search(commands, "gr").map { it.name })
        assertEquals(listOf("group math add"), Commands.search(commands, "add").map { it.name })
        assertEquals(4, Commands.search(commands, " ").size)
    }

    @Test
    fun typedValues() {
        val echo = commands.single { it.name == "echo" }
        val text = echo.options[0]
        val times = echo.options[1]
        assertEquals(JsonPrimitive("hi"), Commands.value(text, " hi "))
        assertNull(Commands.value(text, "too long"))
        assertNull(Commands.value(text, "   "))
        assertEquals(JsonPrimitive(3L), Commands.value(times, "3"))
        assertNull(Commands.value(times, "3.5"))

        val a = commands.single { it.name == "group math add" }.options.single()
        assertEquals(JsonPrimitive(2.5), Commands.value(a, "2,5"))
        assertNull(Commands.value(a, "11"))
        assertNull(Commands.value(a, "NaN"))
    }
}
