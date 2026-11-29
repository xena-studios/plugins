package co.xenastudios.xplots.neoforge

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.neoforge.NeoForgePlatform
import co.xenastudios.core.neoforge.PlayerJoinEvent
import co.xenastudios.core.neoforge.PlayerQuitEvent
import co.xenastudios.core.neoforge.ref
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
import co.xenastudios.xplots.model.Flags
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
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
import net.neoforged.bus.api.EventPriority as NeoPriority
import net.neoforged.fml.ModList
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import net.neoforged.neoforge.event.level.ChunkEvent
import net.neoforged.neoforge.event.level.ExplosionEvent
//? if <26.1
//import net.neoforged.neoforge.event.level.BlockEvent

/**
 * What players do that changes no block, which the world hooks can't hear, from the loader's
 * events on its game bus: clicking a plot's sign (to rent it), the wand, using a block (a chest,
 * a door: [WorldProtection.mayUse]) or an item on one (a boat, a spawn egg), breaking a block
 * (refused here, so the client is told it stays), item frames, paintings and armour stands,
 * explosions' entities, mobs griefing (NeoForge's and Forge's own event, which the world hooks
 * can't stop when a mob takes a block away), joins and quits, and chunks loading with signs in
 * them. Registered once, at `LOW`; they do nothing after [stop].
 */
internal object NeoForgePlay {
    private class Live(val xplots: XPlotsPlugin, val server: NeoForgePlotServer, val protection: WorldProtection)

    @Volatile
    private var live: Live? = null

    private var registered = false

    fun register(platform: NeoForgePlatform, xplots: XPlotsPlugin, server: NeoForgePlotServer, protection: WorldProtection) {
        live = Live(xplots, server, protection)
        platform.events.subscribe(PlayerJoinEvent.TYPE) { live?.xplots?.joined(it.player, it.name) }
        platform.events.subscribe(PlayerQuitEvent.TYPE) { live?.xplots?.quit(it.player, it.name) }
        synchronized(this) {
            if (registered) return
            registered = true
        }
        val game = NeoForge.EVENT_BUS
        game.addListener(NeoPriority.LOW, false, PlayerInteractEvent.RightClickBlock::class.java) { event ->
            val p = event.entity as? ServerPlayer ?: return@addListener
            val l = live ?: return@addListener
            val hit = event.hitVec
            if (useBlock(l, p, event.level, event.hand, hit.blockPos, hit.direction) == InteractionResult.FAIL) {
                event.isCanceled = true
                event.cancellationResult = InteractionResult.FAIL
            }
        }
        game.addListener(NeoPriority.LOW, false, PlayerInteractEvent.LeftClickBlock::class.java) { event ->
            val p = event.entity as? ServerPlayer ?: return@addListener
            val l = live ?: return@addListener
            if (event.action != PlayerInteractEvent.LeftClickBlock.Action.START) return@addListener
            if (attackBlock(l, p, event.level, event.hand, event.pos, event.face ?: Direction.UP) == InteractionResult.FAIL) event.isCanceled = true
        }
        // A break refused here is sent back to the client as the block that stays.
        //? if >=26.1 {
        game.addListener(NeoPriority.LOW, false, net.neoforged.neoforge.event.level.block.BreakBlockEvent::class.java) { event ->
        //?} else
        //game.addListener(NeoPriority.LOW, false, BlockEvent.BreakEvent::class.java) { event ->
            val p = event.player as? ServerPlayer ?: return@addListener
            val l = live ?: return@addListener
            val pos = event.pos
            if (l.protection.mayBuild(p.ref, p.level().ref.name, pos.x, pos.y, pos.z)) return@addListener
            l.xplots.protection.tell(p.ref)
            event.isCanceled = true
        }
        game.addListener(NeoPriority.LOW, false, PlayerInteractEvent.EntityInteract::class.java) { event ->
            if (entity(event.entity, event.level, event.target) == InteractionResult.FAIL) {
                event.isCanceled = true
                event.cancellationResult = InteractionResult.FAIL
            }
        }
        // Armour stands are clicked at a spot on them; 26.1 folded that into EntityInteract.
        //? if <26.1 {
        /*game.addListener(NeoPriority.LOW, false, PlayerInteractEvent.EntityInteractSpecific::class.java) { event ->
            if (entity(event.entity, event.level, event.target) == InteractionResult.FAIL) {
                event.isCanceled = true
                event.cancellationResult = InteractionResult.FAIL
            }
        }
        *///?}
        game.addListener(NeoPriority.LOW, false, AttackEntityEvent::class.java) { event ->
            if (entity(event.entity, event.entity.level(), event.target) == InteractionResult.FAIL) event.isCanceled = true
        }
        // Item frames, paintings and armour stands an explosion would break, in a field that keeps explosions out.
        game.addListener(NeoPriority.LOW, false, ExplosionEvent.Detonate::class.java) { event ->
            val l = live ?: return@addListener
            val world = event.level.ref.name
            event.affectedEntities.removeIf { e ->
                (e is HangingEntity || e is ArmorStand) && e.blockPosition().let { !l.protection.worldMayBreakEntity(world, it.x, it.y, it.z) }
            }
        }
        // Mobs griefing where they stand: an enderman taking a block, a ravager, a wither, a zombie at a door.
        game.addListener(NeoPriority.LOW, false, EntityMobGriefingEvent::class.java) { event ->
            val l = live ?: return@addListener
            val mob = event.entity
            if (mob is ServerPlayer) return@addListener
            val at = mob.blockPosition()
            if (!l.xplots.protection.stops(Flags.MOB_GRIEFING, mob.level().ref.name, at.x, at.y, at.z)) return@addListener
            //? if forge {
            /*event.result = net.neoforged.bus.api.Event.Result.DENY
            *///?} else
            event.setCanGrief(false)
        }
        game.addListener(NeoPriority.NORMAL, false, ChunkEvent.Load::class.java) { event ->
            val level = event.level as? ServerLevel ?: return@addListener
            live?.xplots?.chunkLoaded(level.ref.name, event.chunk.pos.x, event.chunk.pos.z)
        }
    }

