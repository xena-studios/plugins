package co.xenastudios.zchat

import co.xenastudios.zchat.filter.Advertising
import co.xenastudios.zchat.filter.Caps
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdvertisingTest {
    private val ads = Advertising(listOf("example.net", "5.6.7.8"))

    private fun hosts(message: String) = ads.find(message).map { it.host }

    @Test
    fun addressesAndTheirDodgesAreFound() {
        assertEquals(listOf("play.hypixel.net"), hosts("join play.hypixel.net now"))
        assertEquals(listOf("mc.other.gg"), hosts("MC.Other.GG:25565"))
        assertEquals(listOf("1.2.3.4"), hosts("ip 1.2.3.4:25565"))
        assertEquals(listOf("1.2.3.4"), hosts("ip 1 . 2 . 3 . 4"))
        assertEquals(listOf("other.net"), hosts("other dot net"))
        assertEquals(listOf("other.net"), hosts("other(dot)net"))
        assertEquals(listOf("other.net"), hosts("other[.]net"))
        assertEquals(listOf("other.net"), hosts("other . net"))
        assertEquals(listOf("other.net"), hosts("other。net"))
        assertEquals(listOf("cool.de", "2.2.2.2"), hosts("cool.de or 2.2.2.2"))
    }

    @Test
    fun ordinaryChatPasses() {
        for (text in listOf(
            "i.e. that's it", "lol.ok", "version 1.21.11", "gg.wp", "this.is fine", "ok so.. what", "3.14159", "see you at 5.30",
            "is it.. no", "1.2.3", "999.1.1.1", "dot com bubble", "e.g. this",
        )) assertEquals(emptyList(), hosts(text), text)
    }

    @Test
    fun ownDomainsAndIpsAreAllowed() {
        assertEquals(emptyList(), hosts("play.example.net example.net EXAMPLE.NET 5.6.7.8"))
        assertEquals(listOf("notexample.net"), hosts("notexample.net"))
    }

    @Test
    fun censoringKeepsSpaces() {
        val message = "go to other dot net!"
        assertEquals("go to ***** *** ***!", Advertising.censor(message, ads.find(message), "*"))
    }

    @Test
    fun capsCountsLetters() {
        assertTrue(Caps.shouting("HELLO THERE", 70, 8))
        assertFalse(Caps.shouting("HELLO", 70, 8))
        assertFalse(Caps.shouting("Hello There Friend", 70, 8))
        assertTrue(Caps.shouting("HELLO THERE 123!!!", 70, 8))
        assertFalse(Caps.shouting("12345678 !!", 70, 1))
    }
}
