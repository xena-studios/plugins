package co.xenastudios.xplots.fabric

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.fabric.FabricPlatform
import co.xenastudios.core.fabric.PlayerJoinEvent
import co.xenastudios.core.fabric.PlayerQuitEvent
import co.xenastudios.core.fabric.ref
import co.xenastudios.xplots.Economy
import co.xenastudios.xplots.Hooks
import co.xenastudios.xplots.PlotHome
import co.xenastudios.xplots.Rewind
import co.xenastudios.xplots.WorldProtection
import co.xenastudios.xplots.XMoneyBridge
import co.xenastudios.xplots.XPlotsPlugin
import co.xenastudios.xplots.XRewindBridge
import co.xenastudios.xplots.XTeleportHomes
import co.xenastudios.xplots.XVanishBridge
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents
import net.fabricmc.fabric.api.event.player.AttackBlockCallback
import net.fabricmc.fabric.api.event.player.AttackEntityCallback
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.event.player.UseEntityCallback
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.Container
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.decoration.HangingEntity
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BaseFireBlock
import net.minecraft.world.level.block.DragonEggBlock
import net.minecraft.world.level.block.NoteBlock
import kotlin.concurrent.Volatile

/**
 * What players do that changes no block, which the world hooks can't hear, from Fabric API's
 * events: clicking a plot's sign (to rent it), the wand, using a block (a chest, a door, a
 * button: [WorldProtection.mayUse]) or an item on one (a boat, a spawn egg), item frames,
 * paintings and armour stands, joins and quits, and chunks loading with signs in them. Fabric's
 * events can't be taken away, so they're registered once and do nothing after [stop].
 */
internal object FabricPlay {
    private class Live(val xplots: XPlotsPlugin, val server: FabricPlotServer, val protection: WorldProtection)

    @Volatile
    private var live: Live? = null

    private var registered = false

