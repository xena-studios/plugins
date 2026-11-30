package co.xenastudios.xteleport.bukkit

import org.bukkit.Server
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

/**
 * The combat plugins xTeleport asks whether a player is in combat, on Bukkit: CombatLogX,
 * PvPManager (4.x and the older `me.NoChance` API), DeluxeCombat and CombatTagPlus. Each through its
 * own API, by reflection, so none of them is needed to build xTeleport or to load it, and nothing
 * is looked for until the first teleport (or `combat.own-tag`) asks. A plugin that's there but
 * whose API isn't as expected (a version that renamed it) is said once in the console and skipped.
 */
internal class CombatPlugins(private val server: Server, private val warn: (String) -> Unit) {
    private class Hook(val name: String, val plugin: Plugin, val check: (Player) -> Boolean)

    @Volatile
    private var found: List<Hook>? = null

    // Each hook that failed as it was asked, so it's said once.
    private val failed = ConcurrentHashMap<String, Boolean>()

    /** The hooked plugins' names. */
    fun names(): List<String> = hooks().map { it.name }

    /** Whether one of them says [player] is in combat. */
    fun inCombat(player: Player): Boolean {
        for (hook in hooks()) {
            if (!hook.plugin.isEnabled) continue
            try {
                if (hook.check(player)) return true
            } catch (e: Exception) {
                if (failed.put(hook.name, true) == null) warn("Couldn't ask ${hook.name} whether a player is in combat: ${(e.cause ?: e)}")
            } catch (e: LinkageError) {
                if (failed.put(hook.name, true) == null) warn("Couldn't ask ${hook.name} whether a player is in combat: $e")
            }
        }
        return false
    }

    private fun hooks(): List<Hook> = found ?: synchronized(this) { found ?: find().also { found = it } }

    private fun find(): List<Hook> {
        val out = ArrayList<Hook>()
        for (name in NAMES) {
            val plugin = server.pluginManager.getPlugin(name) ?: continue
            val check = try {
                hook(name, plugin)
            } catch (e: ReflectiveOperationException) {
                null
            } catch (e: LinkageError) {
                null
            }
            if (check == null) {
                warn("$name is installed, but its API isn't one xTeleport knows, so its combat tags don't stop teleports. Tell us its version.")
            } else {
                out += Hook(name, plugin, check)
            }
        }
        return out
    }

    private fun hook(name: String, plugin: Plugin): ((Player) -> Boolean)? {
        val loader = plugin.javaClass.classLoader
        val player = Player::class.java
        when (name) {
            // ICombatLogX.getCombatManager().isInCombat(Player)
            "CombatLogX" -> {
                val manager = method(plugin.javaClass, "getCombatManager")
                val isIn = method(manager.returnType, "isInCombat", player)
                return { p: Player -> isIn.invoke(manager.invoke(plugin), p) == true }
            }
            // 4.x: CombatPlayer.get(Player)?.isInCombat(); before: PvPManager.getPlayerHandler().get(Player).isInCombat()
            "PvPManager" -> {
                val modern = type("me.chancesd.pvpmanager.player.CombatPlayer", loader)
                if (modern != null) {
                    val get = method(modern, "get", player)
                    val isIn = method(modern, "isInCombat")
                    return { p: Player -> get.invoke(null, p)?.let { isIn.invoke(it) } == true }
                }
                val handler = method(plugin.javaClass, "getPlayerHandler")
                val get = method(handler.returnType, "get", player)
                val isIn = method(get.returnType, "isInCombat")
                return { p: Player -> get.invoke(handler.invoke(plugin), p)?.let { isIn.invoke(it) } == true }
            }
            // new DeluxeCombatAPI().isInCombat(Player)
            "DeluxeCombat" -> {
                val api = type("nl.marido.deluxecombat.api.DeluxeCombatAPI", loader) ?: return null
                val isIn = method(api, "isInCombat", player)
                val instance = api.getConstructor().newInstance()
                return { p: Player -> isIn.invoke(instance, p) == true }
            }
            // CombatTagPlus.getTagManager().isTagged(UUID)
            else -> {
                val tags = method(plugin.javaClass, "getTagManager")
                val isTagged = method(tags.returnType, "isTagged", java.util.UUID::class.java)
                return { p: Player -> isTagged.invoke(tags.invoke(plugin), p.uniqueId) == true }
            }
        }
    }

    private companion object {
        val NAMES = listOf("CombatLogX", "PvPManager", "DeluxeCombat", "CombatTagPlus")

        fun type(name: String, loader: ClassLoader?): Class<*>? = try {
            Class.forName(name, true, loader)
        } catch (e: ClassNotFoundException) {
            null
        }

        // A public method, made callable even where its class isn't public.
        fun method(type: Class<*>, name: String, vararg parameters: Class<*>): Method = type.getMethod(name, *parameters).also {
            try {
                it.isAccessible = true
            } catch (e: RuntimeException) {
                // Kept as it is: a public method of a public class needs nothing.
            }
        }
    }
}
