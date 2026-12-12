package tools.senko.opencord.domain.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tools.senko.opencord.rest.models.message.ApiMessageExtras
import tools.senko.opencord.rest.models.message.ApiMessageFlags

class ComponentsTest {
    private fun extras(json: String) = ApiMessageExtras.fromJson(json)!!

    @Test
    fun buttonsAndSelectsInRows() {
        val components = extras(
            """{"components":[
                {"type":1,"components":[
                    {"type":2,"style":1,"label":"Go","custom_id":"go"},
                    {"type":2,"style":5,"label":"Site","url":"https://example.com"},
                    {"type":2,"style":4,"custom_id":"x","emoji":{"id":"12","name":"boom","animated":true},"disabled":true}
                ]},
                {"type":1,"components":[
                    {"type":3,"custom_id":"pick","placeholder":"Pick","min_values":1,"max_values":2,
                     "options":[{"label":"A","value":"a","default":true},{"label":"B","value":"b","emoji":{"name":"🍌"}}]}
                ]},
                {"type":1,"components":[{"type":5,"custom_id":"who"}]}
            ]}""",
        ).domainComponents

        val buttons = (components[0] as DomainComponent.ActionRow).children.map { it as DomainComponent.Button }
        assertEquals(DomainComponent.Button.Style.Primary, buttons[0].style)
        assertEquals("go", buttons[0].customId)
        assertEquals(DomainComponent.Button.Style.Link, buttons[1].style)
        assertEquals("https://example.com", buttons[1].url)
        assertTrue(buttons[2].disabled)
        assertEquals(12L, buttons[2].emoji?.id)
        assertTrue(buttons[2].emoji!!.url!!.contains("/emojis/12.gif"))

        val select = (components[1] as DomainComponent.ActionRow).children.single() as DomainComponent.Select
        assertEquals(DomainComponent.Select.Kind.Text, select.kind)
        assertEquals(2, select.maxValues)
        assertTrue(select.options[0].default)
        assertEquals("🍌", select.options[1].emoji?.name)
        assertNull(select.options[1].emoji?.url)

        val userSelect = (components[2] as DomainComponent.ActionRow).children.single() as DomainComponent.Select
        assertEquals(DomainComponent.Select.Kind.User, userSelect.kind)
    }

    @Test
    fun layoutComponents() {
        val parsedExtras = extras(
            """{"flags":32768,"components":[
                {"type":17,"accent_color":15245883,"components":[
                    {"type":10,"content":"## Title"},
                    {"type":14,"divider":false,"spacing":2},
                    {"type":9,"components":[{"type":10,"content":"side"}],
                     "accessory":{"type":11,"media":{"url":"https://cdn/x.png","width":10,"height":20}}},
                    {"type":12,"items":[{"media":{"url":"https://cdn/a.png"}},{"media":{"url":"https://cdn/b.mp4","content_type":"video/mp4"},"spoiler":true}]},
                    {"type":13,"file":{"url":"attachment://notes.txt"},"name":"notes.txt","size":42}
                ]},
                {"type":99,"whatever":true}
            ]}""",
        )
        assertTrue(parsedExtras.hasFlag(ApiMessageFlags.COMPONENTS_V2))
        val parsed = parsedExtras.domainComponents
        // The unknown kind is left out
        assertEquals(1, parsed.size)

        val container = parsed.single() as DomainComponent.Container
        assertEquals(15245883, container.accentColor)
        assertEquals("## Title", (container.children[0] as DomainComponent.TextDisplay).content)
        val separator = container.children[1] as DomainComponent.Separator
        assertFalse(separator.divider)
        assertTrue(separator.large)
        val section = container.children[2] as DomainComponent.Section
        assertEquals(20, (section.accessory as DomainComponent.Thumbnail).media.height)
        val gallery = container.children[3] as DomainComponent.MediaGallery
        assertTrue(gallery.items[1].media.isVideo)
        assertTrue(gallery.items[1].spoiler)
        val file = container.children[4] as DomainComponent.File
        assertEquals("notes.txt", file.name)
        assertEquals(42L, file.size)
    }

    @Test
    fun interactionHeader() {
        val info = extras(
            """{"interaction_metadata":{"id":"5","type":2,"name":"group","command_name":"group add",
               "user":{"id":"77","username":"fox","global_name":"Fox"}}}""",
        ).domainInteraction!!
        assertEquals("group add", info.command)
        assertEquals("Fox", info.userName)

        // A button press answer has no command
        val press = extras("""{"interaction_metadata":{"id":"6","type":3,"user":{"id":"77","username":"fox"}}}""").domainInteraction!!
        assertNull(press.command)
        assertEquals("fox", press.userName)
    }

    @Test
    fun ephemeralAndLoadingFlags() {
        val e = extras("""{"flags":${ApiMessageFlags.EPHEMERAL or ApiMessageFlags.LOADING}}""")
        assertTrue(e.hasFlag(ApiMessageFlags.EPHEMERAL))
        assertTrue(e.hasFlag(ApiMessageFlags.LOADING))
        assertFalse(e.hasFlag(ApiMessageFlags.COMPONENTS_V2))
        assertFalse(e.isEmpty)
    }

    @Test
    fun componentsSurviveTheCacheColumn() {
        val original = extras("""{"components":[{"type":1,"components":[{"type":2,"style":2,"label":"Hi","custom_id":"hi"}]}],"application_id":"9"}""")
        val back = ApiMessageExtras.fromJson(original.toJson())!!
        assertEquals(original, back)
        assertEquals(9L, back.applicationId?.value)
    }
}
