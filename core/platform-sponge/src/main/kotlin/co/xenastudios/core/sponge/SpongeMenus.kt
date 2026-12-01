package co.xenastudios.core.sponge

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.menu.Click
import co.xenastudios.core.common.menu.DepositHandler
import co.xenastudios.core.common.menu.Forms
import co.xenastudios.core.common.menu.Head
import co.xenastudios.core.common.menu.Icon
import co.xenastudios.core.common.menu.Menu
import co.xenastudios.core.common.menu.MenuStack
import co.xenastudios.core.common.menu.MenuView
import co.xenastudios.core.common.menu.Menus
import co.xenastudios.core.common.platform.Log
import co.xenastudios.core.common.scheduler.Task
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.later
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.jvm.menu.BedrockForms
import co.xenastudios.core.jvm.text.AdventureRenderer
import org.spongepowered.api.event.Cancellable
import org.spongepowered.api.event.Event
import org.spongepowered.api.event.message.PlayerChatEvent
import org.spongepowered.api.profile.GameProfile
import net.kyori.adventure.text.format.TextDecoration
import org.spongepowered.api.ResourceKey
import org.spongepowered.api.data.Key
import org.spongepowered.api.data.Keys
import org.spongepowered.api.data.persistence.DataFormats
import org.spongepowered.api.data.value.Value
import org.spongepowered.api.entity.EntityTypes
import org.spongepowered.api.entity.living.player.server.ServerPlayer
import org.spongepowered.api.event.Order
import org.spongepowered.api.event.entity.DestructEntityEvent
import org.spongepowered.api.item.enchantment.Enchantment
import org.spongepowered.api.item.enchantment.EnchantmentTypes
import org.spongepowered.api.item.inventory.ContainerTypes
import org.spongepowered.api.item.inventory.Inventory
import org.spongepowered.api.item.inventory.ItemStack
import org.spongepowered.api.item.inventory.ItemStackSnapshot
import org.spongepowered.api.item.inventory.menu.ClickType
import org.spongepowered.api.item.inventory.menu.ClickTypes
import org.spongepowered.api.item.inventory.menu.InventoryMenu
import org.spongepowered.api.item.inventory.menu.handler.ClickHandler
import org.spongepowered.api.item.inventory.menu.handler.CloseHandler
import org.spongepowered.api.item.inventory.menu.handler.KeySwapHandler
import org.spongepowered.api.item.inventory.menu.handler.SlotChangeHandler
import org.spongepowered.api.item.inventory.menu.handler.SlotClickHandler
import org.spongepowered.api.item.inventory.transaction.InventoryTransactionResult
import org.spongepowered.api.item.inventory.type.ViewableInventory
import org.spongepowered.api.registry.RegistryTypes
import java.lang.invoke.MethodHandle
import kotlin.time.Duration
import java.lang.invoke.MethodHandles
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.uuid.toJavaUuid
import kotlin.uuid.toKotlinUuid
import net.kyori.adventure.text.Component as AdventureComponent

/**
 * [Menus] on Sponge, with SpongeAPI's own chest menus ([InventoryMenu]): players install nothing.
 * Made by [SpongePlatform.menus] the first time a plugin asks; its quit and death listeners are
 * registered then (Sponge can't take one back, so they do nothing once closed).
 *
 * - A menu is an [InventoryMenu] over a chest of its icons whose every click, drag, number key and
 *   change is refused (each handler answers `false`, and Sponge sends the client the truth again),
 *   a click on the chest's own slots handed to the menu's handler on the next tick.
 * - A deposit is the same chest with nothing refused. As it closes (the menu's close handler, which
 *   Sponge calls on a close, another menu opening and a disconnect), or as its player leaves or is
 *   about to die, its items are taken out and handed to its handler; given back before a death,
 *   they drop with the rest.
 * - Items are SpongeAPI's: an icon's id from the item registry, its name and lore as
 *   `CUSTOM_NAME` and `LORE`, its shine `ENCHANTMENT_GLINT_OVERRIDE` where the server has it (API
 *   17 on) and a hidden enchantment below; an item's full text is SpongeAPI's SNBT of the stack.
 *
 * Every call is on the server thread, where Sponge runs players and their inventories.
 */
