package co.xenastudios.core.neoforge

import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(kotlin.io.path.ExperimentalPathApi::class)
class NeoForgeLibrariesTest {
    private val root: Path = Files.createTempDirectory("xena-fallback")

    @AfterTest
    fun cleanUp() = root.deleteRecursively()

    private fun folder(name: String, vararg resources: String): Path {
        val dir = root.resolve(name)
        for (resource in resources) dir.resolve(resource).also { it.parent.createDirectories() }.writeText(name)
        return dir
    }

    // What FML's loader (1.21.9 on) fell back to before: Mixin's jar among others, whose classes'
    // bytes Mixin reads as resources through the game's loader (xVanish on NeoForge 1.21.11).
    @Test
    fun `the replaced fallback's resources stay visible`() {
        val mixin = "org/spongepowered/asm/mixin/injection/callback/CallbackInfo.class"
        val previous = URLClassLoader(arrayOf(folder("previous", mixin, "META-INF/services/x.Service").toUri().toURL()), null)
        val game = URLClassLoader(arrayOf(), null)
        val fallback = NeoForgeLibraries.FallbackLoader(game, previous)
        fallback.accept(folder("library", "org/snakeyaml/Yaml.class", "META-INF/services/x.Service").toUri().toURL())

        assertNotNull(fallback.getResource(mixin), "a resource only the replaced fallback has")
        assertNotNull(fallback.getResource("org/snakeyaml/Yaml.class"), "a downloaded library's own")
        assertNull(fallback.getResource("nobody/has/This.class"))
        // The library's own copy first, then the replaced fallback's.
        assertEquals("library", fallback.getResource("META-INF/services/x.Service")!!.readText())
        assertEquals(
            listOf("library", "previous"),
            fallback.getResources("META-INF/services/x.Service").toList().map { it.readText() },
        )
    }
}