    fun register(platform: FabricPlatform, xplots: XPlotsPlugin, server: FabricPlotServer, protection: WorldProtection) {
        live = Live(xplots, server, protection)
        platform.events.subscribe(PlayerJoinEvent.TYPE) { live?.xplots?.joined(it.player, it.name) }
        platform.events.subscribe(PlayerQuitEvent.TYPE) { live?.xplots?.quit(it.player, it.name) }
        synchronized(this) {
            if (registered) return
            registered = true
        }
        UseBlockCallback.EVENT.register { player, level, hand, hit ->
            val p = player as? ServerPlayer ?: return@register InteractionResult.PASS
            val l = live ?: return@register InteractionResult.PASS
            useBlock(l, p, level, hand, hit.blockPos, hit.direction)
        }
        AttackBlockCallback.EVENT.register { player, level, hand, pos, face ->
            val p = player as? ServerPlayer ?: return@register InteractionResult.PASS
            val l = live ?: return@register InteractionResult.PASS
            attackBlock(l, p, level, hand, pos, face)
        }
        // A break refused here is sent back to the client as the block that stays; one the world
        // hooks stopped later would leave the client thinking it went.
        PlayerBlockBreakEvents.BEFORE.register { level, player, pos, _, _ ->
            val p = player as? ServerPlayer ?: return@register true
            val l = live ?: return@register true
            if (l.protection.mayBuild(p.ref, levelName(level), pos.x, pos.y, pos.z)) return@register true
            l.xplots.protection.tell(p.ref)
            false
        }
        UseEntityCallback.EVENT.register { player, level, _, entity, _ ->
            val p = player as? ServerPlayer ?: return@register InteractionResult.PASS
            val l = live ?: return@register InteractionResult.PASS
            entity(l, p, level, entity)
        }
        AttackEntityCallback.EVENT.register { player, level, _, entity, _ ->
            val p = player as? ServerPlayer ?: return@register InteractionResult.PASS
            val l = live ?: return@register InteractionResult.PASS
            entity(l, p, level, entity)
        }
        // Explosions break no armour stand in a field that keeps them out. Item frames and
        // paintings aren't living, and Fabric API has no event for them.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register { entity, source, _ ->
            val l = live
            if (l == null || entity !is ArmorStand || !source.`is`(DamageTypeTags.IS_EXPLOSION) || source.entity is ServerPlayer) return@register true
            val at = entity.blockPosition()
            l.protection.worldMayBreakEntity(levelName(entity.level()), at.x, at.y, at.z)
        }
        //? if chunk_load_generated {
        ServerChunkEvents.CHUNK_LOAD.register { level, chunk, _ -> live?.xplots?.chunkLoaded(levelName(level), chunk.pos.x, chunk.pos.z) }
        //?} else
        //ServerChunkEvents.CHUNK_LOAD.register { level, chunk -> live?.xplots?.chunkLoaded(levelName(level), chunk.pos.x, chunk.pos.z) }
    }

    fun stop() {
        live = null
    }

    private fun levelName(level: Level): String = level.ref.name

    private fun useBlock(l: Live, p: ServerPlayer, level: Level, hand: InteractionHand, pos: BlockPos, face: Direction): InteractionResult {
        val world = levelName(level)
        val held = p.getItemInHand(hand)
        if (hand == InteractionHand.MAIN_HAND && l.server.isWand(held) && l.server.hasPermission(p.ref, ADMIN)) {
            l.xplots.wand(p.ref, p.scoreboardName, false, p.isShiftKeyDown, world, pos.x, pos.y, pos.z, face.stepX, face.stepY, face.stepZ)
            return InteractionResult.FAIL
        }
        val plot = l.xplots.plots.signAt(world, pos.x, pos.y, pos.z)
        if (plot != null) {
            if (hand == InteractionHand.MAIN_HAND) l.xplots.signClicked(p.ref, p.scoreboardName, plot)
            return InteractionResult.FAIL
        }
        val holds = level.getBlockEntity(pos).let { it is Container || it is MenuProvider }
        if (!l.protection.mayUse(p.ref, world, pos.x, pos.y, pos.z, holds)) return refuse(l, p.ref)
        if (!held.isEmpty) {
            val item = BuiltInRegistries.ITEM.getKey(held.item).toString()
            if (!l.protection.mayUseItem(p.ref, item, world, pos.x, pos.y, pos.z)) return refuse(l, p.ref)
            val next = pos.relative(face)
            if (!l.protection.mayUseItem(p.ref, item, world, next.x, next.y, next.z)) return refuse(l, p.ref)
        }
        return InteractionResult.PASS
    }

    private fun attackBlock(l: Live, p: ServerPlayer, level: Level, hand: InteractionHand, pos: BlockPos, face: Direction): InteractionResult {
        val world = levelName(level)
        if (hand == InteractionHand.MAIN_HAND && l.server.isWand(p.getItemInHand(hand)) && l.server.hasPermission(p.ref, ADMIN)) {
            l.xplots.wand(p.ref, p.scoreboardName, true, p.isShiftKeyDown, world, pos.x, pos.y, pos.z, face.stepX, face.stepY, face.stepZ)
            return InteractionResult.FAIL
        }
        // Punching is harmless, except to dragon eggs and note blocks, and to fire, which it puts out.
        val block = level.getBlockState(pos).block
        val fire = level.getBlockState(pos.relative(face)).block is BaseFireBlock
        if (block !is DragonEggBlock && block !is NoteBlock && !fire) return InteractionResult.PASS
        val at = if (fire) pos.relative(face) else pos
        if (!l.protection.mayChangeEntity(p.ref, world, at.x, at.y, at.z)) return refuse(l, p.ref)
        return InteractionResult.PASS
    }

    private fun entity(l: Live, p: ServerPlayer, level: Level, entity: Entity): InteractionResult {
        if (entity !is HangingEntity && entity !is ArmorStand) return InteractionResult.PASS // PvP and mobs aren't ours.
        val at = entity.blockPosition()
        if (l.protection.mayChangeEntity(p.ref, levelName(level), at.x, at.y, at.z)) return InteractionResult.PASS
        return refuse(l, p.ref)
    }

    private fun refuse(l: Live, player: PlayerRef): InteractionResult {
        l.xplots.protection.tell(player)
        return InteractionResult.FAIL
    }

    private const val ADMIN = "xplots.admin"
}

/**
 * The family's mods on Fabric, through their APIs: xMoney, xRewind, xVanish and xTeleport. Every
 * Fabric mod shares one class loader, so each is found by name through this mod's, once its mod
 * is loaded. An economy that isn't there yet is looked for again at most every five seconds.
 */
internal class FabricHooks(private val loader: ClassLoader) : Hooks {
    @Volatile
    private var economy: Economy? = null

    @Volatile
    private var lookedAt = 0L

    @Volatile
    private var rewind: Rewind? = null

    @Volatile
    private var vanish: XVanishBridge? = null

    private fun loaded(id: String): Boolean = FabricLoader.getInstance().isModLoaded(id)

    override fun economy(): Economy? {
        economy?.let { return it }
        val now = System.currentTimeMillis()
        if (now - lookedAt < 5_000) return null
        lookedAt = now
        val found = if (loaded("xmoney")) XMoneyBridge.find(loader) else null
        economy = found
        return found
    }

    override fun rewind(): Rewind? = rewind ?: (if (loaded("xrewind")) XRewindBridge.find(loader) else null)?.also { rewind = it }

    override fun vanished(viewer: PlayerRef, target: PlayerRef): Boolean {
        val bridge = vanish ?: (if (loaded("xvanish")) XVanishBridge.find(loader) else null)?.also { vanish = it } ?: return false
        return bridge.hidden(viewer, target)
    }

    override fun registerHomes(homes: (PlayerRef) -> List<PlotHome>): AutoCloseable? = if (loaded("xteleport")) XTeleportHomes.register(loader, homes) else null
}