public class SpongeMenus internal constructor(private val platform: SpongePlatform, private val log: Log) : Menus {
    private val views = ConcurrentHashMap<UUID, Open>()

    @Volatile
    private var running = true

    init {
        SpongeQuits.listen(platform) { player -> if (running) left(player.uniqueId(), online = false) }
        // First among the death's listeners, before its drops: a deposit's items go back to the
        // player then, so they drop with the rest.
        platform.listen(DestructEntityEvent.Death::class.java, Order.FIRST) { event ->
            val entity = event.entity()
            if (running && entity is ServerPlayer) left(entity.uniqueId(), online = true)
        }
        // A chat question's answer: first among the chat's listeners (the chat bridge's and every
        // other plugin's), cancelled there; PlayerChatEvent.Submit from API 17, as SpongeChat hears.
        val submit = SpongeChat.submitEvent
        if (submit != null) platform.listen(submit, Order.FIRST) { event -> chat(event) } else platform.listen(PlayerChatEvent::class.java, Order.FIRST) { event -> chat(event) }
    }

    // ---- chat questions ----

    private class Asked(val answer: (String?) -> Unit) {
        @Volatile
        var timeout: Task? = null
    }

    private val prompts = ConcurrentHashMap<UUID, Asked>()

    private fun chat(event: Event) {
        if (!running) return
        val sender = event.cause().first(ServerPlayer::class.java).orElse(null) ?: return
        val asked = prompts.remove(sender.uniqueId()) ?: return
        (event as Cancellable).isCancelled = true
        asked.timeout?.cancel()
        val line = SpongeText.plain((event as PlayerChatEvent).message())
        platform.scheduler.run(Where.on(PlayerRef.of(sender.uniqueId().toKotlinUuid()))) { asked.answer(line) }
    }

    override fun ask(viewer: PlayerRef, timeout: Duration, answer: (String?) -> Unit): Boolean {
        player(viewer) ?: return false
        val id = viewer.uuid.toJavaUuid()
        val asked = Asked(answer)
        prompts.put(id, asked)?.timeout?.cancel()
        asked.timeout = platform.scheduler.later(Where.on(viewer), timeout) { if (prompts.remove(id, asked)) answer(null) }
        return true
    }

    override fun stopAsking(viewer: PlayerRef) {
        prompts.remove(viewer.uuid.toJavaUuid())?.timeout?.cancel()
    }

    @Volatile
    private var foundForms: Any? = null

    override val forms: Forms?
        get() {
            val found = foundForms ?: (BedrockForms.find(SpongeMenus::class.java.classLoader) ?: NO_FORMS).also { foundForms = it }
            return found as? Forms
        }

    // One open menu or deposit.
    private inner class Open(val viewer: PlayerRef, val shown: Menu?, val deposit: DepositHandler?, val inventory: ViewableInventory) : MenuView {
        @Volatile
        var closed = false

        override val menu: Menu get() = checkNotNull(shown) { "a deposit has no menu" }

        override val open: Boolean get() = !closed && views[viewer.uuid.toJavaUuid()] === this

        override fun set(slot: Int, icon: Icon?) {
            if (!open || slot !in 0 until inventory.capacity()) return
            SpongeItems.set(inventory, slot, icon?.let(::item) ?: ItemStack.empty())
        }

        override fun close() {
            if (open) player(viewer)?.closeInventory()
        }
    }

    override fun open(viewer: PlayerRef, menu: Menu): MenuView? {
        val player = player(viewer) ?: return null
        val inventory = chest(menu.rows)
        for ((slot, icon) in menu.icons.withIndex()) {
            if (slot >= menu.size) break
            if (icon != null) item(icon)?.let { SpongeItems.set(inventory, slot, it) }
        }
        val open = Open(viewer, menu, null, inventory)
        show(player, open, menu.title)
        return open
    }

    override fun deposit(viewer: PlayerRef, title: Component, rows: Int, handler: DepositHandler): Boolean {
        require(rows in 1..6) { "a deposit has 1 to 6 rows, not $rows" }
        val player = player(viewer) ?: return false
        show(player, Open(viewer, null, handler, chest(rows)), title)
        return true
    }

