package co.xenastudios.xutilities.hytale

import co.xenastudios.core.api.Location
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.command.OnlinePlayers
import co.xenastudios.core.common.config.Sound
import co.xenastudios.core.common.i18n.LanguageSource
import co.xenastudios.core.common.i18n.Translations
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.testing.FakeCommandSource
import co.xenastudios.core.testing.FakePlatform
import co.xenastudios.xutilities.Column
import co.xenastudios.xutilities.Features
import co.xenastudios.xutilities.GameMode
import co.xenastudios.xutilities.Loaded
import co.xenastudios.xutilities.MoveListener
import co.xenastudios.xutilities.Server
import co.xenastudios.xutilities.Station
import co.xenastudios.xutilities.XUtilitiesMessages
import co.xenastudios.xutilities.XUtilitiesPlugin
import co.xenastudios.xutilities.config.XUtilitiesConfig
import com.hypixel.hytale.server.core.io.PacketHandler
import kotlin.math.PI
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * xUtilities with Hytale's features ([HytaleXServer.FEATURES]), on the fake platform: what a
 * player on Hytale can and can't run, since no client can join a server in CI. What the adapter
 * does to Hytale's components is left to a person with the game.
 */
class HytaleXServerTest {

    private val platform = FakePlatform()
    private val admin = FakeCommandSource.player("Admin").apply { everything = true }
    private val console = FakeCommandSource.console()
    private val server = Recording(admin)
    private val loaded = Loaded(XUtilitiesConfig.defaults, Translations.of(XUtilitiesMessages.catalog, emptyMap()))
    private val plugin = XUtilitiesPlugin(platform, server, server, files = { loaded }, languages = server, family = co.xenastudios.core.testing.FakeFamily().family()).also { plugin ->
        platform.scheduler.spawn(admin.player!!.uuid, Location(WORLD, 0.5, 64.0, 0.5))
        platform.scheduler.runAs(Where.Global) { plugin.start(loaded) }
    }

    @AfterTest
    fun stop() {
        platform.scheduler.runAs(Where.Global) { plugin.stop() }
    }

    private fun run(line: String, source: FakeCommandSource = admin): String? {
        val result = plugin.dispatcher.dispatch(source, line)
        plugin.texts.feedback.message(result, source)?.let(source::reply)
        platform.scheduler.tick()
        return source.replies.lastOrNull()
    }

    @Test
    fun whatHytaleHasntSaysSo() {
        assertEquals("» /feed isn't on this server: it has no hunger.", run("feed"))
        assertEquals("» /enderchest isn't on this server: it has no Ender Chests.", run("ec Admin"))
        assertEquals("» /survival isn't on this server: it has no survival mode: Hytale plays in Adventure mode, /adventure.", run("gms"))
        assertEquals("» /spectator isn't on this server: it has no spectator mode.", run("spectator"))
        assertEquals("» /anvil isn't on this server: it has no anvil menu.", run("anvil"))
        assertEquals("» /trash isn't on this server: it has no chest menus.", run("trash"))
        assertEquals(emptyList(), server.calls)
    }

    @Test
    fun whatCarriesOverReachesTheAdapter() {
        assertEquals(listOf("creative", "adventure"), plugin.dispatcher.suggest(admin, "gamemode "))
        run("gmc")
        run("adventure")
        run("fly")
        run("speed 5")
        run("heal")
        run("repair all")
        run("clear")
        run("setrotation 90 -10")
        run("ping")
        run("top")
        assertEquals(
            listOf("mode CREATIVE", "mode ADVENTURE", "flight", "speed walk 0.5", "heal", "repair all", "clear armor=true", "rotate 90.0 -10.0", "ping", "column"),
            server.calls,
        )
        assertEquals("» Your ping is 7ms.", run("ping").also { server.calls.clear() })
        // The console names a player, as everywhere.
        assertEquals("» No player called Nobody is online.", run("heal Nobody", console))
    }

