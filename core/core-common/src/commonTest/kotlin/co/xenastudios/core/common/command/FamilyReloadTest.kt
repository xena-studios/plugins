package co.xenastudios.core.common.command

import co.xenastudios.core.common.module.ModuleStatus
import co.xenastudios.core.common.platform.Threading
import co.xenastudios.core.testing.FakeCommandSource
import co.xenastudios.core.testing.FakePlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** `/xena reload`: one command that reloads every Xena plugin on the server (#393). */
class FamilyReloadTest {

    private val platform = FakePlatform().also { it.familyBoard = it.family.board }
    private val reloaded = mutableListOf<String>()

    /** A plugin on [on]'s server: its id, its name, and what its reload does. */
    private inner class Plugin(id: String, name: String, private val on: FakePlatform = platform, reload: () -> ReloadReport = { ReloadReport(emptyList(), listOf("main"), emptyMap()) }) {
        val admin = AdminCommands(id, name, on, Reloader { reloaded += name; reload() })
        var tree = build(id)
        val dispatcher get() = CommandDispatcher(tree, on.clock, on.log)

        fun build(id: String): CommandTree = commands { root(id, "$id's commands.") { mount(admin) } }
    }

    private val ops = FakeCommandSource.player("Owner", "xena.reload")

    @Test
    fun theFirstPluginToStartOwnsXenaAndTheRestOfferTheirReload() {
        val bans = Plugin("xbans", "xBans")
        val chat = Plugin("zchat", "zChat")
        assertNotNull(bans.tree.root("xena"))
        assertNull(chat.tree.root("xena"))
        val reload = bans.tree.root("xena")!!.child("reload")!!
        assertEquals("xena.reload", reload.permission?.node)
        assertEquals(listOf("@owner", "xBans", "zChat"), platform.family.board.map(AdminCommands.FAMILY_MAP).keys().sorted())
        // Building the trees again (a reload) keeps it with the first.
        bans.tree = bans.build("xbans")
        chat.tree = chat.build("zchat")
        assertNotNull(bans.tree.root("xena"))
        assertNull(chat.tree.root("xena"))
    }

    @Test
    fun xenaReloadReloadsEveryPluginAndSaysHowEachWent() {
        val utilities = Plugin("xutilities", "xUtilities", reload = { ReloadReport(emptyList(), listOf("back", "links"), emptyMap()) })
        Plugin("zchat", "zChat", reload = { error("disk on fire") })
        Plugin(
            "xbans", "xBans",
            reload = {
                ReloadReport(listOf("config.yml line 3: limit must be at least 1"), listOf("main"), mapOf("web" to ModuleStatus.Failed("port 8080 is taken", null)))
            },
        )
        assertEquals(CommandResult.Ran, utilities.dispatcher.dispatch(ops, "xena reload"))
        // On the next tick, outside the command, as each plugin's own reload.
        assertEquals(emptyList(), reloaded)
        platform.scheduler.tick()
        assertEquals(listOf("xBans", "xUtilities", "zChat"), reloaded)
        assertEquals(
            listOf(
                "» Reloaded xBans: 1 module on.",
                "! Problem: config.yml line 3: limit must be at least 1",
                "✘ Module web is off: port 8080 is taken",
                "» Reloaded xUtilities: 2 modules on.",
                "» Reloading zChat failed; the console has the details.",
            ),
            ops.replies,
        )
        assertEquals(listOf("Reloading zChat failed"), platform.log.errors)
    }

    @Test
    fun itNeedsXenaReload() {
        val bans = Plugin("xbans", "xBans")
        val staff = FakeCommandSource.player("Helper", "xbans.admin.reload")
        assertIs<CommandResult.NoPermission>(bans.dispatcher.dispatch(staff, "xena reload"))
        platform.scheduler.tick()
        assertEquals(emptyList(), reloaded)
    }

    @Test
    fun onAProxyItsXenaproxySoPlayersStillReachTheServersXena() {
        val proxy = FakePlatform(threading = Threading.PROXY).also { it.familyBoard = it.family.board }
        val chat = Plugin("zchatproxy", "zChat", on = proxy)
        assertNull(chat.tree.root("xena"))
        assertNotNull(chat.tree.root("xenaproxy")?.child("reload"))
    }

    @Test
    fun noBoardNoXenaAndAPluginsOwnXenaComesFirst() {
        val alone = FakePlatform()
        assertNull(Plugin("xbans", "xBans", on = alone).tree.root("xena"))
        val own = AdminCommands("xena", "Xena", platform, Reloader { ReloadReport(emptyList(), emptyList(), emptyMap()) })
        val tree = commands { root("xena", "A plugin's own /xena.") { mount(own) } }
        assertEquals(listOf("reload", "debug"), tree.root("xena")!!.children.map { it.name })
    }
}