    private fun show(player: ServerPlayer, open: Open, title: Component) {
        val previous = views.put(player.uniqueId(), open)
        if (previous != null && previous.deposit != null) finish(previous, online = true)
        val menu = InventoryMenu.of(open.inventory)
        menu.setTitle(AdventureRenderer.draw(title))
        if (open.deposit == null) refuseEverything(menu, open)
        menu.registerClose(CloseHandler { _, _ -> ended(open, online = true) })
        if (!menu.open(player).isPresent) {
            // Sponge refused it (a plugin cancelled the open): nothing shows, so nothing is open.
            ended(open, online = true)
        }
    }

    // A menu's clicks move nothing: the chest's own go to its handler, then every one is refused.
    private fun refuseEverything(menu: InventoryMenu, open: Open) {
        menu.registerSlotClick(SlotClickHandler { _, _, _, index, type ->
            clicked(open, index, click(type))
            false
        })
        menu.registerKeySwap(KeySwapHandler { _, _, _, index, _, _ ->
            clicked(open, index, Click.NUMBER_KEY)
            false
        })
        menu.registerClick(ClickHandler { _, _, _ -> false })
        menu.registerChange(SlotChangeHandler { _, _, _, _, _, _ -> false })
    }

    // The handler hears the click on the next tick, once Sponge has finished with this one: a menu
    // opened from inside Sponge's click callback is opened, but Sponge goes on tracking the old one
    // for the player, so the new one's clicks would reach no handler.
    private fun clicked(open: Open, index: Int, click: Click) {
        val menu = open.shown ?: return
        if (index < 0 || index >= menu.size || !open.open) return
        platform.scheduler.run(Where.Global) {
            if (!open.open) return@run
            try {
                menu.handler.click(open.viewer, open, index, click)
            } catch (e: Exception) {
                log.warn("A menu's click failed: $e")
            }
        }
    }

    override fun give(viewer: PlayerRef, stacks: List<Any>): Boolean {
        val player = player(viewer) ?: return false
        for (stack in stacks) {
            if (stack !is ItemStack || stack.isEmpty) continue
            // Into the hotbar and storage, as vanilla gives: not the armour or the off-hand.
            for (rest in SpongeItems.offer(player.inventory().primary(), stack).rejectedItems()) drop(player, SpongeItems.stack(rest))
        }
        return true
    }

    override fun data(native: Any): String? {
        val stack = (native as? ItemStack)?.takeUnless { it.isEmpty }?.copy() ?: return null
        stack.setQuantity(1)
        return try {
            DataFormats.SNBT.get().write(stack.toContainer())
        } catch (e: Exception) {
            null
        }
    }

    override fun viewing(viewer: PlayerRef): MenuView? = views[viewer.uuid.toJavaUuid()]?.takeIf { it.shown != null && it.open }

    override fun closeAll() {
        for (asked in prompts.values) asked.timeout?.cancel()
        prompts.clear()
        running = false
        for (open in views.values.toList()) {
            val player = player(open.viewer)
            if (open.deposit != null) finish(open, online = player != null)
            open.closed = true
            views.remove(open.viewer.uuid.toJavaUuid(), open)
            try {
                player?.closeInventory()
            } catch (e: Exception) {
                log.warn("Couldn't close ${player?.name()}'s menu: $e")
            }
        }
    }

    /** The item [icon] shows: its full data where it has some and it reads here, else its id. */
    public fun item(icon: Icon): ItemStack? {
        val stack = icon.data?.let(::read) ?: base(icon.item) ?: return null
        icon.head?.let { head(stack, it) }
        stack.setQuantity(icon.amount.coerceIn(1, 64))
        icon.name?.let { stack.offer(Keys.CUSTOM_NAME, plain(it)) }
        if (icon.lore.isNotEmpty()) stack.offer(Keys.LORE, icon.lore.map(::plain))
        if (icon.glow) {
            val glint = SpongeItems.glint
            if (glint != null) {
                stack.offer(glint, true)
            } else {
                stack.offer(Keys.APPLIED_ENCHANTMENTS, listOf(Enchantment.of(EnchantmentTypes.UNBREAKING, 1)))
                stack.offer(Keys.HIDE_ENCHANTMENTS, true)
            }
        }
        return stack
    }