    fun stop() {
        live = null
    }

    private fun useBlock(l: Live, p: ServerPlayer, level: Level, hand: InteractionHand, pos: BlockPos, face: Direction): InteractionResult {
        val world = level.ref.name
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
        val world = level.ref.name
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

    private fun entity(player: net.minecraft.world.entity.player.Player, level: Level, entity: Entity): InteractionResult {
        val p = player as? ServerPlayer ?: return InteractionResult.PASS
        val l = live ?: return InteractionResult.PASS
        if (entity !is HangingEntity && entity !is ArmorStand) return InteractionResult.PASS // PvP and mobs aren't ours.
        val at = entity.blockPosition()
        if (l.protection.mayChangeEntity(p.ref, level.ref.name, at.x, at.y, at.z)) return InteractionResult.PASS
        return refuse(l, p.ref)
    }

    private fun refuse(l: Live, player: PlayerRef): InteractionResult {
        l.xplots.protection.tell(player)
        return InteractionResult.FAIL
    }

    private const val ADMIN = "xplots.admin"
}

/**
 * The family's mods on NeoForge and Forge, through their APIs: xMoney, xRewind, xVanish and
 * xTeleport, each found by name through this mod's class loader once its mod is loaded, as the
 * other Xena mods find xMoney. An economy that isn't there yet is looked for again at most every
 * five seconds.
 */
internal class NeoForgeHooks(private val loader: ClassLoader) : Hooks {
    @Volatile
    private var economy: Economy? = null

    @Volatile
    private var lookedAt = 0L

    @Volatile
    private var rewind: Rewind? = null

    @Volatile
    private var vanish: XVanishBridge? = null

    private fun loaded(id: String): Boolean = ModList.get().isLoaded(id)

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
