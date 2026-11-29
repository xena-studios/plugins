import org.gradle.api.provider.Property

/** What the `xena.hytale-plugin` convention needs to know about a plugin. */
abstract class XenaHytalePluginExtension {
    /**
     * The plugin's id, its `manifest.json` `Name` in lower case: `xutilities`. Its core moves to
     * `co.xenastudios.<id>.core`, the libraries it carries to `co.xenastudios.<id>.libs`, and R8's
     * renamed classes to the package `<id>`.
     */
    abstract val id: Property<String>
}
