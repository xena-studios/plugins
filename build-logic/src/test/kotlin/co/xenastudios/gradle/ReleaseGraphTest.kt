package co.xenastudios.gradle

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * The Release workflow builds every plugin's releaseAssemble in one Gradle run. A task that
 * declares a folder it destroys (a `Delete`, or `destroyables`) anywhere in the release plugins
 * can deadlock that run ("Unable to make progress running work"), depending on the order the
 * projects are named in: see [MavenBundleClean]. A dry run only catches it for an unlucky order.
 */
class ReleaseGraphTest {
    @Test
    fun `the release plugins declare no destroyer tasks`() {
        val scripts = File("src/main/kotlin").listFiles { f -> f.name.startsWith("xena.release") && f.name.endsWith(".gradle.kts") }!!.toList()
        assertTrue(scripts.size >= 2, "expected xena.release.gradle.kts and xena.release-api.gradle.kts, found $scripts")
        val destroyer = Regex("""<Delete>|\bDelete::class|\bdestroyables\b""")
        val found = scripts.flatMap { script ->
            script.readLines().withIndex()
                .filter { (_, line) -> !line.trimStart().startsWith("//") && destroyer.containsMatchIn(line) }
                .map { (i, line) -> "${script.name}:${i + 1}: ${line.trim()}" }
        }
        assertEquals(emptyList<String>(), found, "use a plain task that deletes in its action, like MavenBundleClean")
    }
}
