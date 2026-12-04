package tools.senko.opencord.domain.guild

import tools.senko.opencord.domain.usersettings.DomainGuildFolder

/** One line of the server list: a server on its own, or a folder of servers */
sealed interface GuildEntry {
    data class Single(val guildId: Long) : GuildEntry

    data class Folder(val folder: DomainGuildFolder, val guildIds: List<Long>) : GuildEntry
}

object GuildOrder {
    /**
     * Orders [guildIds] the way the user arranged them in Discord ([folders], from the
     * guild_folders setting, which lists every server in order; "folders" without an id are
     * servers on their own). Servers missing from the setting, like ones joined since, go on
     * top as Discord shows them. Servers the user isn't in are left out, and folders left empty
     * with them.
     */
    fun arrange(guildIds: List<Long>, folders: List<DomainGuildFolder>): List<GuildEntry> {
        val known = guildIds.toSet()
        val placed = mutableSetOf<Long>()
        val arranged = buildList {
            for (folder in folders) {
                val ids = folder.guildIds.filter { it in known && placed.add(it) }
                when {
                    ids.isEmpty() -> {}
                    folder.id == null -> ids.forEach { add(GuildEntry.Single(it)) }
                    else -> add(GuildEntry.Folder(folder, ids))
                }
            }
        }
        val unplaced = guildIds.filter { it !in placed }.map { GuildEntry.Single(it) }
        return unplaced + arranged
    }
}
