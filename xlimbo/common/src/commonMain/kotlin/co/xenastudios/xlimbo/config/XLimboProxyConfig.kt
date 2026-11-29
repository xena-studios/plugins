package co.xenastudios.xlimbo.config

import co.xenastudios.core.common.config.ConfigGroup
import co.xenastudios.core.common.config.ConfigKey
import co.xenastudios.core.common.config.ConfigSchema
import co.xenastudios.core.common.config.ConfigSection
import co.xenastudios.core.common.config.ConfigType
import co.xenastudios.core.common.family.MessagesSection
import co.xenastudios.core.common.update.UpdatesSection

/**
 * The companion's `config.yml` on Velocity (`plugins/xlimbo/`), version 1: which server is the
 * limbo, which kicks send players there instead of off the network, and how often the servers
 * they wait for are asked whether they're up. The limbo server's own settings (the world, the
 * queue's pace, `/join`) stay in its own `config.yml`.
 */
public object XLimboProxyConfig : ConfigSchema(
    1,
    "xLimbo's companion on Velocity: players whose server goes down wait in limbo, not the menu.",
    "Docs: https://plugins.xenastudios.co/xlimbo/network-setup/",
    "",
    "Apply changes with /xlimboproxy reload. A bad value falls back to its default with a",
    "warning in the console. The messages are in lang/: one file per language.",
) {
    private val NAME = Regex("[A-Za-z0-9_.-]+")

    /** The look and the language: the family's (`plugins/Xena/config.yml`) unless set here. */
    public val messages: MessagesSection = MessagesSection(this)

    public val limboServer: ConfigKey<String> = key(
        "limbo-server", ConfigType.STRING, "limbo",
        "The server xLimbo runs on, as velocity.toml names it under [servers].",
        check = { if (NAME.matches(it)) null else "isn't a server's name, such as limbo" },
    )

    public val catching: Catch = Catch(this)

    public val checkEvery: ConfigKey<Int> = int(
        "check-every", 5,
        "Seconds between asking the servers players wait for whether they're up, as a server",
        "list does. Only while anyone is in limbo. The limbo server sends them back, a few a",
        "second (its queue.per-second), as soon as theirs answers.",
        min = 1, max = 300,
    )

    /** The update checker. */
    public val updates: UpdatesSection = UpdatesSection(this)

    /** `catch:` */
    public class Catch(parent: ConfigGroup) : ConfigSection(
        parent, "catch",
        "Which players go to limbo: those a server drops (it crashed, stopped or restarted), and",
        "those joining the network while their server is down or full. A player moving from one",
        "server to another stays where they are, as Velocity has it.",
    ) {
        public val servers: ConfigKey<List<String>> = stringList(
            "servers", emptyList(),
            "Only players on these servers (velocity.toml's names). Empty: every server but the limbo.",
        )
        public val ignore: ConfigKey<List<String>> = stringList("ignore", emptyList(), "Never players on these servers.")
        public val reasons: ConfigKey<List<String>> = stringList(
            "reasons",
            listOf(
                "server closed", "restart", "shutting down", "server_shutdown", "server is full", "server_full",
                "internal-server-connection-error", "timed out", "disconnect.timeout",
            ),
            "Kick messages that mean the server went away, matched in any case anywhere in the",
            "message (its text, or its translation key). A server that's unreachable or crashed",
            "gives no message and always counts. Any other kick (a ban, /kick) goes on as Velocity",
            "has it. \"*\" counts every kick.",
        )
    }
}
