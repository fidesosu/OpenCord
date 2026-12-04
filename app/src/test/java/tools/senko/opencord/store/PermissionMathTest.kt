package tools.senko.opencord.store

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tools.senko.opencord.domain.permissions.DomainPermission
import tools.senko.opencord.rest.models.ApiPermissionOverwrite
import tools.senko.opencord.rest.models.ApiPermissions
import tools.senko.opencord.rest.models.ApiSnowflake

class PermissionMathTest {
    private val guild = 1L
    private val me = 10L
    private val owner = 11L
    private val modRole = 20L
    private val mutedRole = 21L

    private val view = DomainPermission.VIEW_CHANNEL.flags
    private val send = DomainPermission.SEND_MESSAGES.flags
    private val react = DomainPermission.ADD_REACTIONS.flags
    private val attach = DomainPermission.ATTACH_FILES.flags
    private val manage = DomainPermission.MANAGE_MESSAGES.flags
    private val admin = DomainPermission.ADMINISTRATOR.flags

    /** @everyone can view, send, react and attach; mods can also manage messages */
    private val roles = mapOf(
        guild to (view or send or react or attach),
        modRole to manage,
        mutedRole to 0L,
    )

    private fun role(id: Long, allow: Long = 0, deny: Long = 0) =
        ApiPermissionOverwrite(ApiSnowflake(id), 0, ApiPermissions(allow), ApiPermissions(deny))

    private fun member(id: Long, allow: Long = 0, deny: Long = 0) =
        ApiPermissionOverwrite(ApiSnowflake(id), 1, ApiPermissions(allow), ApiPermissions(deny))

    private fun compute(
        myRoles: Set<Long> = emptySet(),
        overwrites: List<ApiPermissionOverwrite> = emptyList(),
        rolePermissions: Map<Long, Long> = roles,
    ) = PermissionMath.compute(guild, me, owner, rolePermissions, myRoles, overwrites)

    private fun Long.has(flag: Long) = this and flag != 0L

    @Test
    fun `base permissions are @everyone plus the member's roles`() {
        assertEquals(view or send or react or attach, compute())
        assertTrue(compute(myRoles = setOf(modRole)).has(manage))
    }

    @Test
    fun `the owner and administrators can do everything`() {
        assertEquals(PermissionMath.ALL, PermissionMath.compute(guild, owner, owner, roles, emptySet(), emptyList()))
        val withAdmin = roles + (modRole to admin)
        assertEquals(PermissionMath.ALL, compute(myRoles = setOf(modRole), rolePermissions = withAdmin))
    }

    @Test
    fun `an @everyone overwrite denies for everyone`() {
        val result = compute(overwrites = listOf(role(guild, deny = react or attach)))
        assertFalse(result.has(react))
        assertFalse(result.has(attach))
        assertTrue(result.has(send))
    }

    @Test
    fun `a role allow wins over a role deny`() {
        // One role denies attaching, another allows it: allows are applied after denies
        val overwrites = listOf(role(mutedRole, deny = attach), role(modRole, allow = attach))
        assertTrue(compute(myRoles = setOf(mutedRole, modRole), overwrites = overwrites).has(attach))
        assertFalse(compute(myRoles = setOf(mutedRole), overwrites = overwrites).has(attach))
    }

    @Test
    fun `a role overwrite wins over the @everyone overwrite`() {
        val overwrites = listOf(role(guild, deny = send), role(modRole, allow = send))
        assertTrue(compute(myRoles = setOf(modRole), overwrites = overwrites).has(send))
        assertFalse(compute(overwrites = overwrites).has(send))
    }

    @Test
    fun `a member overwrite wins over role overwrites`() {
        val overwrites = listOf(role(modRole, allow = react), member(me, deny = react))
        assertFalse(compute(myRoles = setOf(modRole), overwrites = overwrites).has(react))
    }

    @Test
    fun `another member's overwrite doesn't apply`() {
        assertTrue(compute(overwrites = listOf(member(99, deny = react))).has(react))
    }

    @Test
    fun `without View Channel nothing applies`() {
        assertEquals(0L, compute(overwrites = listOf(role(guild, deny = view))))
    }
}
