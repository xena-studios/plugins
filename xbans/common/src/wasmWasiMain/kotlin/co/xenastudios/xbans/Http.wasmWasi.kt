package co.xenastudios.xbans

import co.xenastudios.core.common.Outcome

// No HTTP from wasmWasi yet: a report's webhook isn't sent there.
internal actual fun postJson(url: String, json: String): Outcome<Int, String> = Outcome.Err("this platform can't send web requests")
