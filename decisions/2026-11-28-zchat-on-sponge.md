# zChat on Sponge: the chat bridge's, with no network or placeholders yet (2026-11-28)

zChat's Sponge adapter (`zchat/sponge`, M16, #134), on platform-sponge and its chat bridge ([2026-11-28-platform-sponge.md](2026-11-28-platform-sponge.md), [2026-11-28-chat-on-sponge.md](2026-11-28-chat-on-sponge.md)). In 4.0.0, the unreleased version ([2026-11-28-neoforge-and-forge.md](2026-11-28-neoforge-and-forge.md)).

- **Everything zChat does on one server:** formats per rank, the filter, anti-spam, mentions with their sound (Adventure's `Sound`, to the player), `/msg` and `/reply` over vanilla's, `/mutechat`, `/clearchat`, `/socialspy`, `/togglechat`. A formatted line is sent as the server's own, unsigned, as on Spigot 1.19+ and Fabric (the chat bridge's way on Sponge).
- **Not yet:** network chat, since the proxy layer has no Sponge end (as on Fabric, a warning says so when `network.enabled` is on); `%placeholders%`, since no placeholder plugin is read on Sponge (other plugins can still add tags through the API); and selectors in `/msg`, which are read as names. Vanish is zChat's API's, which a vanish plugin registers with.
- **Display names** are the player's `Keys.DISPLAY_NAME`, without its style, as on Fabric.
- **`/msg` stays ours through a datapack `/reload`:** on API 8 that builds Minecraft's command tree again and fires `RegisterCommandEvent` once more, and the bridge registers every label again then (the chat bridge's core change). Sponge 17's own `/reload` fails inside Sponge ("Failed to execute reload", a null service provider), with or without zChat; its commands keep working.
- **The jar is 869 KiB** (budget 960), over the 500 KiB target for the stdlib and the YAML parser inside.
- Booted with its console checks on SpongeVanilla 1.16.5 (API 8, Java 17) and 26.3 (API 21, Java 25) in CI; by hand, a mineflayer operator's "hello there" arrived once as `[Admin] Joiner » hello there` on 1.16.5 and 1.21.10, and the console logged the same line.
