# xVanish changelog

## 1.0.0 (unreleased)

Not released yet: 1.0 ships with the other plugins' rewrites, once they've all run on our own servers (ROADMAP.md, Release).

The first release: vanish for staff on **Paper, Folia, Spigot and CraftBukkit from 1.8.8 to 26.3**, **Fabric 1.20.1, 1.21.11 and 26.3**, **NeoForge 1.21.1, 1.21.11 and 26.3** and **Forge 1.20.1** (server-side: players install nothing), and **Sponge from API 8 (SpongeVanilla 1.16.5)**, one jar for every API line, where a vanished player is hidden from everyone, staff included (SpongeAPI has no per-viewer hiding), and on **Minestom** (its 1.21.11 builds to 26.2) as a library on Maven Central, `co.xenastudios.xvanish:xvanish-minestom`, that a server's program starts in one line, hidden per viewer so staff still see, and on **Hytale** (experimental, not yet tried in-game), in eight languages.

### Added

- **Hytale** (experimental, not yet tried in-game: no one has joined a server with it yet), one jar for Hytale's server from its 0.7.7 release: a vanished player is hidden through Hytale's own per-viewer hiding (so staff with `xvanish.see` still see them), off the player list, with silent joins and leaves, invulnerable, their chat held back, and flight; levels, `/vanish list`, the staff notices, network mode and the family's plugins as everywhere. Not there: the server list, night vision, collisions, mobs, pickups, sleeping, the boss bar and the rest Hytale has nothing for. See [Hytale](https://plugins.xenastudios.co/xvanish/hytale/).
- **`/vanish`** (`/v`, `/sv`, `/pv`): vanish and show again, `on`, `off`, another player, `list`, `login` and `logout` (fake join and quit messages), and `pickup`.
- **Hidden everywhere a player could notice:** the world and the tab list (Bukkit's `hidePlayer`, so other plugins' `canSee` is false), join and quit messages with fake ones as you vanish and show, the server list's count and sample, the locator bar, death and advancement messages, sleeping and mob spawning.
- **No trace:** mobs don't target, no pickup, no pressure plates, tripwires, farmland or turtle eggs, no sculk, no collisions, projectiles pass through, no raids. Each one a switch.
- **Silent containers:** a read-only copy of a chest, barrel or shulker box, with no lid moving and no sound; sneak to open it as usual.
- **While vanished:** flight, invulnerability and no hunger, optional night vision, and a boss bar saying you're vanished, its colour, style and progress set in the config (`while-vanished.boss-bar-color`, `boss-bar-style`, `boss-bar-progress`).
- **Levels:** `xvanish.see` and `xvanish.level.<n>`; with xBans, its staff see level 1.
- **Stays on** through relogs, restarts and crashes (`vanished.txt`); `xvanish.join` joins vanished every time.
- **A held-back first chat message** while vanished, sent when said again.
- **Networks:** who's vanished shared through one MySQL or MariaDB database: a player vanished on one server switches to the next still hidden, `/vanish list` names those on other servers, staff see them by level there too, and a server that can't reach the database keeps everyone vanished as they were last known.
- **The family:** zChat, xTeleport and the other Xena plugins leave vanished players out.
- **For other plugins:** the `vanished` metadata, PlaceholderAPI's `%xvanish_vanished%`, `%xvanish_online%`, `%xvanish_count%` and `%xvanish_level%`, and a developer API with events.
- **Switching:** `/xvanish import supervanish` and `premiumvanish`, and their `sv.*` and `pv.*` permissions honoured on request, their layered `sv.use.level<n>` and `sv.see.level<n>` among them.
- `/xvanish reload`, `debug` and `forget`.
- [bStats](https://plugins.xenastudios.co/start/privacy/#bstats) anonymous usage statistics on Bukkit, Sponge and Hytale, each under its own service; turn them off as that page says for each platform. None on Fabric, NeoForge, Forge or Minestom, which bStats has no platform for.
- **`&` colour codes** in `config.yml` and `lang/` files, as other plugins take them: `&c`, `&l`, `&#B48CFF` and `&x&B&4&8&C&F&F`, mixed freely with the tags. What players type is never read that way. See [Formatting text](https://plugins.xenastudios.co/start/formatting/#colour-codes).
- **`/xena reload`** reloads every Xena plugin on the server at once, each as its own reload does, and says how each went (`xena.reload`, operators by default; `/xenaproxy reload` on a proxy). See [Installing](https://plugins.xenastudios.co/start/installing/#reload-every-plugin-at-once).
