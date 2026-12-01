package co.xenastudios.xbans

import co.xenastudios.core.common.Outcome
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

// A report's Discord webhook: HttpURLConnection, as the core's update checker and paste use, so
// nothing is added to the jar and it runs on Java 8. Short timeouts; the answer is read and
// dropped. What's said when it fails never names the address, which is the webhook's secret.
internal actual fun postJson(url: String, json: String): Outcome<Int, String> {
    if (!url.startsWith("https://") && !url.startsWith("http://")) return Outcome.Err("reports.discord-webhook isn't a web address")
    val connection = try {
        URL(url).openConnection() as HttpURLConnection
    } catch (e: Exception) {
        return Outcome.Err("reports.discord-webhook isn't a web address (${e.javaClass.simpleName})")
    }
    return try {
        connection.connectTimeout = 5_000
        connection.readTimeout = 10_000
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        connection.setRequestProperty("User-Agent", "xBans")
        connection.outputStream.use { it.write(json.toByteArray(StandardCharsets.UTF_8)) }
        val status = connection.responseCode
        (if (status < 400) connection.inputStream else connection.errorStream)?.use { it.readBytes() }
        if (status in 200..299) Outcome.Ok(status) else Outcome.Err("Discord answered $status")
    } catch (e: IOException) {
        // Its message can hold the address: only its kind.
        Outcome.Err("couldn't reach it (${e.javaClass.simpleName})")
    } finally {
        connection.disconnect()
    }
}
