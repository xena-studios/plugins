package co.xenastudios.xplots

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.common.world.ChangeCause
import co.xenastudios.core.testing.FakeWorld
import co.xenastudios.xplots.model.Flags
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * xPlots' own regions, as Fabric, NeoForge and Forge use them: the world hooks' changes in a
 * field, stopped as Bukkit's listeners stop them, the field's flags, and lookups by chunk.
 * The field is `box`: plot 1 over x 200–204, a path at 205–206, plot 2 over 207–211, z 200–204.
 */
class RegionsTest {
    private val harnesses = ArrayList<Harness>()

    private fun harness(config: String = ""): Harness = Harness(config = config).also { harnesses += it }.start()

    @AfterTest
    fun stop() {
        harnesses.forEach { runCatching { it.stop() } }
    }

    private fun spot(x: Int, y: Int = 66, z: Int = 201) = FakeWorld.at("world", x, y, z)

    private fun Harness.rent(player: PlayerRef, id: String) {
        val plot = plugin.plots.plot(id)!!
        run("xplots plot setowner $id ${server.name(player)}")
        check(plot.lease?.owner == player)
    }

    @Test
    fun playersBuildOnlyWhereTheyMayAndUseAPathsDoors() {
        val h = harness()
        h.field()
        val steve = h.server.join("Steve")
        val eve = h.server.join("Eve")
        h.rent(steve, "box-1")
        val world = FakeWorld(h.platform.log, EventPriority.LOW)
        val protection = WorldProtection(h.plugin, world)
        assertFalse(world.change(spot(201), "minecraft:air", "minecraft:stone", player = steve, playerName = "Steve")!!.isCancelled, "the owner builds")
        assertTrue(world.change(spot(201), "minecraft:stone", "minecraft:air", player = eve, playerName = "Eve")!!.isCancelled, "a stranger doesn't")
        assertTrue(h.server.bars[eve].orEmpty().isNotEmpty(), "and is told")
        assertFalse(world.change(spot(100), "minecraft:stone", "minecraft:air", player = eve, playerName = "Eve")!!.isCancelled, "outside fields is free")
        assertTrue(world.change(spot(205), "minecraft:air", "minecraft:stone", player = steve, playerName = "Steve")!!.isCancelled, "nobody builds on a path")
        val door = world.change(spot(205), "minecraft:oak_door[open=false]", "minecraft:oak_door[open=true]", player = eve, playerName = "Eve")!!
        assertFalse(door.isCancelled, "a path's door is everyone's")
        assertTrue(protection.mayUse(eve, "world", 205, 66, 201, container = false))
        assertFalse(protection.mayUse(eve, "world", 205, 66, 201, container = true), "a path's chest isn't")
        assertFalse(protection.mayUse(eve, "world", 201, 66, 201, container = false), "nothing in someone else's plot is theirs to use")
        assertTrue(protection.mayUse(steve, "world", 201, 66, 201, container = true))
        assertFalse(protection.mayUseItem(eve, "minecraft:oak_boat", "world", 205, 66, 201))
        assertTrue(protection.mayUseItem(eve, "minecraft:bread", "world", 205, 66, 201))
        assertFalse(protection.mayChangeEntity(eve, "world", 201, 66, 201), "a stranger's item frame")
        h.server.permissions[eve]!! += XPlotsPlugin.BYPASS
        assertFalse(world.change(spot(201), "minecraft:stone", "minecraft:air", player = eve, playerName = "Eve")!!.isCancelled, "xplots.bypass builds anywhere")
        protection.close()
        assertTrue(world.active.isEmpty(), "closed, it listens to nothing")
    }

