package co.xenastudios.xsample.fabric

import co.xenastudios.core.api.toPlayerRef
import co.xenastudios.core.common.menu.FlowKit
import co.xenastudios.core.common.menu.PickedPlayer
import co.xenastudios.core.common.menu.PlayerDirectory
import co.xenastudios.core.sample.SampleMenus
import co.xenastudios.core.fabric.MinecraftRenderer
import co.xenastudios.core.fabric.player
import co.xenastudios.core.common.admin.AdminText
import co.xenastudios.core.common.i18n.Translations
import co.xenastudios.core.fabric.FabricPlatform
import co.xenastudios.core.sample.SampleConfig
import co.xenastudios.core.sample.SampleMessages
import co.xenastudios.core.sample.SamplePermissions
import co.xenastudios.core.sample.XSample
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents

/**
 * xSample as a Fabric mod: the core's sample plugin on platform-fabric, never released. CI boots
 * it on a real server at the oldest and newest Minecraft lines (scripts/boot-fabric.sh): it
 * loads, its commands run from the console, `debug` writes its report, and the server stops
 * cleanly.
 *
 * Everything a real plugin's Fabric entry will do, in the same order: make the platform while
 * mods load, join the family (its folder, board and player cache), declare permissions and
 * commands (Minecraft registers commands when it builds its dispatcher, before the server
 * starts), turn modules on, and turn everything off as the server stops.
 */
public object XSampleMod : ModInitializer {
    override fun onInitialize() {
        val platform = FabricPlatform("xsample", "xSample")
        val family = platform.family
        // English from the code, read for each source's language: the plugin's lang/ files and
        // the family's look come with the plugins' own Fabric entry, which loads them from disk.
        val translations = Translations.of(SampleMessages.catalog, emptyMap())
        val sample = XSample(
            platform, platform.players,
            lookup = family.players.asLookup(),
            registrar = platform.commands,
            about = platform::about,
            adminText = AdminText.of(translations, platform::locale),
            // The chat format, through Fabric API's message events.
            chat = { platform.chat() },
            // The gift menu's pieces, made the first time /xsample gift opens: none at startup.
            menus = {
                val text = SampleMenus.text(translations, { family.players.clientLocale(it) }) { ref, line -> platform.server?.player(ref)?.sendSystemMessage(MinecraftRenderer.draw(line)) }
                val online = { platform.server?.playerList?.players.orEmpty().map { PickedPlayer(it.uuid.toPlayerRef(), it.scoreboardName) } }
                SampleMenus(FlowKit(platform.menus, platform.scheduler, text, log = platform.log), PlayerDirectory.of(online, family.players))
            },
            allowed = { ref, node -> platform.server?.player(ref)?.let { platform.permissions.has(it, node) } == true },
        )
        platform.permissions.sync(SamplePermissions.permissions + sample.admin.permissions.permissions)
        sample.enable()
        // The update checker, as every plugin has it (xSample isn't on Modrinth, so it finds
        // nothing). bStats has no Fabric platform, so there's no metrics call here.
        platform.checkUpdates("xsample", sample.admin.updates, SampleConfig.updates.settings(SampleConfig.defaults)) { translations }
        ServerLifecycleEvents.SERVER_STOPPING.register { _ -> sample.disable() }
        // The world hooks' mixins on this Minecraft line, once the server runs (WorldCheck).
        ServerLifecycleEvents.SERVER_STARTED.register { server -> WorldCheck.run(platform, server) }
        platform.log.info("Enabled on ${platform.name} (Kotlin ${KotlinVersion.CURRENT})")
    }
}
