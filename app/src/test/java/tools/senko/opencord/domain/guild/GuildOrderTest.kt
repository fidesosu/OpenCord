package tools.senko.opencord.domain.guild

import org.junit.Assert.assertEquals
import org.junit.Test
import tools.senko.opencord.domain.usersettings.DomainGuildFolder

class GuildOrderTest {
    private fun loose(id: Long) = DomainGuildFolder(id = null, guildIds = listOf(id), name = null, color = null)
    private fun folder(id: Long, vararg guilds: Long) =
        DomainGuildFolder(id = id, guildIds = guilds.toList(), name = "f$id", color = null)

    private fun List<GuildEntry>.describe() = joinToString(" ") {
        when (it) {
            is GuildEntry.Single -> it.guildId.toString()
            is GuildEntry.Folder -> "[" + it.guildIds.joinToString(",") + "]"
        }
    }

    @Test
    fun `without folders the servers keep their order`() {
        assertEquals("1 2 3", GuildOrder.arrange(listOf(1, 2, 3), emptyList()).describe())
    }

    @Test
    fun `servers follow the setting, with folders as one entry`() {
        val folders = listOf(loose(3), folder(10, 2, 1), loose(4))
        assertEquals("3 [2,1] 4", GuildOrder.arrange(listOf(1, 2, 3, 4), folders).describe())
    }

    @Test
    fun `servers missing from the setting go on top`() {
        val folders = listOf(loose(1), folder(10, 2))
        assertEquals("5 1 [2]", GuildOrder.arrange(listOf(1, 2, 5), folders).describe())
    }

    @Test
    fun `servers the user left are dropped, and folders left empty with them`() {
        val folders = listOf(folder(10, 7, 8), folder(11, 1, 9), loose(2))
        assertEquals("[1] 2", GuildOrder.arrange(listOf(1, 2), folders).describe())
    }

    @Test
    fun `a server listed twice is only shown the first time`() {
        val folders = listOf(folder(10, 1, 2), loose(2))
        assertEquals("[1,2]", GuildOrder.arrange(listOf(1, 2), folders).describe())
    }
}