    @Test
    fun theWorldStopsAtAPlotsEdgeUnlessTheFieldAllowsIt() {
        val h = harness()
        h.field()
        val world = FakeWorld(h.platform.log, EventPriority.LOW)
        WorldProtection(h.plugin, world)
        assertTrue(world.change(spot(201), "minecraft:stone", "minecraft:air", ChangeCause.EXPLOSION, source = "minecraft:creeper")!!.isCancelled)
        assertFalse(world.change(spot(150), "minecraft:stone", "minecraft:air", ChangeCause.EXPLOSION, source = "minecraft:creeper")!!.isCancelled)
        assertTrue(world.change(spot(204), "minecraft:air", "minecraft:water", ChangeCause.FLOW, source = "minecraft:water", from = spot(205))!!.isCancelled, "from the path into a plot")
        assertFalse(world.change(spot(203), "minecraft:air", "minecraft:water", ChangeCause.FLOW, source = "minecraft:water", from = spot(202))!!.isCancelled, "within a plot")
        assertFalse(world.change(spot(206), "minecraft:air", "minecraft:water", ChangeCause.FLOW, source = "minecraft:water", from = spot(205))!!.isCancelled, "path to path")
        assertTrue(world.change(spot(207), "minecraft:air", "minecraft:stone", ChangeCause.PISTON, source = "minecraft:piston", from = spot(206))!!.isCancelled)
        assertTrue(world.change(spot(205), "minecraft:oak_planks", "minecraft:air", ChangeCause.FIRE, source = "minecraft:fire", from = spot(205, 67))!!.isCancelled, "fire on a path")
        assertFalse(world.change(spot(202), "minecraft:oak_planks", "minecraft:air", ChangeCause.FIRE, source = "minecraft:fire", from = spot(201))!!.isCancelled, "within one plot")
        assertTrue(world.change(spot(201), "minecraft:grass_block", "minecraft:dirt", ChangeCause.ENTITY, source = "minecraft:enderman")!!.isCancelled)
        assertFalse(world.change(spot(201, 65), "minecraft:air", "minecraft:sand", ChangeCause.ENTITY, source = "minecraft:falling_block")!!.isCancelled, "sand falling in its own plot")

        h.run("xplots field set box explosions allow")
        h.run("xplots field set box fluids allow")
        assertFalse(world.change(spot(201), "minecraft:stone", "minecraft:air", ChangeCause.EXPLOSION, source = "minecraft:tnt")!!.isCancelled, "the field allows explosions")
        assertFalse(world.change(spot(204), "minecraft:air", "minecraft:water", ChangeCause.FLOW, source = "minecraft:water", from = spot(205))!!.isCancelled)
        val sign = h.plugin.plots.plot("box-1")!!.sign
        assertTrue(world.change(spot(sign.x, sign.y, sign.z), "minecraft:oak_sign", "minecraft:air", ChangeCause.EXPLOSION, source = "minecraft:tnt")!!.isCancelled, "signs are always kept")
        h.run("xplots field info box")
        assertTrue(h.console.replies.any { "explosions" in it && "allow" in it }, h.console.replies.toString())
        h.run("xplots field set box explosions maybe")
        assertTrue(h.console.replies.last().contains("allow or deny"), h.console.replies.last())
    }

    @Test
    fun theConfigsProtectionIsEveryFieldsUnlessOneChangesIt() {
        val h = harness("protection:\n  mob-griefing: allow\n  pistons: allow\n")
        h.field()
        val field = h.plugin.plots.field("box")!!
        assertTrue(field.allows(Flags.MOB_GRIEFING, h.plugin.protection.defaults))
        assertFalse(field.allows(Flags.EXPLOSIONS, h.plugin.protection.defaults))
        h.run("xplots field set box pistons deny")
        assertFalse(field.allows(Flags.PISTONS, h.plugin.protection.defaults), "the field's own")
        h.run("xplots field set box pistons default")
        assertTrue(field.allows(Flags.PISTONS, h.plugin.protection.defaults))
        assertEquals(Flags.MOB_GRIEFING or Flags.PISTONS, h.plugin.protection.defaults)
    }

    @Test
    fun everyFieldIsFoundByItsChunk() {
        val h = harness()
        h.field("east", x = 1000, z = 1000)
        h.field("west", x = -2000, z = 40)
        assertEquals("east-1", h.plugin.plots.at("world", 1001, 66, 1001)?.id)
        assertEquals("west-2", h.plugin.plots.at("world", -1992, 66, 41)?.id)
        assertEquals("west", h.plugin.plots.fieldAt("world", -1994, 41)?.name, "a path is its field's")
        assertNull(h.plugin.plots.at("world", 0, 66, 500), "between them, in the box around both")
        assertNull(h.plugin.plots.fieldAt("world", 1000, 999))
    }
}
