package co.xenastudios.xteleport.teleport

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.concurrentMap
import co.xenastudios.xteleport.XTeleportPlugin
import co.xenastudios.xteleport.api.CombatHook
import co.xenastudios.xteleport.config.XTeleportConfig

/**
 * Who's in combat, so their teleports are refused (`combat:` in the config): what a combat plugin
 * the adapter hooks says ([co.xenastudios.xteleport.TeleportServer.inCombat]), what an add-on's
 * [CombatHook] says, and, with no combat plugin installed and `combat.own-tag` on, xTeleport's own
 * tag: hitting another player, or being hit by one, counts for that many seconds. Made the first
 * time a teleport is checked, or as the own tag's listener starts.
 */
public class Combat(private val plugin: XTeleportPlugin) {
    // The own tag: each player's end of combat, in epoch millis.
    private val tagged = concurrentMap<PlayerRef, Long>()

    // Add-ons' hooks, by hook, with their owner.
    private val hooks = concurrentMap<CombatHook, String>()

    // Each hook that failed once, so it's said once.
    private val warned = concurrentMap<CombatHook, Boolean>()

    /** Whether [player] is in combat, as the class says; `false` with `combat.enabled` off or `xteleport.combat.bypass`. On the player's thread. */
    public fun inCombat(player: PlayerRef): Boolean {
        val config = plugin.config
        if (!config[XTeleportConfig.combat.enabled]) return false
        val server = plugin.server
        if (server.hasPermission(player, BYPASS)) return false
        if (tagged(player, config[XTeleportConfig.combat.ownTag])) return true
        try {
            if (server.inCombat(player)) return true
        } catch (e: Exception) {
            plugin.log.warn("Couldn't ask a combat plugin whether a player is in combat: $e")
        }
        for ((hook, owner) in hooks.entries.toList()) {
            try {
                if (hook.inCombat(player)) return true
            } catch (e: Exception) {
                if (warned.put(hook, true) == null) plugin.log.warn("$owner's combat check failed: $e")
            }
        }
        return false
    }

    /** Whether xTeleport's own tag on [player] is still running, with tags lasting [seconds]. */
    private fun tagged(player: PlayerRef, seconds: Int): Boolean {
        if (seconds <= 0) return false
        val until = tagged[player] ?: return false
        if (until > plugin.now()) return true
        tagged.remove(player)
        return false
    }

    /** Whether the own tag is wanted now: on in the config, and no combat plugin to ask instead. */
    public fun ownTagWanted(): Boolean {
        val config = plugin.config
        return config[XTeleportConfig.combat.enabled] && config[XTeleportConfig.combat.ownTag] > 0 && plugin.server.combatPlugins().isEmpty()
    }

    /** [hurt] was hurt by [by]: both are in combat for `combat.own-tag` seconds from now. */
    public fun hit(hurt: PlayerRef, by: PlayerRef) {
        if (hurt == by) return
        val until = plugin.now() + plugin.config[XTeleportConfig.combat.ownTag] * 1000L
        tagged[hurt] = until
        tagged[by] = until
    }

    /** Forgets [player]'s own tag, as they leave. */
    public fun forget(player: PlayerRef) {
        tagged.remove(player)
    }

    /** Forgets every own tag, as the listener stops. */
    public fun clearTags() {
        tagged.clear()
    }

    public fun register(owner: String, hook: CombatHook) {
        hooks[hook] = owner
    }

    public fun unregisterAll(owner: String) {
        for ((hook, of) in hooks.entries.toList()) if (of == owner) hooks.remove(hook)
    }

    public companion object {
        public const val BYPASS: String = "xteleport.combat.bypass"
    }
}
