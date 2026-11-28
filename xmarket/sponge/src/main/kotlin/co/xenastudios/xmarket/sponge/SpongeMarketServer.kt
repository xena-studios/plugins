package co.xenastudios.xmarket.sponge

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.chat.ChatBridge
import co.xenastudios.core.common.concurrentMap
import co.xenastudios.core.api.event.EventPriority
import co.xenastudios.core.common.menu.Icon
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.later
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.jvm.text.AdventureRenderer
import co.xenastudios.core.sponge.PlayerJoinEvent
import co.xenastudios.core.sponge.PlayerQuitEvent
import co.xenastudios.core.sponge.SpongeItems
import co.xenastudios.core.sponge.SpongeMenus
import co.xenastudios.core.sponge.SpongePlatform
import co.xenastudios.core.sponge.ref
import co.xenastudios.xmarket.Economy
import co.xenastudios.xmarket.Features
import co.xenastudios.xmarket.Held
import co.xenastudios.xmarket.MarketServer
import co.xenastudios.xmarket.PlayerEvents
import co.xenastudios.xmarket.Take
import co.xenastudios.xmarket.XMoneyBridge
import co.xenastudios.xmarket.api.ItemKey
import co.xenastudios.xmarket.price.ItemAliases
import co.xenastudios.xmarket.price.ItemSpec
import org.spongepowered.api.ResourceKey
import org.spongepowered.api.Sponge
import org.spongepowered.api.data.Keys
import org.spongepowered.api.entity.living.player.server.ServerPlayer
import org.spongepowered.api.item.enchantment.Enchantment
import org.spongepowered.api.item.enchantment.EnchantmentType
import org.spongepowered.api.item.inventory.ItemStack
import org.spongepowered.api.item.inventory.Slot
import org.spongepowered.api.item.potion.PotionType
import org.spongepowered.api.registry.RegistryTypes
import org.spongepowered.api.util.Tristate
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.toJavaUuid

/**
 * xMarket on Sponge, API 8 on: the player's inventory (its 36 hotbar and storage slots),
 * permissions through Sponge's permission service, the core's chest menus ([SpongeMenus]), chat
 * prompts through the core's chat bridge, and money through xMoney or Sponge's economy service.
 * Items are SpongeAPI's: an id from the item registry, a potion's type and a book's stored
 * enchantments from their data keys. There's no placeholder plugin on Sponge that xMarket reads,
 * so an entry with requirements can't be used here.
 */
internal class SpongeMarketServer(private val platform: SpongePlatform) : MarketServer {
    override val features: Features = Features(items = "SpongeAPI's item registry and data keys", placeholders = false)

    @Volatile
    override var renamedIsPlain: Boolean = true

    /** The plugin, once made: what the price list says about an item's data. */
    @Volatile
    var xmarket: co.xenastudios.xmarket.XMarketPlugin? = null

    override val menus: SpongeMenus get() = platform.menus

    private fun player(ref: PlayerRef): ServerPlayer? =
        if (Sponge.isServerAvailable()) Sponge.server().player(ref.uuid.toJavaUuid()).orElse(null) else null

    override fun isOnline(player: PlayerRef): Boolean = player(player) != null
    override fun name(player: PlayerRef): String? = player(player)?.name()
    override fun online(): List<PlayerRef> = if (Sponge.isServerAvailable()) Sponge.server().onlinePlayers().map { it.ref } else emptyList()

