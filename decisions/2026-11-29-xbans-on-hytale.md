# xBans on Hytale, experimental and not yet tried in-game (2026-11-29)

M19 (#136): xBans 2.0.0's Hytale jar, `xbans/hytale`, on platform-hytale and its chat bridge, in
2.0.0's unreleased version. Marked "experimental, not yet tried in-game" in its docs and
CHANGELOG, as the lead decided for every Hytale build
([2026-11-29-xutilities-on-hytale.md](2026-11-29-xutilities-on-hytale.md)).

- **The door** is Hytale's `PlayerSetupConnectEvent`: cancellable with a reason, fired with the
  player's uuid, name and connection before they're in a world, off the worlds' threads, so it
  waits up to 10 seconds for the bans just after a start, as Fabric's and Minestom's do. The join
  check stays, as everywhere.
- **Kicks** close the player's connection (`PacketHandler.disconnect`) with the screen as reason,
  from the plugin's own thread.
- **Mutes:** chat through the bridge at LOWEST, first among plugins; zChat's `/msg` through its
  mute seam, found by name. Hytale's plugin class loaders let a plugin reach another's classes only
  as its dependency, so xBans' manifest names zChat an optional dependency (which also loads zChat
  first). Booted together: "zChat asks xBans who's muted before each message."
- **Not on Hytale, documented:** `mutes.blocked-commands` (Hytale fires nothing before a player's
  command; `commandNames` is `null`), the vanilla importer (Minecraft's ban lists), and names for
  players who never joined: Hytale's offline players bring their own uuid and there's no name
  service to ask, so `lookup` has nothing and a ban names them by uuid.
- **Checks:** console boots (`xbans/hytale/boot-checks.txt`: a ban's life by uuid, mutes, warnings,
  IP bans, history, the list, an empty import, the reload; `zchat-checks.txt` beside zChat) on 0.7.7
  per pull request and the newest pre-release nightly; `HytaleBansServerTest` with Hytale's own
  player objects. The door, kicks and chat need a person with the game before the release.
- **Size:** 1,087 KiB shrunk, budget 1,200: the stdlib, the YAML parser and the core inside, as on
  Sponge, since Hytale has no library loader; over the 500 KiB target for that reason.
