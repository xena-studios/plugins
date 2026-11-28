package co.xenastudios.xvanish.neoforge

import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer

/**
 * Where xVanish's mixins ([co.xenastudios.xvanish.neoforge.mixin.PlayerListMixin]) hand over to
 * its server: a player being placed, and a system message about to be broadcast. Nothing happens
 * until the server is there.
 */
internal object VanishHooks {
    @Volatile
    var server: NeoForgeVanishServer? = null

    @JvmStatic
    fun placing(player: ServerPlayer) {
        server?.placing(player)
    }

    @JvmStatic
    fun allow(message: Component): Boolean = server?.allowMessage(message) ?: true
}
