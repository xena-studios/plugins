# xVanish on Hytale, experimental and not yet tried in-game (2026-11-29)

M19 (#136): xVanish 1.0.0's Hytale jar, `xvanish/hytale`, on platform-hytale, in 1.0.0's
unreleased version. Marked "experimental, not yet tried in-game" in its docs and CHANGELOG, as the
lead decided for every Hytale build ([2026-11-29-xutilities-on-hytale.md](2026-11-29-xutilities-on-hytale.md)).

- **Hiding** is Hytale's `HiddenPlayersManager`, per viewer (`hidePlayer`/`showPlayer` by uuid),
  which keeps the hidden player's entity from that viewer and tells Hytale's player list: per-viewer
  as on Bukkit, unlike Sponge's all-or-nothing. No hidden-by-default: each viewer is told on their
  own world's thread.
- **Joins:** a player is handled as they're first added to a world (`AddPlayerToWorldEvent` after
  `PlayerSetupConnectEvent`), on that world's thread and before Hytale broadcasts the join, so
  they're hidden before anyone's told and a vanished player's join isn't broadcast
  (`setBroadcastJoinMessage(false)`); their leave isn't either (`RemovedPlayerFromWorldEvent`).
  Quits on `PlayerDisconnectEvent`.
- **Invulnerable:** a `DamageEventSystem` in Hytale's damage filter group cancels damage to a
  vanished player. **Chat:** through the chat bridge at LOWEST. **Effects:** flight only, through
  the movement settings; Hytale has no night vision, collisions to drop, sleeping, spawning,
  locator or boss bar a plugin shows.
- **Switches** with listeners: players, invulnerable, chat. The others are off on Hytale and
  documented. zChat's hidden seam through zChat as an optional dependency; booted together:
  "zChat asks xVanish who's hidden before it names a player."
- **Checks:** console boots (`xvanish/hytale/boot-checks.txt`, `zchat-checks.txt` beside zChat) on
  0.7.7 per pull request and the newest pre-release nightly; `HytaleVanishServerTest` with Hytale's
  own player objects. Hiding itself needs a person with the game before the release.
- **Size:** 880 KiB shrunk, budget 970: the stdlib, the YAML parser and the core inside, as on
  Sponge; over the 500 KiB target for that reason.
