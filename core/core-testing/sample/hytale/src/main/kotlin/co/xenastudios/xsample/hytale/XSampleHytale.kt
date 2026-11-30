package co.xenastudios.xsample.hytale

import co.xenastudios.core.common.admin.AdminText
import co.xenastudios.core.common.i18n.Translations
import co.xenastudios.core.hytale.HytaleBootstrap
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.ServerStoppingEvent
import co.xenastudios.core.sample.SampleMessages
import co.xenastudios.core.sample.SamplePermissions
import co.xenastudios.core.sample.XSample
import com.hypixel.hytale.server.core.plugin.JavaPluginInit

/**
 * xSample as a Hytale plugin: the core's sample plugin on platform-hytale, never released. CI
 * boots it on Hytale's server (scripts/boot-hytale.sh): it loads, its commands run from the
 * console, `debug` writes its report, and the server stops cleanly.
 *
 * Everything a real plugin's Hytale entry does, in the same order, as Hytale sets it up: make the
 * platform, join the family (its folder, board and player cache), declare permissions and
 * commands, turn modules on, and turn everything off as the server stops.
 */
public class XSampleHytale(init: JavaPluginInit) : HytaleBootstrap(init) {
    override fun setup() {
        val platform = HytalePlatform(this, "xSample", "1.0.0")
        val family = platform.family
        // English from the code, read for each source's language.
        val translations = Translations.of(SampleMessages.catalog, emptyMap())
        val sample = XSample(
            platform, platform.players,
            lookup = family.players.asLookup(),
            registrar = platform.commands,
            about = platform::about,
            adminText = AdminText.of(translations, platform::locale),
        )
        platform.permissions.sync(SamplePermissions.permissions + sample.admin.permissions.permissions)
        sample.enable()
        // bStats, carried relocated in the jar, only when -Dxsample.bstats names an id: boot-hytale.sh
        // does, with bstats.txt seeded off, so it starts and nothing is sent.
        Integer.getInteger("xsample.bstats")?.let(platform::metrics)
        platform.events.subscribe(ServerStoppingEvent.TYPE) { sample.disable() }
        platform.log.info("Enabled on ${platform.name} (Kotlin ${KotlinVersion.CURRENT})")
    }
}
