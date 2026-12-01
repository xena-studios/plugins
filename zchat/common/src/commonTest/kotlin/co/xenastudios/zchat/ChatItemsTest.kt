package co.xenastudios.zchat

import co.xenastudios.core.api.Location
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.config.Config
import co.xenastudios.core.common.config.Configs
import co.xenastudios.core.common.i18n.Translations
import co.xenastudios.core.common.menu.MenuStack
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.ClickEvent
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.ItemHover
import co.xenastudios.core.testing.FakeChat
import co.xenastudios.core.testing.FakeCommandSource
import co.xenastudios.core.testing.FakeMenus
import co.xenastudios.core.testing.FakePlatform
import co.xenastudios.core.testing.TestYaml
import co.xenastudios.zchat.api.MessageKind
import co.xenastudios.zchat.api.event.AdvertisingEvent
import co.xenastudios.zchat.api.event.ChatItemEvent
import co.xenastudios.zchat.api.event.ChatItemKind
import co.xenastudios.zchat.config.ZChatConfig
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** [item], [inv] and [ender] in chat (#407), and the caps and advertising checks (#408), on the fake platform. */
class ChatItemsTest {
    private val platform = FakePlatform()
    private val server = FakeServer()
    private var chat = FakeChat(platform.log)
    private val joined = LinkedHashMap<PlayerRef, String>()
    private val bridges = ChatBridges { FakeChat(platform.log).also { fresh -> chat = fresh; joined.forEach { (ref, name) -> fresh.join(ref, name) } } }
    private var configText: String? = null

    private val everyone = arrayOf("zchat.command.msg", "zchat.command.reply", "zchat.chat-items.item", "zchat.chat-items.inventory", "zchat.chat-items.enderchest")
    private val admin = FakeCommandSource.player("Admin").apply { everything = true }
    private val steve = FakeCommandSource.player("Steve", *everyone)
    private val alex = FakeCommandSource.player("Alex", *everyone)
    private val console = FakeCommandSource.console()
    private val adminPlayer = server.add(admin)
    private val stevePlayer = server.add(steve)
    private val alexPlayer = server.add(alex)

    private fun config(): Config = configText?.let { (Configs.load(ZChatConfig, it, TestYaml) as Outcome.Ok).value.config } ?: ZChatConfig.defaults
    private fun loaded() = Loaded(config(), Translations.of(ZChatMessages.catalog, emptyMap()))

    private val files = object : Files {
        override fun load(): Loaded = loaded()
        override fun editWords(word: String, add: Boolean): Outcome<Boolean, String> = Outcome.Ok(false)
    }

    private val plugin = ZChatPlugin(platform, server, files, server, bridges).also { plugin ->
        platform.scheduler.runAs(Where.Global) { plugin.start(loaded()) }
        for (player in server.players.values) {
            platform.scheduler.spawn(player.ref.uuid, Location(WorldRef.of("world"), 0.0, 64.0, 0.0))
            joined[player.ref] = player.source.name
            chat.join(player.ref, player.source.name)
            plugin.joined(player.ref, player.source.name)
        }
    }

    @AfterTest
    fun stop() {
        platform.scheduler.runAs(Where.Global) { plugin.stop() }
    }

    private fun run(source: FakeCommandSource, line: String) {
        val result = platform.scheduler.runAs(Where.Global) { plugin.dispatcher.dispatch(source, line) }
        plugin.texts.feedback.message(result, source)?.let(source::reply)
        platform.scheduler.tick()
    }

    private fun say(player: FakeServer.Player, text: String): FakeChat.Said = chat.say(player.ref, text).also { platform.scheduler.tick() }

    private fun reload(text: String) {
        configText = text
        run(console, "zchat reload")
    }

    private fun find(component: Component, test: (Component) -> Boolean): Component? =
        if (test(component)) component else component.children.firstNotNullOfOrNull { find(it, test) }

    private val sword = HeldItem("minecraft:diamond_sword", "Diamond Sword", 1, null, "native-sword")

    @Test
    fun itemShowsTheHeldItemsNameWithItsHover() {
        stevePlayer.held = sword
        val said = say(stevePlayer, "look at my [item]!")
        assertEquals("Steve: look at my [Diamond Sword]!", said.seenBy(alexPlayer.ref))
        val hovered = assertNotNull(find(said.lines.getValue(alexPlayer.ref)) { it.style.item != null })
        val hover: ItemHover = hovered.style.item!!
        assertEquals("minecraft:diamond_sword", hover.id)
        assertEquals("native-sword", hover.native)
        assertEquals("Diamond Sword", hover.fallback?.plain())
        // [i] too, in any case, and how many.
        platform.scheduler.advance(11.seconds)
        stevePlayer.held = HeldItem("minecraft:stick", "", 5, null, null)
        assertEquals("Steve: [Stick x5]", say(stevePlayer, "[I]").seenBy(alexPlayer.ref))
    }

    @Test
    fun anEmptyHandOrNoPermissionLeavesTheTag() {
        assertEquals("Steve: [item]", say(stevePlayer, "[item]").seenBy(alexPlayer.ref))
        steve.permissions -= "zchat.chat-items.item"
        stevePlayer.held = sword
        platform.scheduler.advance(11.seconds)
        assertEquals("Steve: my [item]", say(stevePlayer, "my [item]").seenBy(alexPlayer.ref))
    }

    @Test
    fun aRenamedItemsNameGoesThroughTheFilter() {
        stevePlayer.held = HeldItem("minecraft:diamond_sword", "Diamond Sword", 1, Component.text("my badword1 blade"), null)
        assertEquals("Steve: [my ******** blade]", say(stevePlayer, "[item]").seenBy(alexPlayer.ref))
        platform.scheduler.advance(11.seconds)
        stevePlayer.held = HeldItem("minecraft:diamond_sword", "Diamond Sword", 1, Component.text("join play.other.net"), null)
        assertEquals("Steve: see [join **************]", say(stevePlayer, "see [item]").seenBy(alexPlayer.ref))
        // Blocked by the filter: the item's own type name instead.
        reload("filter:\n  mode: block\n")
        platform.scheduler.advance(11.seconds)
        stevePlayer.held = HeldItem("minecraft:diamond_sword", "Diamond Sword", 1, Component.text("badword1"), null)
        assertEquals("Steve: and now [Diamond Sword]", say(stevePlayer, "and now [item]").seenBy(alexPlayer.ref))
    }

    @Test
    fun theCooldownLeavesTagsAsTextAndSaysWhy() {
        stevePlayer.held = sword
        say(stevePlayer, "[item]")
        platform.scheduler.advance(4.seconds)
        assertEquals("Steve: [item] again", say(stevePlayer, "[item] again").seenBy(alexPlayer.ref))
        assertTrue(stevePlayer.lines.any { "before showing items again" in it }, stevePlayer.lines.toString())
        // Admins skip it.
        adminPlayer.held = sword
        say(adminPlayer, "[item]")
        assertEquals("[Admin] Admin » and [Diamond Sword]", say(adminPlayer, "and [item]").seenBy(alexPlayer.ref))
    }

    @Test
    fun invLinksToAReadOnlyViewOfTheInventoryAsItWas() {
        stevePlayer.inventory[0] = MenuStack("minecraft:stone", 32, FakeMenus.FakeStack("minecraft:stone", 32))
        stevePlayer.inventory[9] = MenuStack("minecraft:dirt", 1, FakeMenus.FakeStack("minecraft:dirt", 1))
        stevePlayer.inventory[39] = MenuStack("minecraft:diamond_helmet", 1, FakeMenus.FakeStack("minecraft:diamond_helmet", 1, data = "helmet-data"))
        val said = say(stevePlayer, "my stuff: [inv]")
        assertEquals("Steve: my stuff: [Steve's inventory]", said.seenBy(alexPlayer.ref))
        val link = assertNotNull(find(said.lines.getValue(alexPlayer.ref)) { it.style.click != null }).style.click!!
        assertEquals(ClickEvent.Action.RUN_COMMAND, link.action)
        assertTrue(link.value.startsWith("/zchat view "), link.value)
        // Changed after: the view is what it was.
        stevePlayer.inventory.clear()
        run(alex, link.value.removePrefix("/"))
        val menus = server.fakeMenus!!
        assertEquals("Steve's inventory", menus.title(alexPlayer.ref))
        val icons = menus.icons(alexPlayer.ref)
        assertEquals(45, icons.size)
        assertEquals("minecraft:dirt", icons[0]?.item)
        assertEquals("minecraft:stone", icons[27]?.item)
        assertEquals(32, icons[27]?.amount)
        assertEquals("helmet-data", icons[36]?.data)
        // Clicks take nothing: the menu refuses them all.
        menus.click(alexPlayer.ref, 27)
        assertEquals("minecraft:stone", menus.icon(alexPlayer.ref, 27)?.item)
        // Gone after chat-items.seconds.
        platform.scheduler.advance(301.seconds)
        menus.close(alexPlayer.ref)
        run(alex, link.value.removePrefix("/"))
        assertNull(menus.title(alexPlayer.ref))
        assertTrue(alexPlayer.lines.any { "That view has closed" in it }, alexPlayer.lines.toString())
    }

    @Test
    fun enderShowsTheEnderChest() {
        stevePlayer.ender[26] = MenuStack("minecraft:emerald", 3, FakeMenus.FakeStack("minecraft:emerald", 3))
        val said = say(stevePlayer, "[ender]")
        assertEquals("Steve: [Steve's ender chest]", said.seenBy(alexPlayer.ref))
        val link = find(said.lines.getValue(alexPlayer.ref)) { it.style.click != null }!!.style.click!!
        run(alex, link.value.removePrefix("/"))
        assertEquals("Steve's ender chest", server.fakeMenus!!.title(alexPlayer.ref))
        assertEquals("minecraft:emerald", server.fakeMenus!!.icons(alexPlayer.ref)[26]?.item)
    }

    @Test
    fun withoutMenusInvStaysText() {
        server.fakeMenus = null
        assertEquals("Steve: [inv]", say(stevePlayer, "[inv]").seenBy(alexPlayer.ref))
    }

    @Test
    fun aPluginCanStopATag() {
        plugin.bus.subscribe(ChatItemEvent.TYPE) { if (it.kind == ChatItemKind.ITEM) it.isCancelled = true }
        stevePlayer.held = sword
        assertEquals("Steve: [item]", say(stevePlayer, "[item]").seenBy(alexPlayer.ref))
    }

    @Test
    fun offLeavesEveryTag() {
        reload("chat-items:\n  enabled: false\n")
        stevePlayer.held = sword
        assertEquals("Steve: [item] [inv]", say(stevePlayer, "[item] [inv]").seenBy(alexPlayer.ref))
    }

    // #408

    @Test
    fun capsAreLoweredOrBlocked() {
        assertEquals("Steve: hello everyone how are you", say(stevePlayer, "HELLO EVERYONE HOW ARE YOU").seenBy(alexPlayer.ref))
        platform.scheduler.advance(5.seconds)
        // Short ones and mostly-lower ones pass.
        assertEquals("Steve: GG WP", say(stevePlayer, "GG WP").seenBy(alexPlayer.ref))
        platform.scheduler.advance(5.seconds)
        assertEquals("Steve: I saw NASA today", say(stevePlayer, "I saw NASA today").seenBy(alexPlayer.ref))
        reload("filter:\n  caps:\n    action: block\n")
        platform.scheduler.advance(5.seconds)
        assertTrue(say(stevePlayer, "STOP SHOUTING AT ME").cancelled)
        assertTrue(stevePlayer.lines.any { "don't write in capitals" in it })
        // The bypass.
        platform.scheduler.advance(5.seconds)
        steve.permissions += ZChatPermissions.BYPASS_CAPS
        assertEquals("Steve: I CAN SHOUT NOW", say(stevePlayer, "I CAN SHOUT NOW").seenBy(alexPlayer.ref))
    }

    @Test
    fun advertisingIsCensoredAndStaffAreAlerted() {
        assertEquals("Steve: join ****************!", say(stevePlayer, "join play.hypixel.net!").seenBy(alexPlayer.ref))
        assertTrue(adminPlayer.lines.any { "Steve tried to advertise play.hypixel.net" in it }, adminPlayer.lines.toString())
        assertTrue(plugin.compiled.config[ZChatConfig.filter.advertising.alert])
        assertTrue(server.console.any { "Steve tried to advertise" in it.plain() })
        assertTrue(alexPlayer.lines.none { "tried to advertise" in it })
        // The server's own address passes.
        platform.scheduler.advance(5.seconds)
        assertEquals("Steve: come to play.example.net", say(stevePlayer, "come to play.example.net").seenBy(alexPlayer.ref))
        reload("filter:\n  advertising:\n    action: block\n")
        platform.scheduler.advance(5.seconds)
        assertTrue(say(stevePlayer, "1.2.3.4:25565 is fun").cancelled)
        assertTrue(stevePlayer.lines.any { "no advertising" in it })
    }

    @Test
    fun aPluginCanLetAnAddressThrough() {
        plugin.bus.subscribe(AdvertisingEvent.TYPE) { if ("partner.net" in it.addresses) it.isCancelled = true }
        assertEquals("Steve: try partner.net", say(stevePlayer, "try partner.net").seenBy(alexPlayer.ref))
        assertTrue(adminPlayer.lines.none { "tried to advertise" in it })
    }

    @Test
    fun privateMessagesAreCheckedToo() {
        run(steve, "msg Alex ALL CAPS MESSAGE HERE")
        assertTrue(alexPlayer.lines.any { "all caps message here" in it }, alexPlayer.lines.toString())
        run(steve, "msg Alex come to mc dot other dot net")
        assertTrue(alexPlayer.lines.none { "other" in it }, alexPlayer.lines.toString())
    }

    @Test
    fun filterTestShowsEveryCheck() {
        run(admin, "filter test JOIN PLAY.OTHER.NET NOW")
        val lines = adminPlayer.lines
        assertTrue(lines.any { "join ************** now" in it }, lines.toString())
        assertTrue(lines.any { "Caught by: caps, advertising" in it }, lines.toString())
    }

    @Test
    fun theScreenSaysWhichCheckStoppedIt() {
        reload("filter:\n  caps:\n    action: block\n")
        val screen = platform.scheduler.runAs(Where.Global) { plugin.screen(stevePlayer.ref, "WHY IS THIS SO LOUD", MessageKind.CHAT) }
        assertTrue(screen.blocked)
        assertEquals(ZChatMessages.capsBlocked, screen.reason)
    }
}
