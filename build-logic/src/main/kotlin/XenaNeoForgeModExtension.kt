import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

/** What the `xena.neoforge-mod` convention needs to know about a mod. */
abstract class XenaNeoForgeModExtension {
    /**
     * The plugin's id, as in `neoforge.mods.toml`: `xutilities`. Its core moves to
     * `co.xenastudios.<id>.core`, and R8's renamed classes to the package `<id>`.
     */
    abstract val id: Property<String>

    /**
     * Whether the mod uses the core's world hooks (`NeoForgePlatform.world`): its jar then carries
     * their mixins and their config, as `<id>-world.mixins.json` in the mod's own package, which
     * its `neoforge.mods.toml` lists in a `[[mixins]]` table. On Forge 1.20.1 the jar also gets
     * their refmap, `<id>-world.refmap.json`, and the config in its manifest's `MixinConfigs`
     * (decisions/2026-11-28-world-hooks-on-forge-1-20-1.md). Off, the jar has none of them, and
     * R8 drops the hooks.
     */
    abstract val worldHooks: Property<Boolean>

    /**
     * The mod's own mixin configs (not the world hooks', which [worldHooks] adds), for Forge
     * 1.20.1, which reads a mod's configs from its manifest's `MixinConfigs`: NeoForge reads the
     * `[[mixins]]` tables of `neoforge.mods.toml` instead. A mixin of the mod's own package needs no
     * relocation, so ModDevGradle's own `mixin { add(...) }` gives it its refmap.
     */
    abstract val mixinConfigs: ListProperty<String>
}
