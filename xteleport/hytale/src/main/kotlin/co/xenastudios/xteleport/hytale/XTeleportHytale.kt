package co.xenastudios.xteleport.hytale

import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.hytale.HytaleBootstrap
import co.xenastudios.core.hytale.HytaleFamily
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.ServerStoppingEvent
import co.xenastudios.core.jvm.admin.MclogsPaste
import co.xenastudios.core.jvm.db.Drivers
import co.xenastudios.xteleport.JvmDatabase
import co.xenastudios.xteleport.JvmFiles
import co.xenastudios.xteleport.XTeleportPlugin
import com.hypixel.hytale.server.core.event.events.player.PlayerSetupConnectEvent
import com.hypixel.hytale.server.core.plugin.JavaPluginInit
import java.util.concurrent.TimeUnit

/**
 * xTeleport as a Hytale plugin (experimental, not yet tried in-game): the shared plugin on
 * platform-hytale, which Hytale makes from `manifest.json`'s `Main` and sets up. `config.yml` (in
 * `mods/XenaStudios_xTeleport/`) is read here, so the commands are there once Hytale starts; the
 * database is opened (its driver downloaded the first time: Hytale ships none) off the setup
 * thread. The damage and respawn systems ([HytaleTeleportServer]) are registered here, as Hytale
 * takes systems only while a plugin sets up.
 */
public class XTeleportHytale(init: JavaPluginInit) : HytaleBootstrap(init) {
    override fun setup() {
        val platform = HytalePlatform(this, XTeleportPlugin.NAME, XTeleportPlugin.VERSION)
        val family = platform.family
        val folder = platform.storage.root
        val files = JvmFiles(folder, family.family, platform.shipped(JvmFiles.LANGUAGES), platform.log)
        val server = HytaleTeleportServer(platform)
        entityStoreRegistry.registerSystem(server.damageSystem)
        entityStoreRegistry.registerSystem(server.respawnSystem)
        // A first join: the family's cache has never seen them as their connection is set up.
        eventRegistry.register(PlayerSetupConnectEvent::class.java) { event -> server.connecting(event.uuid.toPlayerRef()) }
        val xteleport = XTeleportPlugin(
            platform, server, files, family.players, platform.players, family.players,
            registrar = platform.commands,
            permissionRegistrar = platform.permissions,
            about = platform::about,
            paste = if (System.getProperty("xena.debug.paste") == "false") null else MclogsPaste(),
            version = platform.version,
        )
        platform.commands.feedback = xteleport.texts.feedback

        val config = files.config()
        xteleport.start(config)
        val where = JvmDatabase.where(config.config, family.family, folder, platform.modsFolder.resolve(HytaleFamily.FOLDER))
        val drivers = Drivers(XTeleportHytale::class.java.classLoader, platform.drivers())
        platform.scheduler.run(Where.Async) {
            xteleport.open(JvmDatabase.open(where, drivers, xteleport.log))
            val loaded = files.translations(config.config, config.problems)
            platform.scheduler.run(Where.Global) { xteleport.apply(loaded) }
        }
        // No update checker on Hytale yet (platform-hytale).
        platform.events.subscribe(ServerStoppingEvent.TYPE) {
            try {
                xteleport.stop().get(15, TimeUnit.SECONDS)
            } catch (e: Exception) {
                platform.log.warn("Stopping, xTeleport's database didn't finish saving in time: $e")
            }
        }
        // bStats: bstats.org/plugin/hytale/xTeleport/35777.
        platform.metrics(35777)
        platform.log.info("xTeleport ${xteleport.version} on ${platform.name}")
    }
}