    override fun send(player: PlayerRef, message: Component) {
        player(player)?.sendMessage(AdventureRenderer.draw(message))
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean = player(player)?.let { platform.permissions.has(it, node) } == true

    // Given outright, not as part of everything: Sponge's own permission service gives an operator
    // every node, as a `*` does elsewhere, so a subject that has a node no one would ever give is
    // given everything, and no single node counts as given to them (so an operator doesn't get
    // every xmarket.discount.<n> at once, as the contract says).
    override fun hasExplicit(player: PlayerRef, node: String): Boolean {
        val p = player(player) ?: return false
        return p.permissionValue(node) == Tristate.TRUE && p.permissionValue(EVERYTHING) != Tristate.TRUE
    }

    private val icons = concurrentMap<String, Any>()

    override fun icon(spec: ItemSpec): Icon? {
        val key = spec.key + (spec.data?.hashCode() ?: 0)
        icons[key]?.let { return it as? Icon }
        val stack = create(spec)
        val icon = if (stack == null) NONE else Icon(spec.id, data = if (spec.data != null || spec.specific > 0) menus.data(stack) else null)
        icons[key] = icon
        return icon as? Icon
    }

    override fun knownItems(): Set<String> =
        RegistryTypes.ITEM_TYPE.get().streamEntries().map { ItemAliases.current(it.key().formatted()) }.collect(java.util.stream.Collectors.toSet())

    private fun id(stack: ItemStack): String = ItemAliases.current(RegistryTypes.ITEM_TYPE.get().valueKey(stack.type()).formatted())

    override fun key(native: Any): ItemKey {
        val stack = native as ItemStack
        val id = id(stack)
        var potion: String? = null
        stack.get(Keys.POTION_TYPE).ifPresent { type -> potion = RegistryTypes.POTION_TYPE.get().valueKey(type).value() }
        val enchantments = LinkedHashMap<String, Int>()
        for (e in stack.get(Keys.STORED_ENCHANTMENTS).orElse(emptyList())) {
            enchantments[RegistryTypes.ENCHANTMENT_TYPE.get().valueKey(e.type()).formatted()] = e.level()
        }
        var plain = stack.get(Keys.LORE).map { it.isEmpty() }.orElse(true)
        if (stack.get(Keys.CUSTOM_NAME).isPresent && !renamedIsPlain) plain = false
        val data = if (!plain && xmarket?.prices?.wantsData(id) == true) menus.data(stack) else null
        return ItemKey(id, stack.quantity(), potion, enchantments, plain, data)
    }

    /** One of [spec], as this server makes it; `null` if it has no such item. */
    private fun create(spec: ItemSpec): ItemStack? {
        val stack = (menus.item(Icon(spec.id, data = spec.data)) ?: ItemAliases.older(spec.id)?.let { menus.item(Icon(it)) }) ?: return null
        stack.setQuantity(1)
        if (spec.data != null) return stack
        val potion = spec.potion
        if (potion != null) {
            val type = RegistryTypes.POTION_TYPE.get().findValue<PotionType>(ResourceKey.minecraft(potion)).orElse(null) ?: return null
            stack.offer(Keys.POTION_TYPE, type)
        }
        if (spec.enchantments.isNotEmpty()) {
            val stored = ArrayList<Enchantment>()
            for ((key, level) in spec.enchantments) {
                val resource = try {
                    ResourceKey.resolve(key)
                } catch (e: RuntimeException) {
                    return null
                }
                val type = RegistryTypes.ENCHANTMENT_TYPE.get().findValue<EnchantmentType>(resource).orElse(null) ?: return null
                stored += Enchantment.of(type, level)
            }
            stack.offer(Keys.STORED_ENCHANTMENTS, stored)
        }
        return stack
    }

    override fun copy(native: Any, amount: Int): Any = (native as ItemStack).copy().also { it.setQuantity(amount) }

    // The 36 slots: 0 to 8 the hotbar, 9 to 35 the rest, as on Bukkit and Fabric.
    private fun slots(player: ServerPlayer): List<Slot> {
        val primary = player.inventory().primary()
        return primary.hotbar().slots() + primary.storage().slots()
    }

    override fun hand(player: PlayerRef): Held? {
        val p = player(player) ?: return null
        val slot = p.inventory().primary().hotbar().selectedSlotIndex()
        val stack = slots(p).getOrNull(slot)?.peek()?.takeUnless { it.isEmpty } ?: return null
        return Held(slot, key(stack), stack)
    }

    override fun inventory(player: PlayerRef): List<Held> {
        val p = player(player) ?: return emptyList()
        val out = ArrayList<Held>()
        for ((slot, s) in slots(p).withIndex()) {
            val stack = s.peek()
            if (!stack.isEmpty) out += Held(slot, key(stack), stack)
        }
        return out
    }

    override fun take(player: PlayerRef, takes: List<Take>): List<Any>? {
        val slots = player(player)?.let(::slots) ?: return null
        for (t in takes) {
            val stack = slots.getOrNull(t.slot)?.peek() ?: return null
            if (stack.isEmpty || stack.quantity() < t.amount || id(stack) != t.item.id) return null
        }
        val out = ArrayList<Any>(takes.size)
        for (t in takes) {
            val slot = slots[t.slot]
            val stack = slot.peek()
            out += stack.copy().also { it.setQuantity(t.amount) }
            if (stack.quantity() == t.amount) {
                slot.clear()
            } else {
                stack.setQuantity(stack.quantity() - t.amount)
                SpongeItems.set(slot, 0, stack)
            }
        }
        return out
    }

    override fun give(player: PlayerRef, natives: List<Any>) {
        menus.give(player, natives)
    }

    // The same item but for how many: compared as one of each.
    private fun same(a: ItemStack, b: ItemStack): Boolean {
        val x = a.copy().also { it.setQuantity(1) }
        val y = b.copy().also { it.setQuantity(1) }
        return x.equalTo(y)
    }

    override fun room(player: PlayerRef, spec: ItemSpec, max: Int): Int {
        val slots = player(player)?.let(::slots) ?: return 0
        val template = create(spec) ?: return 0
        val size = template.maxStackQuantity().coerceAtLeast(1)
        var room = 0
        for (slot in slots) {
            val s = slot.peek()
            room += if (s.isEmpty) size else if (same(s, template)) (size - s.quantity()).coerceAtLeast(0) else 0
            if (room >= max) return max
        }
        return room
    }

    override fun giveNew(player: PlayerRef, spec: ItemSpec, amount: Int): Int {
        val slots = player(player)?.let(::slots) ?: return 0
        val template = create(spec) ?: return 0
        val fits = room(player, spec, amount)
        val size = template.maxStackQuantity().coerceAtLeast(1)
        var left = fits
        for (slot in slots) {
            if (left == 0) break
            val s = slot.peek()
            if (s.isEmpty || !same(s, template)) continue
            val n = minOf(size - s.quantity(), left)
            if (n <= 0) continue
            s.setQuantity(s.quantity() + n)
            SpongeItems.set(slot, 0, s)
            left -= n
        }
        for (slot in slots) {
            if (left == 0) break
            if (!slot.peek().isEmpty) continue
            val n = minOf(size, left)
            SpongeItems.set(slot, 0, template.copy().also { it.setQuantity(n) })
            left -= n
        }
        return fits - left
    }

    override fun dropNew(player: PlayerRef, spec: ItemSpec, amount: Int) {
        val template = create(spec) ?: return
        var left = amount
        val stacks = ArrayList<Any>()
        while (left > 0) {
            val n = minOf(template.maxStackQuantity().coerceAtLeast(1), left)
            stacks += template.copy().also { it.setQuantity(n) }
            left -= n
        }
        menus.give(player, stacks)
    }

    override fun count(player: PlayerRef, spec: ItemSpec): Int = inventory(player).filter { spec.matches(it.item) }.sumOf { it.item.amount }

    override fun takeItems(player: PlayerRef, spec: ItemSpec, amount: Int): Boolean {
        if (count(player, spec) < amount) return false
        val slots = player(player)?.let(::slots) ?: return false
        var left = amount
        for (h in inventory(player)) {
            if (left == 0) break
            if (!spec.matches(h.item)) continue
            val slot = slots[h.slot]
            val stack = slot.peek()
            val n = minOf(stack.quantity(), left)
            if (n == stack.quantity()) {
                slot.clear()
            } else {
                stack.setQuantity(stack.quantity() - n)
                SpongeItems.set(slot, 0, stack)
            }
            left -= n
        }
        return true
    }

    override fun level(player: PlayerRef): Int = player(player)?.get(Keys.EXPERIENCE_LEVEL)?.orElse(0) ?: 0

    override fun addLevels(player: PlayerRef, change: Int): Boolean {
        val p = player(player) ?: return false
        val level = p.get(Keys.EXPERIENCE_LEVEL).orElse(0)
        if (level + change < 0) return false
        return p.offer(Keys.EXPERIENCE_LEVEL, level + change).isSuccessful
    }

    override fun console(command: String) {
        platform.scheduler.run(Where.Global) {
            if (!Sponge.isServerAvailable()) return@run
            try {
                Sponge.server().commandManager().process(command)
            } catch (e: Exception) {
                platform.log.warn("Running /$command for a shop entry failed: $e")
            }
        }
    }

    override fun placeholders(player: PlayerRef, text: String): String? = null

    // ---- chat prompts ----

    private val prompts = concurrentMap<UUID, (String?) -> Unit>()

    @Volatile
    private var chat: ChatBridge? = null

    override fun ask(player: PlayerRef, seconds: Int, answer: (String?) -> Unit) {
        val id = player.uuid.toJavaUuid()
        prompts[id] = answer
        listen()
        platform.scheduler.later(Where.on(player), seconds.seconds) { if (prompts.remove(id, answer)) answer(null) }
    }

    // Through the core's chat bridge, first among the plugins: an answer is no chat line.
    private fun listen() {
        if (chat != null) return
        synchronized(this) {
            if (chat != null) return
            val bridge = platform.chat(EventPriority.LOWEST)
            bridge.listen(EventPriority.LOWEST) { event ->
                val answer = prompts.remove(event.sender.uuid.toJavaUuid()) ?: return@listen
                event.isCancelled = true
                val text = event.originalMessage
                platform.scheduler.run(Where.on(event.sender)) { answer(text) }
            }
            chat = bridge
        }
    }

    // ---- money ----

    @Volatile
    private var economy: Economy? = null

    @Volatile
    private var lookedAt = 0L

    override fun economy(which: String): Economy? {
        economy?.let { return it }
        val now = System.currentTimeMillis()
        if (now - lookedAt < 5_000) return null
        lookedAt = now
        val xmoney = if (which != "vault") XMoneyBridge.find(SpongeMarketServer::class.java.classLoader) else null
        val found = xmoney ?: SpongeEconomyMoney.find()
        economy = found
        return found
    }

    override fun watchPlayers(listener: PlayerEvents): AutoCloseable {
        val joins = platform.events.subscribe(PlayerJoinEvent.TYPE) { listener.joined(it.player, it.name) }
        val quits = platform.events.subscribe(PlayerQuitEvent.TYPE) {
            prompts.remove(it.player.uuid.toJavaUuid())
            listener.quit(it.player)
        }
        return AutoCloseable {
            joins.cancel()
            quits.cancel()
        }
    }

    private companion object {
        val NONE = Any()

        /** A node no one gives: whoever has it is given every node. */
        const val EVERYTHING = "xmarket.internal.granted-everything"
    }
}
