package co.xenastudios.xplots.neoforge

import co.xenastudios.core.api.Location
import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.api.newPending
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.api.resolve
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.menu.Icon
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.neoforge.NeoForgeMenus
import co.xenastudios.core.neoforge.NeoForgePlatform
import co.xenastudios.core.neoforge.MinecraftRenderer
import co.xenastudios.core.neoforge.level
import co.xenastudios.core.neoforge.player
import co.xenastudios.core.neoforge.ref
import co.xenastudios.xplots.ItemCurrency
import co.xenastudios.xplots.Known
import co.xenastudios.xplots.PlotServer
import co.xenastudios.xplots.api.RegionBackend
import co.xenastudios.xplots.model.Box
import com.mojang.authlib.GameProfile
import net.minecraft.commands.arguments.blocks.BlockStateParser
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.Container
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.ExperienceOrb
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.decoration.HangingEntity
import net.minecraft.world.entity.item.FallingBlockEntity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.item.PrimedTnt
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.SignBlock
import net.minecraft.world.level.block.StandingSignBlock
import net.minecraft.world.level.block.entity.SignBlockEntity
import net.minecraft.world.level.block.entity.SignText
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
//? if identifier {
import net.minecraft.resources.Identifier
//?} else
//import net.minecraft.resources.ResourceLocation as Identifier
//? if modern_teleport {
import net.minecraft.world.entity.Relative
//?}
//? if item_components {
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.component.ResolvableProfile
//?}
//? if chunk_result {
import net.minecraft.world.level.chunk.status.ChunkStatus
//?} else
//import net.minecraft.world.level.chunk.ChunkStatus
//? if sign_slots {
import net.minecraft.world.level.block.entity.SignTextSlot
//?}

/**
 * xPlots on NeoForge 1.21.1, 1.21.11 and 26.3 and Forge 1.20.1, server-side: players through the server,
 * blocks as Minecraft's own states (`minecraft:oak_stairs[facing=north]`, parsed as `/setblock`
 * does), signs waxed so nobody edits them, chunks loaded in the background by Minecraft's chunk
 * system, the core's chest menus, and permissions through the loader's permission API. There's no
 * WorldGuard or WorldEdit here: xPlots' own regions protect fields ([co.xenastudios.xplots.WorldProtection]),
 * and fields are selected with the wand. Everything that touches the world runs on the server
 * thread.
 */
internal class NeoForgePlotServer(private val platform: NeoForgePlatform, private val cache: PlayerCache) : PlotServer {
    private val server get() = platform.server

    private fun player(ref: PlayerRef): ServerPlayer? = server?.player(ref)

    private fun level(world: String): ServerLevel? = server?.level(WorldRef.of(world))

    private fun onServer(work: () -> Unit) {
        val s = server ?: return
        if (s.isSameThread) work() else s.execute(work)
    }

    // ---- players ----

    override fun online(): List<PlayerRef> = server?.playerList?.players?.map { it.ref }.orEmpty()
    override fun isOnline(player: PlayerRef): Boolean = player(player) != null
    override fun name(player: PlayerRef): String? = player(player)?.scoreboardName ?: cache.get(player)?.name

    override fun send(player: PlayerRef, message: Component) {
        val p = player(player) ?: return
        val drawn = MinecraftRenderer.draw(message)
        onServer { p.sendSystemMessage(drawn) }
    }

