package co.xenastudios.xplots

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.event.EventListener
import co.xenastudios.core.api.event.Subscription
import co.xenastudios.core.common.world.BlockChange
import co.xenastudios.core.common.world.ChangeCause
import co.xenastudios.core.common.world.WorldHooks
import co.xenastudios.xplots.model.Field
import co.xenastudios.xplots.model.Flags

/**
 * xPlots' own regions on a platform with no WorldGuard and no listeners of xPlots' own (Fabric,
 * NeoForge, Forge): the core's world hooks ([WorldHooks]) tell it every change a player, an
 * explosion, fire, a piston, a fluid's flow or a mob is about to make, and it stops what
 * [Protection] says to, the decisions Bukkit's listeners make. A field's regions are its grid
 * and the plots made by themselves, looked up by chunk; membership is each plot's lease; what
 * the world may do there is the field's [Flags]. Using things (a chest, a door, an item frame)
 * changes no block, so the adapter asks [mayUse] from its platform's own events.
 *
 * Made by the adapter with hooks of its own at `LOW`, so later mods see what was decided; every
 * answer is from memory, on the server thread the hooks call on.
 */
public class WorldProtection(private val plugin: XPlotsPlugin, private val hooks: WorldHooks) : AutoCloseable {
    private val protection: Protection get() = plugin.protection

    private val subscriptions: List<Subscription> = listOf(
        hooks.onBlockChange(setOf(ChangeCause.PLAYER), listener = Players()),
        hooks.onBlockChange(setOf(ChangeCause.EXPLOSION, ChangeCause.FIRE, ChangeCause.PISTON, ChangeCause.FLOW, ChangeCause.ENTITY), listener = World()),
    )

    /** What a player is about to change: refused unless they may build there. */
    private inner class Players : EventListener<BlockChange> {
        override fun on(event: BlockChange) {
            val player = event.player ?: return
            val world = event.world.name
            if (!protection.covers(world, event.x, event.y, event.z)) return
            if (protection.mayBuild(player, plugin.server.hasPermission(player, XPlotsPlugin.BYPASS), world, event.x, event.y, event.z)) return
            // A path's doors, buttons and levers, which staff put there, are for everyone: using
            // one changes its state, not its block.
            if (plugin.isReady && event.before.type == event.after.type && protection.at(world, event.x, event.y, event.z) === Field.PATH &&
                !protection.isSign(world, event.x, event.y, event.z)
            ) {
                return
            }
            event.isCancelled = true
            protection.tell(player)
        }
    }

    /** What the world is about to change: stopped as the field's flags say, and never at a sign. */
    private inner class World : EventListener<BlockChange> {
        override fun on(event: BlockChange) {
            val world = event.world.name
            val x = event.x
            val y = event.y
            val z = event.z
            val stop = when (event.cause) {
                ChangeCause.EXPLOSION -> protection.stops(Flags.EXPLOSIONS, world, x, y, z)
                ChangeCause.PISTON -> protection.stopsSpread(Flags.PISTONS, world, event.fromX, event.fromY, event.fromZ, world, x, y, z)
                ChangeCause.FLOW -> protection.stopsSpread(Flags.FLUIDS, world, event.fromX, event.fromY, event.fromZ, world, x, y, z)
                ChangeCause.FIRE -> burns(world, event)
                ChangeCause.ENTITY -> mob(world, event)
                else -> false
            }
            if (stop) event.isCancelled = true
        }

        // Fire burns nothing on a path or across a plot's edge, unless the field allows it; within one plot it may.
        private fun burns(world: String, event: BlockChange): Boolean {
            if (!protection.covers(world, event.x, event.y, event.z)) return false
            if (protection.isSign(world, event.x, event.y, event.z) || !plugin.isReady) return true
            if (protection.allows(world, event.x, event.z, Flags.FIRE)) return false
            return protection.at(world, event.x, event.y, event.z) === Field.PATH ||
                protection.crosses(world, event.fromX, event.fromY, event.fromZ, world, event.x, event.y, event.z)
        }

        // Sand and gravel fall straight down, so one landing in a plot fell from its own column: part of building there.
        private fun mob(world: String, event: BlockChange): Boolean {
            if (!protection.stops(Flags.MOB_GRIEFING, world, event.x, event.y, event.z)) return false
            if (event.source == FALLING && !event.after.isAir && !protection.isSign(world, event.x, event.y, event.z)) {
                val plot = protection.at(world, event.x, event.y, event.z)
                if (plot != null && plot !== Field.PATH) return false
            }
            return true
        }
    }