    // A name or lore line as the menu wrote it, not in the italics Minecraft gives custom text.
    private fun plain(text: Component): AdventureComponent =
        AdventureRenderer.draw(text).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)

    private fun base(id: String): ItemStack? {
        val key = try {
            ResourceKey.resolve(id)
        } catch (e: RuntimeException) {
            return null
        }
        val type = RegistryTypes.ITEM_TYPE.get().findValue<org.spongepowered.api.item.ItemType>(key).orElse(null) ?: return null
        return ItemStack.of(type).takeUnless { it.isEmpty }
    }

    private fun read(data: String): ItemStack? = try {
        ItemStack.builder().fromContainer(DataFormats.SNBT.get().read(data)).build().takeUnless { it.isEmpty }
    } catch (e: Exception) {
        null
    }

    // A player's head: the online player's own profile, skin and all, else their UUID and name.
    private fun head(stack: ItemStack, head: Head) {
        try {
            val profile = player(head.player)?.profile() ?: GameProfile.of(head.player.uuid.toJavaUuid(), head.owner)
            stack.offer(Keys.GAME_PROFILE, profile)
        } catch (e: Exception) {
            // The default head, then.
        }
    }

    private fun player(ref: PlayerRef): ServerPlayer? = runningServer()?.player(ref.uuid.toJavaUuid())?.orElse(null)

    private fun drop(player: ServerPlayer, stack: ItemStack) {
        val world = player.world()
        val item = world.createEntity(EntityTypes.ITEM.get(), player.position())
        item.offer(Keys.ITEM_STACK_SNAPSHOT, SpongeItems.snapshot(stack))
        world.spawnEntity(item)
    }

    // A player leaving or about to die with a deposit or menu open.
    private fun left(player: UUID, online: Boolean) {
        if (!online) {
            prompts.remove(player)?.let { asked ->
                asked.timeout?.cancel()
                asked.answer(null)
            }
        }
        val open = views[player] ?: return
        ended(open, online)
    }

    private fun ended(open: Open, online: Boolean) {
        if (open.closed) return
        open.closed = true
        views.remove(open.viewer.uuid.toJavaUuid(), open)
        if (open.deposit != null) {
            finish(open, online)
        } else {
            try {
                open.shown?.handler?.closed(open.viewer)
            } catch (e: Exception) {
                log.warn("A menu's close failed: $e")
            }
        }
    }

    private fun finish(open: Open, online: Boolean) {
        val handler = open.deposit ?: return
        open.closed = true
        // Out of the chest first: from here the handler alone decides where they go.
        val items = open.inventory.slots().map { it.peek() }.filter { !it.isEmpty }.map { stack ->
            MenuStack(RegistryTypes.ITEM_TYPE.get().valueKey(stack.type()).formatted(), stack.quantity(), stack)
        }
        open.inventory.clear()
        try {
            handler.closed(open.viewer, items, online)
        } catch (e: Exception) {
            log.error("A deposit's close failed, so its items go back to its player: $e")
            give(open.viewer, items.map { it.native })
        }
    }

    // A chest of [rows] rows that's this plugin's.
    private fun chest(rows: Int): ViewableInventory {
        // Built through SpongeAPI's erased Builder.build(): EndStep.build()'s return type changed in API 17.
        val builder: org.spongepowered.api.util.Builder<*, *> =
            ViewableInventory.builder().type(CHESTS[rows - 1]).completeStructure().plugin(platform.bootstrap.container)
        return builder.build() as ViewableInventory
    }

    private companion object {
        // What forms says where there are none: looked for once.
        val NO_FORMS = Any()

        val CHESTS = listOf(
            ContainerTypes.GENERIC_9X1, ContainerTypes.GENERIC_9X2, ContainerTypes.GENERIC_9X3,
            ContainerTypes.GENERIC_9X4, ContainerTypes.GENERIC_9X5, ContainerTypes.GENERIC_9X6,
        )

        fun click(type: ClickType<*>): Click = when (type) {
            ClickTypes.CLICK_LEFT.get() -> Click.LEFT
            ClickTypes.CLICK_RIGHT.get() -> Click.RIGHT
            ClickTypes.SHIFT_CLICK_LEFT.get() -> Click.SHIFT_LEFT
            ClickTypes.SHIFT_CLICK_RIGHT.get() -> Click.SHIFT_RIGHT
            ClickTypes.CLICK_MIDDLE.get() -> Click.MIDDLE
            ClickTypes.KEY_THROW_ONE.get(), ClickTypes.KEY_THROW_ALL.get() -> Click.DROP
            ClickTypes.DOUBLE_CLICK.get() -> Click.DOUBLE
            else -> Click.OTHER
        }
    }
}