    override fun actionBar(player: PlayerRef, message: Component) {
        val p = player(player) ?: return
        val text = MinecraftRenderer.draw(message)
        onServer {
            //? if overlay_message {
            p.sendOverlayMessage(text)
            //?} else
            //p.displayClientMessage(text, true)
        }
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean = player(player)?.let { platform.permissions.has(it, node) } == true

    // The permission API can't list a player's permissions, so each number is asked, highest first.
    override fun highestNumbered(player: PlayerRef, prefix: String): Int {
        val p = player(player) ?: return -1
        for (n in NUMBERED downTo 0) if (platform.permissions.has(p, prefix + n)) return n
        return -1
    }

    override fun position(player: PlayerRef): Location? {
        val p = player(player) ?: return null
        return Location(p.level().ref, p.x, p.y, p.z, p.yRot, p.xRot)
    }

    override fun known(name: String): Known? {
        server?.playerList?.getPlayerByName(name)?.let { return Known(it.ref, it.scoreboardName) }
        return cache.find(name)?.let { Known(it.player, it.name) }
    }

    override fun teleport(player: PlayerRef, to: Location) {
        val p = player(player) ?: return
        val level = server?.level(to.world) ?: return
        onServer {
            //? if modern_teleport {
            p.teleportTo(level, to.x, to.y, to.z, emptySet<Relative>(), to.yaw, to.pitch, true)
            //?} else
            //p.teleportTo(level, to.x, to.y, to.z, to.yaw, to.pitch)
        }
    }

    // Minecraft has no hiding of one player from another; xVanish's is asked through Hooks.
    override fun canSee(viewer: PlayerRef, target: PlayerRef): Boolean = player(target) != null

    // ---- the world ----

    override fun hasWorld(world: String): Boolean = level(world) != null
    override fun worlds(): List<String> = server?.allLevels?.map { it.ref.name }.orEmpty()

    override fun isLoaded(world: String, chunkX: Int, chunkZ: Int): Boolean = level(world)?.chunkSource?.hasChunk(chunkX, chunkZ) == true

    // Minecraft's chunk system loads it off the server thread and settles there; a set on a
    // chunk that has unloaded again since loads it back, so nothing needs holding.
    override fun load(world: String, chunkX: Int, chunkZ: Int): Pending<Boolean> {
        val done = newPending<Boolean>()
        onServer {
            val level = level(world)
            if (level == null) {
                done.resolve(false)
                return@onServer
            }
            level.chunkSource.getChunkFuture(chunkX, chunkZ, ChunkStatus.FULL, true).whenComplete { result, error ->
                //? if chunk_result {
                done.resolve(error == null && result != null && result.isSuccess)
                //?} else
                //done.resolve(error == null && result != null && result.left().isPresent)
            }
        }
        return done
    }

    override fun release(world: String, chunkX: Int, chunkZ: Int) {}

    override fun stateAt(world: String, x: Int, y: Int, z: Int): String {
        val level = level(world) ?: return AIR
        return BlockStateParser.serialize(level.getBlockState(BlockPos(x, y, z)))
    }

    override fun compile(state: String): Any? = try {
        //? if registry_lookup {
        BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, state, false).blockState()
        //?} else
        //BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), state, false).blockState()
    } catch (e: Exception) {
        null
    }

    override fun matches(world: String, x: Int, y: Int, z: Int, compiled: Any): Boolean = level(world)?.getBlockState(BlockPos(x, y, z)) === compiled

    override fun holds(compiled: Any): Boolean = (compiled as BlockState).hasBlockEntity()

