package co.xenastudios.xvote.minestom

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.config.Sound
import co.xenastudios.core.common.family.PlayerCache
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.MinestomRenderer
import co.xenastudios.core.minestom.onlinePlayer
import co.xenastudios.core.minestom.onlinePlayers
import co.xenastudios.core.minestom.ref
import co.xenastudios.xvote.VoteServer
import net.kyori.adventure.key.Key
import net.minestom.server.MinecraftServer
import net.minestom.server.command.builder.arguments.minecraft.ArgumentItemStack
import net.minestom.server.command.builder.exception.ArgumentSyntaxException
import net.minestom.server.entity.Player
import net.minestom.server.inventory.TransactionOption
import net.minestom.server.item.ItemStack
import java.nio.charset.StandardCharsets

/**
 * xVote's [VoteServer] on Minestom, through Minestom's own API: who's online, the family's player
 * cache for names, items straight into the player's inventory (read as `/give` writes them, item
 * components too, by Minestom's own item argument), sounds by key through Adventure, and reward
 * commands through the program's command manager as the console. Minestom has no `/give` or
 * `/playsound` of its own, so a reward command runs only if the program or a library has it.
 *
 * What doesn't fit in the inventory waits for `/vote claim`, as on Bukkit, kept as the item as it
 * was written and how many are left: Minestom's own item encodings follow the protocol, which
 * changes between its builds.
 */
internal class MinestomVoteServer(private val platform: MinestomPlatform, private val cache: PlayerCache) : VoteServer {

    /** An item as the config wrote it ([spec], without its amount), and the stack it makes. */
    private class Item(val spec: String, val stack: ItemStack)

    override fun online(): List<PlayerRef> = onlinePlayers().map { it.ref }

    override fun name(player: PlayerRef): String? = onlinePlayer(player)?.username

    override fun send(player: PlayerRef, message: Component) {
        platform.delivery.deliver(player, MinestomRenderer.draw(message))
    }

    override fun console(message: Component) {
        platform.log.info(message.plain())
    }

    override fun hasPermission(player: PlayerRef, node: String): Boolean = onlinePlayer(player)?.let { platform.permissions.has(it, node) } ?: false

    override fun dispatch(line: String) {
        platform.scheduler.run(Where.Global) {
            try {
                MinecraftServer.getCommandManager().executeServerCommand(line)
            } catch (e: Exception) {
                platform.log.warn("Couldn't run /$line: $e")
            }
        }
    }

    override fun known(name: String): Pair<PlayerRef, String>? = cache.find(name)?.let { it.player to it.name }

    override fun item(written: String): Outcome<Any, String> {
        var text = written.trim()
        var amount = 1
        val space = text.lastIndexOf(' ')
        if (space > 0 && text.substring(space + 1).let { it.length in 1..4 && it.all(Char::isDigit) }) {
            amount = text.substring(space + 1).toInt()
            text = text.substring(0, space).trim()
        }
        if (text.isEmpty() || amount < 1 || ' ' in text.substringBefore('[')) return Outcome.Err("isn't an item, such as diamond 3")
        if (text.removePrefix("minecraft:").substringBefore('[') == "air") return Outcome.Err("is air")
        val stack = parse(text) ?: return Outcome.Err("isn't an item this server knows")
        if (stack.isAir) return Outcome.Err("is air")
        return Outcome.Ok(Item(text, stack.withAmount(minOf(amount, 6400))))
    }

    private fun parse(spec: String): ItemStack? = try {
        ITEM.parse(MinecraftServer.getCommandManager().consoleSender, spec)
    } catch (e: ArgumentSyntaxException) {
        null
    } catch (e: RuntimeException) {
        null
    }

    override fun give(player: PlayerRef, items: List<Any>): Pair<List<ByteArray>, Int> {
        val online = onlinePlayer(player) ?: return emptyList<ByteArray>() to 0
        val held = ArrayList<ByteArray>()
        var count = 0
        for (item in items) {
            item as Item
            val left = add(online, item.stack)
            if (left > 0) {
                held += bytes(item.spec, left)
                count += left
            }
        }
        return held to count
    }

    override fun handOut(player: PlayerRef, held: List<ByteArray>): Triple<Int, List<ByteArray>, Int> {
        val online = onlinePlayer(player) ?: return Triple(0, held, 0)
        var given = 0
        val still = ArrayList<ByteArray>()
        var count = 0
        for (bytes in held) {
            val text = String(bytes, StandardCharsets.UTF_8)
            val amount = text.substringBefore('\n').toIntOrNull()
            val spec = text.substringAfter('\n', "")
            val stack = if (amount != null && amount > 0) parse(spec)?.takeUnless { it.isAir } else null
            if (stack == null) {
                platform.log.warn("A held reward item of ${online.username}'s couldn't be read, so it's dropped: $text")
                continue
            }
            val left = add(online, stack.withAmount(amount!!))
            given += amount - left
            if (left > 0) {
                still += bytes(spec, left)
                count += left
            }
        }
        return Triple(given, still, count)
    }

    // Into the inventory a full stack at a time: how many didn't fit.
    private fun add(player: Player, stack: ItemStack): Int {
        val max = stack.maxStackSize().coerceAtLeast(1)
        var rest = stack.amount()
        var left = 0
        while (rest > 0) {
            val take = minOf(rest, max)
            rest -= take
            val back = player.inventory.addItemStack(stack.withAmount(take), TransactionOption.ALL)
            if (!back.isAir) left += back.amount()
        }
        return left
    }

    private fun bytes(spec: String, amount: Int): ByteArray = "$amount\n$spec".toByteArray(StandardCharsets.UTF_8)

    override fun playSound(player: PlayerRef, sound: Sound) {
        if (sound.isNone) return
        val online = onlinePlayer(player) ?: return
        val key = try {
            Key.key(sound.name)
        } catch (e: RuntimeException) {
            return
        }
        online.playSound(net.kyori.adventure.sound.Sound.sound(key, net.kyori.adventure.sound.Sound.Source.MASTER, sound.volume, sound.pitch))
    }

    private companion object {
        // Minestom's own reading of an item as a command writes it, components too.
        val ITEM = ArgumentItemStack("item")
    }
}