/**
 * The inventory calls whose shape changed after API 8, looked up once, for code that runs on every
 * API line: on API 8 an inventory's (and a slot's) `set` and `offer` take `ItemStack`s; from API
 * 17 they take `ItemStackLike`s (which an `ItemStack` is). A call compiled against API 8 would
 * fail there. A stack's snapshot and back were `createSnapshot` and `createStack`, and are
 * `asImmutable` and `asMutableCopy` from API 17. And the glint key, which API 17 added.
 */
public object SpongeItems {
    private val lookup = MethodHandles.publicLookup()

    private val setAt: MethodHandle = Inventory::class.java.methods
        .first { it.name == "set" && it.parameterCount == 2 && it.parameterTypes[0] == Int::class.javaPrimitiveType && it.parameterTypes[1].isAssignableFrom(ItemStack::class.java) }
        .let(lookup::unreflect)

    private val offerAll = Inventory::class.java.methods
        .first { it.name == "offer" && it.parameterCount == 1 && it.parameterTypes[0].isArray && it.parameterTypes[0].componentType.isAssignableFrom(ItemStack::class.java) }

    private val offerType: Class<*> = offerAll.parameterTypes[0].componentType

    // Fixed arity: a varargs handle would wrap the array given it in another.
    private val offerHandle: MethodHandle = lookup.unreflect(offerAll).asFixedArity()

    /** Puts [stack] in [inventory]'s slot [slot] (0 for a [org.spongepowered.api.item.inventory.Slot] itself). */
    public fun set(inventory: Inventory, slot: Int, stack: ItemStack) {
        setAt.invoke(inventory, slot, stack)
    }

    /** Offers [stack] to [inventory]: what didn't fit is the result's rejected items. */
    public fun offer(inventory: Inventory, stack: ItemStack): InventoryTransactionResult {
        val array = java.lang.reflect.Array.newInstance(offerType, 1)
        java.lang.reflect.Array.set(array, 0, stack)
        return offerHandle.invoke(inventory, array) as InventoryTransactionResult
    }

    private fun named(type: Class<*>, vararg names: String): MethodHandle = names.firstNotNullOf { name ->
        type.methods.firstOrNull { it.name == name && it.parameterCount == 0 }
    }.let(lookup::unreflect)

    private val toSnapshot: MethodHandle = named(ItemStack::class.java, "createSnapshot", "asImmutable")

    private val toStack: MethodHandle = named(ItemStackSnapshot::class.java, "createStack", "asMutableCopy")

    /** [stack]'s snapshot. */
    public fun snapshot(stack: ItemStack): ItemStackSnapshot = toSnapshot.invoke(stack) as ItemStackSnapshot

    /** A new stack of [snapshot]. */
    public fun stack(snapshot: ItemStackSnapshot): ItemStack = toStack.invoke(snapshot) as ItemStack

    /** `Keys.ENCHANTMENT_GLINT_OVERRIDE`, where the server's API has it (17 on). */
    @Suppress("UNCHECKED_CAST")
    public val glint: Key<Value<Boolean>>? = try {
        Keys::class.java.getField("ENCHANTMENT_GLINT_OVERRIDE").get(null) as Key<Value<Boolean>>
    } catch (e: ReflectiveOperationException) {
        null
    }
}