    override fun set(world: String, x: Int, y: Int, z: Int, compiled: Any, fresh: Boolean) {
        val level = level(world) ?: return
        val pos = BlockPos(x, y, z)
        if (fresh) {
            (level.getBlockEntity(pos) as? Container)?.clearContent()
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), SET_FLAGS)
        }
        level.setBlock(pos, compiled as BlockState, SET_FLAGS)
    }

    override fun clearOut(world: String, box: Box, front: Location) {
        val level = level(world) ?: return
        val area = AABB(box.minX.toDouble(), box.minY.toDouble(), box.minZ.toDouble(), box.maxX + 1.0, box.maxY + 1.0, box.maxZ + 1.0)
        for (entity in level.getEntities(null as Entity?, area)) {
            when {
                entity is ServerPlayer -> teleport(entity.ref, front)
                // Not mobs: a pet standing in the plot is someone's.
                entity is ItemEntity || entity is HangingEntity || entity is ArmorStand || entity is FallingBlockEntity || entity is ExperienceOrb ||
                    entity is PrimedTnt || (isVehicle(entity) && entity.passengers.isEmpty()) ->
                    entity.discard()
            }
        }
    }

    // Boats, rafts and minecarts, by their ids: their classes moved between lines.
    private fun isVehicle(entity: Entity): Boolean =
        BuiltInRegistries.ENTITY_TYPE.getKey(entity.type).path.let { it.endsWith("boat") || it.endsWith("raft") || it.endsWith("minecart") }

    override fun isFree(world: String, x: Int, y: Int, z: Int): Boolean {
        val state = level(world)?.getBlockState(BlockPos(x, y, z)) ?: return false
        return state.isAir || state.canBeReplaced()
    }

    // ---- signs ----

    override fun isSign(world: String, x: Int, y: Int, z: Int): Boolean = level(world)?.getBlockState(BlockPos(x, y, z))?.block is SignBlock

    override fun placeSign(world: String, x: Int, y: Int, z: Int, material: String, facing: Int) {
        val level = level(world) ?: return
        val id = Identifier.tryParse(if (':' in material) material.lowercase() else "minecraft:" + material.lowercase())
        val block = id?.let { if (BuiltInRegistries.BLOCK.containsKey(it)) blockOf(it) else null } as? StandingSignBlock ?: Blocks.OAK_SIGN as StandingSignBlock
        // Minecraft's rotation counts from south; xPlots' facings from north, clockwise both.
        val state = block.defaultBlockState().setValue(StandingSignBlock.ROTATION, (facing + 8).mod(16))
        level.setBlock(BlockPos(x, y, z), state, 3)
    }

    private fun blockOf(id: Identifier): net.minecraft.world.level.block.Block =
        //? if registry_lookup {
        BuiltInRegistries.BLOCK.getValue(id)
        //?} else
        //BuiltInRegistries.BLOCK.get(id)

    override fun writeSign(world: String, x: Int, y: Int, z: Int, lines: List<Component>): Boolean {
        val level = level(world) ?: return false
        val pos = BlockPos(x, y, z)
        val sign = level.getBlockEntity(pos) as? SignBlockEntity ?: return false
        val drawn = List(4) { i -> lines.getOrNull(i)?.let(MinecraftRenderer::draw) ?: net.minecraft.network.chat.Component.empty() }
        //? if sign_slots {
        sign.setText(SignText(drawn, drawn, net.minecraft.world.item.DyeColor.BLACK, false), SignTextSlot.FRONT)
        //?} else
        //sign.setText(SignText(drawn.toTypedArray(), drawn.toTypedArray(), net.minecraft.world.item.DyeColor.BLACK, false), true)
        sign.setWaxed(true)
        sign.setChanged()
        val state = level.getBlockState(pos)
        level.sendBlockUpdated(pos, state, state, 3)
        return true
    }

    override fun removeSign(world: String, x: Int, y: Int, z: Int) {
        val level = level(world) ?: return
        val pos = BlockPos(x, y, z)
        if (level.getBlockState(pos).block is SignBlock) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3)
    }

    // ---- what players see and hold ----

    override fun dust(player: PlayerRef, x: Double, y: Double, z: Double, rgb: Int, size: Float, count: Int, spread: Double) {
        val p = player(player) ?: return
        //? if dust_rgb {
        val dust = DustParticleOptions(rgb, size)
        //?} else
        //val dust = DustParticleOptions(org.joml.Vector3f(((rgb shr 16) and 255) / 255f, ((rgb shr 8) and 255) / 255f, (rgb and 255) / 255f), size)
        //? if modern_teleport {
        val level = p.level()
        //?} else
        //val level = p.level() as? ServerLevel ?: return
        //? if particles_always {
        level.sendParticles(p, dust, true, true, x, y, z, count, spread, spread, spread, 0.0)
        //?} else
        //level.sendParticles(p, dust, true, x, y, z, count, spread, spread, spread, 0.0)
    }

    override fun giveWand(player: PlayerRef, name: Component, lore: List<Component>) {
        val p = player(player) ?: return
        val wand = menus.item(Icon("minecraft:blaze_rod", name = name, lore = lore, glow = true)) ?: return
        //? if item_components {
        CustomData.update(DataComponents.CUSTOM_DATA, wand) { it.putBoolean(WAND, true) }
        //?} else
        //wand.getOrCreateTag().putBoolean(WAND, true)
        menus.give(player, listOf(wand))
        p.inventoryMenu.broadcastChanges()
    }

    /** Whether [stack] is xPlots' wand: a blaze rod first, so a click with anything else costs one check. */
    fun isWand(stack: ItemStack): Boolean {
        if (!stack.`is`(Items.BLAZE_ROD)) return false
        //? if item_components {
        return stack.get(DataComponents.CUSTOM_DATA)?.copyTag()?.contains(WAND) == true
        //?} else
        //return stack.tag?.contains(WAND) == true
    }

    override fun icon(id: String): Icon? {
        if (id == "air" || id == "minecraft:air") return null
        val key = Identifier.tryParse(if (':' in id) id.lowercase() else "minecraft:" + id.lowercase())
        return Icon(if (key != null && BuiltInRegistries.ITEM.containsKey(key)) key.toString() else FALLBACK)
    }

    override fun head(player: PlayerRef, name: String): String? = try {
        val stack = ItemStack(Items.PLAYER_HEAD)
        val profile = GameProfile(java.util.UUID.fromString(player.toString()), name)
        //? if resolved_profile {
        stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile))
        //?} else if item_components {
        /*stack.set(DataComponents.PROFILE, ResolvableProfile(profile))
        *///?} else {
        /*stack.getOrCreateTag().put("SkullOwner", net.minecraft.nbt.NbtUtils.writeGameProfile(net.minecraft.nbt.CompoundTag(), profile))
        *///?}
        menus.data(stack)
    } catch (e: Exception) {
        null
    }

    override val menus: NeoForgeMenus get() = platform.menus

    // ---- item currency ----

    private fun matches(stack: ItemStack, currency: ItemCurrency): Boolean {
        if (stack.isEmpty) return false
        val id = BuiltInRegistries.ITEM.getKey(stack.item).toString()
        val wanted = if (':' in currency.material) currency.material.lowercase() else "minecraft:" + currency.material.lowercase()
        if (id != wanted) return false
        if (currency.name.isNotBlank() && stack.hoverName.string != currency.name) return false
        if (currency.customModelData != 0 && modelData(stack) != currency.customModelData) return false
        return true
    }

    private fun modelData(stack: ItemStack): Int =
        //? if model_floats {
        stack.get(DataComponents.CUSTOM_MODEL_DATA)?.floats()?.firstOrNull()?.toInt() ?: 0
        //?} else if item_components {
        /*stack.get(DataComponents.CUSTOM_MODEL_DATA)?.value() ?: 0
        *///?} else {
        /*stack.tag?.getInt("CustomModelData") ?: 0
        *///?}

    override fun countItems(player: PlayerRef, currency: ItemCurrency): Int {
        val inventory = player(player)?.inventory ?: return 0
        var count = 0
        for (slot in 0 until SLOTS) {
            val stack = inventory.getItem(slot)
            if (matches(stack, currency)) count += stack.count
        }
        return count
    }

    override fun takeItems(player: PlayerRef, currency: ItemCurrency, amount: Int): Boolean {
        if (countItems(player, currency) < amount) return false
        val inventory = player(player)?.inventory ?: return false
        var left = amount
        for (slot in 0 until SLOTS) {
            if (left == 0) break
            val stack = inventory.getItem(slot)
            if (!matches(stack, currency)) continue
            val n = minOf(stack.count, left)
            stack.shrink(n)
            left -= n
        }
        inventory.setChanged()
        return true
    }

    override fun giveItems(player: PlayerRef, currency: ItemCurrency, amount: Int) {
        val wanted = if (':' in currency.material) currency.material.lowercase() else "minecraft:" + currency.material.lowercase()
        val icon = Icon(wanted, name = if (currency.name.isBlank()) null else Component.text(currency.name))
        val one = menus.item(icon) ?: return
        val stacks = ArrayList<Any>()
        var left = amount
        while (left > 0) {
            val n = minOf(one.maxStackSize.coerceAtLeast(1), left)
            stacks += one.copyWithCount(n)
            left -= n
        }
        menus.give(player, stacks)
    }

    // ---- what the server has beside: nothing, on NeoForge and Forge ----

    override fun regions(): RegionBackend? = null

    override fun worldEditSelection(player: PlayerRef): Pair<String, Box>? = null

    private companion object {
        const val AIR = "minecraft:air"
        const val FALLBACK = "minecraft:stone"
        const val WAND = "xplots_wand"

        /** The highest `xplots.limit.<n>` asked for. */
        const val NUMBERED = 100

        /** The storage and hotbar: 0 to 8 the hotbar, 9 to 35 the rest. */
        const val SLOTS = 36

        /** Tell clients (2), skip neighbours' shape updates (16) and drop nothing (32): no physics. */
        const val SET_FLAGS = 2 or 16 or 32
    }
}