    @Test
    fun conversions() {
        // Minecraft's walking 0.2 and flying 0.1 are Hytale's defaults; /speed 10 is five and ten times them.
        assertEquals(1f, HytaleXServer.times(0.2f, flying = false))
        assertEquals(1f, HytaleXServer.times(0.1f, flying = true))
        assertEquals(5f, HytaleXServer.times(1f, flying = false))
        // Degrees to radians, in Hytale's order: pitch, yaw, roll.
        val turn = HytaleXServer.rotation(yaw = 90f, pitch = -45f)
        assertEquals((PI / 2).toFloat(), turn.yaw(), 1e-6f)
        assertEquals((-PI / 4).toFloat(), turn.pitch(), 1e-6f)
        assertEquals(0f, turn.roll())
        // Ping: nothing measured yet is 0, as on the other platforms.
        assertEquals(0, HytaleXServer.millis(Double.NaN))
        assertEquals(0, HytaleXServer.millis(0.0))
        assertEquals(42, HytaleXServer.millis(PacketHandler.PingInfo.TIME_UNIT.convert(42, java.util.concurrent.TimeUnit.MILLISECONDS).toDouble()))
    }

    /** One player, and every call xUtilities makes to the adapter, in order. */
    private class Recording(private val only: FakeCommandSource) : Server, OnlinePlayers, LanguageSource {
        override val features: Features get() = HytaleXServer.FEATURES
        val calls = mutableListOf<String>()
        private val ref: PlayerRef get() = only.player!!

        override fun find(name: String, viewer: CommandSource): PlayerRef? = ref.takeIf { name.equals(only.name, ignoreCase = true) }
        override fun names(viewer: CommandSource): List<String> = listOf(only.name)
        override fun clientLocale(player: PlayerRef): String? = null

        override fun isOnline(player: PlayerRef): Boolean = player == ref
        override fun name(player: PlayerRef): String? = only.name.takeIf { player == ref }
        override fun send(player: PlayerRef, message: Component) {}
        override fun location(player: PlayerRef): Location = Location(WORLD, 0.5, 64.0, 0.5)
        override fun isLoaded(world: WorldRef): Boolean = world == WORLD
        override fun setGameMode(player: PlayerRef, mode: GameMode) { calls += "mode $mode" }
        override fun toggleFlight(player: PlayerRef): Boolean = true.also { calls += "flight" }
        override fun isFlying(player: PlayerRef): Boolean = false
        override fun setSpeed(player: PlayerRef, flying: Boolean, speed: Float) { calls += "speed ${if (flying) "fly" else "walk"} $speed" }
        override fun setRotation(player: PlayerRef, yaw: Float, pitch: Float) { calls += "rotate $yaw $pitch" }
        override fun ping(player: PlayerRef): Int = 7.also { calls += "ping" }
        override fun online(): List<PlayerRef> = listOf(ref)
        override fun hasPermission(player: PlayerRef, node: String): Boolean = only.hasPermission(node)
        override fun look(player: PlayerRef): Long = co.xenastudios.core.common.family.Afk.look(0f, 0f)
        override fun kick(player: PlayerRef, reason: Component) { calls += "kick" }
        override fun heal(player: PlayerRef, hunger: Boolean, fire: Boolean, harmfulEffects: Boolean): Boolean = true.also { calls += "heal" }
        override fun feed(player: PlayerRef) { calls += "feed" }
        override fun repair(player: PlayerRef, all: Boolean): Int = 1.also { calls += if (all) "repair all" else "repair" }
        override fun clear(player: PlayerRef, armor: Boolean) { calls += "clear armor=$armor" }
        override fun openEnderChest(viewer: PlayerRef, owner: PlayerRef): Boolean = true.also { calls += "enderchest" }
        override fun openStation(player: PlayerRef, station: Station) { calls += "station $station" }
        override fun openTrash(player: PlayerRef, title: Component) { calls += "trash" }
        override fun playSound(player: PlayerRef, sound: Sound) {}
        override fun knowsSound(sound: Sound): Boolean? = null
        override fun column(player: PlayerRef): Column? = null.also { calls += "column" }
        override fun teleport(player: PlayerRef, to: Location, done: (Boolean) -> Unit) { calls += "teleport"; done(true) }
        override fun watch(listener: MoveListener): AutoCloseable = AutoCloseable {}
    }

    private companion object {
        val WORLD = WorldRef.of("default")
    }
}
