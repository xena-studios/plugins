# xBans changelog

## 2.0.0 (unreleased)

Not released yet: 2.0 ships with the other plugins' rewrites, once they've all run on our own servers (ROADMAP.md, Release). Until then 1.0.1 is the release, and 1.x gets its fixes.

The rewrite: the same commands, flags, permissions, settings and punishments as 1.0.1, now on **Paper, Folia, Spigot and CraftBukkit from 1.8.8 to 26.3**, **Fabric 1.20.1, 1.21.11 and 26.3**, **NeoForge 1.21.1, 1.21.11 and 26.3**, **Forge 1.20.1**, **Sponge from API 8 (1.16.5) to API 21 (26.3)** (server-side: players install nothing), **Velocity and BungeeCord**, and **Minestom** (its 1.21.11 builds to 26.2) as a library on Maven Central, `co.xenastudios.xbans:xbans-minestom`, that a server's program starts in one line, and **Hytale** (experimental, not yet tried in-game), with xBans' messages and ban screens in eight languages. Keep the 1.0.1 jar to go back to.

### New

- **Hytale** (experimental, not yet tried in-game: no one has joined a server with it yet), one jar for Hytale's server from its 0.7.7 release: bans refused at Hytale's connection setup (waiting up to 10 seconds for the bans just after a start), mutes on chat and zChat's `/msg`, warnings, IP bans, history, appeals, the Essentials, LiteBans and AdvancedBan importers and the database. Not there: `mutes.blocked-commands` (Hytale tells plugins nothing before a command runs), Minecraft's ban lists (`/xbans import vanilla`), and names for players who never joined (Hytale has no uuid for a name: use their uuid). See [Hytale](https://plugins.xenastudios.co/xbans/hytale/).
- **Minestom**, as a library (`XBansMinestom.start()`): bans refused at Minestom's pre-login (waiting up to 10 seconds for the bans just after a start), mutes on chat, the blocked commands and zChat's `/msg`, warnings, IP bans, history, every importer and the database. Behind a proxy it shares the network's database, but doesn't tell the proxy of a ban at once: the proxy layer has no Minestom end yet.
- **Sponge**, API 8 (SpongeVanilla 1.16.5) on, one jar for every API line: bans refused at the login, mutes on chat, `/me` and `/say` and zChat's `/msg`, warnings, IP bans, the vanilla import. A login in the seconds after a start, before the bans are read, is turned away with the starting screen there (Sponge's login is on the server thread).
- **NeoForge 1.21.1, 1.21.11 and 26.3** and **Forge 1.20.1**, a jar per line, with Kotlin for Forge: xBans works there as on Fabric.
- **Bans for the whole network, at the proxy.** With xBans on Velocity or BungeeCord sharing the servers' MySQL database, a banned player is turned away as they log in and never reaches a server; a ban scoped to one server keeps them off that one. A ban or kick made on any server takes the player off the network at once. If the database can't be read, nobody gets in until it can: xBans fails closed, and says so. See [Networks](https://plugins.xenastudios.co/xbans/networks/).
- **Imports from AdvancedBan**, beside LiteBans, EssentialsX and the server's own lists: `/xbans import advancedban`.
- **LiteBans and AdvancedBan import from their own files too**, not only from MySQL or MariaDB: LiteBans' H2 database (`litebans.mv.db`, from any LiteBans version) and AdvancedBan's HSQLDB files (`data/storage.*`). xBans downloads the driver the file needs the first time, reads a copy, and leaves the plugin's files as they were. See [Switching](https://plugins.xenastudios.co/xbans/switching/).
- **`/xbans forget <player>`** deletes the IPs and name xBans keeps for a player, for an erasure request. Their punishments stay: see [Privacy](https://plugins.xenastudios.co/xbans/privacy/#deleting-a-players-data).
- **`/xbans debug`** writes a report to share when asking for help.
- **zChat reads xBans' mutes**, so a muted player can't chat or `/msg` through zChat either, on every server of a network.
- **Ban screens in the player's language**, the one they last played in, as every other message.
- **`/punish`, and menus for `/history` and `/alts`** (Paper, Folia, Spigot from 1.8.8, Fabric, NeoForge, Forge, Sponge; Bedrock forms through Floodgate): pick the player, a template (showing what its ladder gives that player now) or a custom type, length and reason, who's told and, on a network, where; the confirm runs exactly what the command would, through the same checks, at that moment. `/history`'s menu filters by type or in force, and lifts a punishment with a reason; `/alts`' opens each account's `/punish`. Icons, slots and presets in the new `menus.yml`; the new permission `xbans.punish` (`commands.punish` in `config.yml`). Commands only on the proxies, Minestom and Hytale. See [Menus](https://plugins.xenastudios.co/xbans/menus/).
- **`/report` and `/reports`**: players report others (`/report <player> [reason]`, or a menu of `reports.reasons`), with a cooldown, one open report per reporter and player, and a cap of open reports per player; staff with `xbans.report.notify` hear of each at once on every server of a network, with a click to teleport; `/reports` (a menu, or `list`, `closed`, `claim`, `close` in chat) claims, closes with a note, or opens the same `/punish` for the player; `/history <player> reports` keeps the closed ones. An optional Discord webhook (`reports.discord-webhook`, off by default) posts each new one. In the API: `openReports`, `reportsAbout` and the cancellable `ReportEvent`. Kept in a new `reports` table, made with the first report, which moves the database to schema 2; the [way back to 1.0.1](https://plugins.xenastudios.co/xbans/upgrade/#going-back-to-101) says how to take it out. See [Reports](https://plugins.xenastudios.co/xbans/reports/).
- **Mutes can block a command's subcommands**: an entry of more than one word in `mutes.blocked-commands` (`team chat`, `party c`) blocks the command only with those first arguments, by any of its names (`/minecraft:team chat`), so a muted player keeps `/team` but loses `/team chat` (Paper, Folia, Spigot, Minestom).
- **Reasons are saved without colour codes**: `&c`, `§c`, `&#RRGGBB` and tags such as `<red>` typed in a reason (or a lifting command's reason) are taken out, so they no longer show literally on the ban screen, in `/history` and in broadcasts. Staff with the new `xbans.reason.color` (nobody's by default) keep them, as colours; so do the console and the API without a staff member. Imported reasons (LiteBans, AdvancedBan, EssentialsX, the server's lists) lose theirs too.
- **A staff layer in the API** for vanish and moderation plugins: who's staff, staff notifications (with an event that can change who hears them), silent punishments.
- [bStats](https://plugins.xenastudios.co/start/privacy/#bstats) anonymous usage statistics on Sponge, Velocity, BungeeCord and Hytale too, each under its own service; turn them off as that page says for each platform. None on Fabric, NeoForge, Forge or Minestom, which bStats has no platform for.
- **`&` colour codes** in `config.yml` and `lang/` files, as other plugins take them: `&c`, `&l`, `&#B48CFF` and `&x&B&4&8&C&F&F`, mixed freely with the tags. What players type is never read that way. See [Formatting text](https://plugins.xenastudios.co/start/formatting/#colour-codes).
- **`/xena reload`** reloads every Xena plugin on the server at once, each as its own reload does, and says how each went (`xena.reload`, operators by default; `/xenaproxy reload` on a proxy). See [Installing](https://plugins.xenastudios.co/start/installing/#reload-every-plugin-at-once).

### Upgrading from 1.x

Replace the jar and restart. Your `config.yml` is carried forward and the old one is kept beside it as `config.yml.bak-v1`; your punishments, history and IP records stay where they are (`punishments.db`, or your MySQL tables), untouched: 2.0 reads and writes them exactly as 1.x does. See [Upgrading from 1.x](https://plugins.xenastudios.co/xbans/upgrade/).

- **Messages are in `lang/` now**, one file per language, no longer in `config.yml`; the ban screens and broadcasts too. Every message you changed in 1.x is copied into `lang/en.yml` on the first start, and then xBans sends English to everyone (`messages.language: en`), as 1.x did. Set it to `auto` to give each player their own language.
- **`theme` moved into `messages.theme`**, shared with the other Xena plugins in `plugins/Xena/config.yml` unless you set it here. Colours you changed in 1.x stay xBans' own.
- The error messages (`messages.error.*`) are the core's now: `core.command.*` in `lang/`. "No player named Alex is online" reads "No player called Alex is online" unless you'd changed it.
- `update-checker` is `updates` now: `update-checker.enabled` is carried to `updates.check`.
- **Going back to 1.0.1:** stop the server, put the 1.0.1 jar back, and rename `config.yml.bak-v1` to `config.yml` (keep 2.0's as `config.yml.v2`). Your punishments need nothing: 1.0.1 reads the database as 2.0 left it. If you don't rename the config, 1.0.1 still starts and keeps every setting, with its own default messages.

### For developers: the API's breaking changes

- `XBans.api()` replaces `XBansApi.get()`; it's in Bukkit's services manager as before. Players are `PlayerRef`s (by UUID), so one API works on every platform and the proxies: from Java, `PlayerRefs.of(player.getUniqueId())`.
- `activeBan` and `activeMute` return the punishment or `null` rather than an `Optional`; `punish` and `pardon` (which replaces `revoke`) complete with a `PunishResult` saying how it ended, rather than failing; `PunishRequest.withDurationMillis` replaces `withDuration`.
- The events are xBans' own, on `api.getEvents()` (`PunishEvent`, `PunishedEvent`, `PardonEvent`, `PardonedEvent`, `LoginDeniedEvent`, `StaffNotifyEvent`, each with its `TYPE`), and on Bukkit also Bukkit events in `co.xenastudios.xbans.api.bukkit` (`BukkitPunishEvent` and the rest), which replace 1.x's. `RevokedEvent` is `PardonedEvent`.

## 1.0.1

### Fixed

- While Modrinth is still reviewing xBans, the update checker asks GitHub for its releases instead, so you hear about new versions either way. It sends GitHub only xBans' version, as it does Modrinth.

## 1.0.0

The first release. Drop the jar in and start the server: punishments are kept in SQLite in its own folder, with nothing to set up. Coming from LiteBans, EssentialsX or vanilla bans? `/xbans import <source>`.

### Punishing

- `/ban`, `/tempban`, `/ipban`, `/tempipban`, `/mute`, `/tempmute`, `/ipmute`, `/tempipmute`, `/warn` and `/kick`, and `/unban`, `/unmute` and `/unwarn` by name, uuid, IP or `#id`.
- LiteBans' flags: `-s` silent, `-S` extra silent, `-p` public, `-g` global, `-I` by IP, `server:<name>`, and `--` before a reason that looks like a flag.
- LiteBans' durations: `30m`, `1d2h`, `1.5h`, `2mo`, `1y`, `5 days`, `perm`.
- Templates with escalation ladders (`/ban Steve hacking`: 7 days, then 30, then permanent), each with its own permission (`xbans.template.<name>`), and commands the console runs at a number of warnings. `/tempban` and `/tempmute` never reach a ladder's permanent step.
- Staff limits: weights (`xbans.weight.<n>`), exempt players, and the longest ban and mute per group, templates' durations included (`xbans.limit.bypass-templates` lifts that). An IP ban is held to every account on the IP.
- Unbans follow weights too: staff lift their own punishments and those given by staff with no higher a weight; `xbans.unban.override` lifts any. Imported punishments count as the console's, since their staff's weights aren't known.
- A new ban or mute replaces one on the same server only if it lasts at least as long, reaches everyone the old one did, and its sender could lift the old one: an account ban never lifts an IP ban, and a helper never swaps a senior's ban for their own. Re-banning with the same length changes the reason.
- Replaces vanilla `/ban`, `/pardon`, `/ban-ip`, `/pardon-ip`, `/kick` and `/banlist`.

### Enforcing

- Every ban and mute in force is kept in memory and loaded before anyone can join. Bans are checked at login, again as the connection finishes, and at join, so a ban made while someone connects still catches them.
- Mutes block chat (the older chat events too, so a script or Discord bridge listening there relays nothing, even one that starts listening long after startup), the commands in `mutes.blocked-commands` by any alias or namespace, signs, books and anvil renames.
- A ban screen with the reason, time left and your appeal link.

### Looking up

- `/history`, `/staffhistory`, `/checkban`, `/checkmute`, `/warnings`, `/banlist`, `/mutelist`, `/alts` and `/iphistory`, clickable and paged; `/prunehistory` to delete what's no longer in force.
- Staff are told when a banned player tries to join, or a player joins who shares an IP with a banned account.

### Storage, networks and privacy

- SQLite or MySQL/MariaDB. Punishments are never changed or deleted: an unban is recorded beside the ban.
- Network mode: servers sharing a MySQL database share bans within seconds, and kick a banned player from whichever server they're on. A server that misses a change catches up by reading what's in force again, and keeps trying every 15 seconds while the database is down.
- IPs can be stored as salted hashes (`ips.hash`), or not at all (`ips.enabled: false`). Turning hashing on hashes everything stored in one go, imports' records included. A hashed database won't open without its salt; if the salt is lost for good, `reset-ip-salt.txt` starts over with a new one. Broadcasts and ban lists show half an address at most.
- Imports from LiteBans (MySQL or MariaDB), the server's ban lists and EssentialsX. Players online who are banned by an import are kicked.
- A developer API: check bans and mutes from memory, punish and revoke, read history, and punishment events.