    /**
     * Whether [player] may use the block at [x] [y] [z]: open it, flip it, press it. Anything in
     * a plot they don't rent is refused; on a path, its containers are (its doors and buttons
     * are everyone's). [container] is whether the block holds items. Plot signs are xPlots' to
     * answer, as they're clicked to rent; the adapter hears those first.
     */
    public fun mayUse(player: PlayerRef, world: String, x: Int, y: Int, z: Int, container: Boolean): Boolean {
        if (protection.isSign(world, x, y, z) || !protection.covers(world, x, y, z)) return true
        val bypass = plugin.server.hasPermission(player, XPlotsPlugin.BYPASS)
        if (protection.mayBuild(player, bypass, world, x, y, z)) return true
        if (!plugin.isReady) return false
        return protection.at(world, x, y, z) === Field.PATH && !container
    }

    /** Whether [player] may use [item] (an id, `minecraft:oak_boat`) on the block: tools that change blocks or put things down, where they may not build. */
    public fun mayUseItem(player: PlayerRef, item: String, world: String, x: Int, y: Int, z: Int): Boolean {
        if (!changesBlocks(item) || !protection.covers(world, x, y, z)) return true
        return protection.mayBuild(player, plugin.server.hasPermission(player, XPlotsPlugin.BYPASS), world, x, y, z)
    }

    /**
     * Whether [player] may build at [x] [y] [z]: for a platform that hears a break before it's
     * made (Fabric API's, NeoForge's), so the client is told the block stays.
     */
    public fun mayBuild(player: PlayerRef, world: String, x: Int, y: Int, z: Int): Boolean {
        if (!protection.covers(world, x, y, z)) return true
        return protection.mayBuild(player, plugin.server.hasPermission(player, XPlotsPlugin.BYPASS), world, x, y, z)
    }

    /** Whether [player] may break, turn or take from the entity at [x] [y] [z]: an item frame, a painting, an armour stand. */
    public fun mayChangeEntity(player: PlayerRef, world: String, x: Int, y: Int, z: Int): Boolean = mayBuild(player, world, x, y, z)

    /** Whether an explosion or a mob, not a player, may break the entity at [x] [y] [z]. */
    public fun worldMayBreakEntity(world: String, x: Int, y: Int, z: Int): Boolean = !protection.stops(Flags.EXPLOSIONS, world, x, y, z)

    override fun close() {
        subscriptions.forEach(Subscription::cancel)
        hooks.close()
    }

    public companion object {
        private const val FALLING = "minecraft:falling_block"

        private val CHANGERS = setOf(
            "bone_meal", "flint_and_steel", "fire_charge", "honeycomb", "shears", "brush", "armor_stand", "end_crystal", "potion",
            "splash_potion", "glass_bottle", "item_frame", "glow_item_frame", "painting", "ink_sac", "glow_ink_sac", "lead", "wind_charge",
        )

        /** Items that change the block they're used on, or put something down: Bukkit's list, by id. Food and swords aren't. */
        public fun changesBlocks(item: String): Boolean {
            val name = item.substringAfter(':')
            return name.endsWith("_hoe") || (name.endsWith("_axe") && !name.endsWith("pickaxe")) || name.endsWith("_shovel") ||
                name.endsWith("_boat") || name.endsWith("_raft") || name.endsWith("_spawn_egg") || name.endsWith("minecart") ||
                name.endsWith("_bucket") || name == "bucket" || name in CHANGERS
        }
    }
}
