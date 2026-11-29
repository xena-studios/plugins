import org.gradle.api.provider.Property

/** What the `xena.minestom-library` convention needs to know about a plugin. */
abstract class XenaMinestomLibraryExtension {
    /**
     * The plugin's id: `xutilities`. Its core moves to `co.xenastudios.<id>.core`, and R8's
     * renamed classes to the package `<id>`.
     */
    abstract val id: Property<String>

    /**
     * The entry class a server's program starts the plugin with, by its static `start()`:
     * `co.xenastudios.xutilities.minestom.XUtilitiesMinestom`. It keeps its name and public members.
     */
    abstract val entry: Property<String>
}
