# zChat on Hytale, experimental and not yet tried in-game (2026-11-29)

M19 (#136): zChat 4.0.0's Hytale jar, `zchat/hytale`, on platform-hytale and its chat bridge
([2026-11-29-hytale-chat-bridge.md](2026-11-29-hytale-chat-bridge.md)), in 4.0.0's unreleased
version. Marked "experimental, not yet tried in-game" in its docs and CHANGELOG, as the lead
decided for every Hytale build ([2026-11-29-xutilities-on-hytale.md](2026-11-29-xutilities-on-hytale.md)).

- **Carries over:** everything that is chat: formats, the filter, anti-spam and anti-repeat,
  mentions, private messages, social spy, the moderation commands. Chat comes through the
  bridge, so it's the same shared code as on every platform.
- **Who sees whom** is Hytale's `HiddenPlayersManager` (what a vanish plugin on Hytale sets) and
  zChat's API, as `canSee` is Bukkit's.
- **Not on Hytale, documented:** network chat (the proxy layer has no Hytale end, and no proxy of
  ours runs in front of Hytale: `network.enabled` warns and chat stays on the server, as on
  Minestom), `%placeholders%` (no placeholder plugin), display names (Hytale has none), selectors
  (Hytale's command bridge passes words as they are).
- **Sounds** are Hytale sound event ids; zChat's defaults are Minecraft's keys and play nothing.
- **Checks:** console boots (`zchat/hytale/boot-checks.txt`, every command, the filter's
  round trip through config.yml, the reload, the debug report) on 0.7.7 per pull request and the
  newest pre-release nightly; `HytaleChatServerTest` with Hytale's own player objects (names,
  hidden players, permissions offline); the bridge's own tests in platform-hytale. A person with
  the game tries the chat itself before the release.
- **Size:** 846 KiB shrunk, budget 930: the stdlib, the YAML parser and the core inside, as on
  Sponge, since Hytale has no library loader; over the 500 KiB target for that reason.
