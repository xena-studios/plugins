# xRewind changelog

## 2.0.0 (unreleased)

Not released yet: 2.0 ships with the other plugins' rewrites, once they've all run on our own servers (ROADMAP.md, Release). Until then 1.1.1 is the release, and 1.x gets its fixes.

The rewrite: the same commands, parameters, permissions, settings and history as 1.1.1, now on **Paper, Folia, Spigot and CraftBukkit from 1.13 to 26.3** **Fabric 1.20.1, 1.21.11 and 26.3**, **NeoForge 1.21.1, 1.21.11 and 26.3** and **Forge 1.20.1** (server-side: players install nothing), with xRewind's messages in eight languages. Keep the 1.1.1 jar to go back to.

### New

- **Spigot, CraftBukkit and Fabric.** Every change is heard through the core's world hooks, the same on each platform: on Fabric through mixins, which cost one check of a field for a kind of change nothing listens for. On Fabric a block's whole contents come back with a rollback (a chest's items, a sign's text, a banner's patterns); signs and commands are logged on Bukkit only, as Fabric has no event for them.
- **A rollback the server stopped carries on** as it starts again, with what it hadn't done yet: each chunk's changes are marked as that chunk is done, and what the rollback was is kept in `rollback-running.txt` until it finishes.
- **Rollbacks within one region**, for plot plugins: the API's `Query.Builder.area` and `filter`. [xPlots](https://plugins.xenastudios.co/xplots/) uses them.
- **Filters** in the API, to keep a plugin's own changes (a minigame's arena) out of the history.
- **`/xrewind debug`** writes a report to share when asking for help, and **`/xrewind forget <player>`** deletes a player's chat, commands, joins and quits: see [Privacy](https://plugins.xenastudios.co/xrewind/privacy/).
- **Replies in each staff member's language**: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **The CoreProtect import reads with a driver of its own** on a server that has none.
- **`&` colour codes** in `config.yml` and `lang/` files, as other plugins take them: `&c`, `&l`, `&#B48CFF` and `&x&B&4&8&C&F&F`, mixed freely with the tags. What players type is never read that way. See [Formatting text](https://plugins.xenastudios.co/start/formatting/#colour-codes).
- **`/xena reload`** reloads every Xena plugin on the server at once, each as its own reload does, and says how each went (`xena.reload`, operators by default; `/xenaproxy reload` on a proxy). See [Installing](https://plugins.xenastudios.co/start/installing/#reload-every-plugin-at-once).

### Upgrading from 1.x

Replace the jar and restart. Your `config.yml` is carried forward and the old one is kept beside it as `config.yml.bak-v1`; your history stays where it is (`history.db`, or your MySQL tables), untouched: 2.0 reads and writes it exactly as 1.x does. See [Upgrading from 1.x](https://plugins.xenastudios.co/xrewind/upgrade/).

- **Messages are in `lang/` now**, one file per language, no longer in `config.yml`. Every message you changed in 1.x is copied into `lang/en.yml` on the first start, and then xRewind sends English to everyone (`messages.language: en`), as 1.x did. Set it to `auto` to give each staff member their own language.
- **`theme` moved into `messages.theme`**, shared with the other Xena plugins in `plugins/Xena/config.yml` unless you set it here. Colours you changed in 1.x stay xRewind's own.
- The error messages (`messages.error.*`) are the core's now: `core.command.*` in `lang/`.
- `update-checker` is `updates` now: `update-checker.enabled` is carried to `updates.check`.
- **Going back to 1.1.1:** stop the server, put the 1.1.1 jar back, and rename `config.yml.bak-v1` to `config.yml` (keep 2.0's as `config.yml.v2`). Your history needs nothing: 1.1.1 reads the database as 2.0 left it.

### For developers: the API's breaking changes

- `XRewind.api()` replaces `XRewindApi.get()`; it's in Bukkit's services manager as before. Worlds are `WorldRef`s and players `PlayerRef`s, block states text and items ids, so one API works on every platform; `BukkitRewind` takes Bukkit's own `Location`, `BlockData` and `ItemStack`.
- `Query.Builder.time` takes seconds, `radius` a world and coordinates, `blocks` ids; `RollbackResult.getTookMillis()` replaces `took()`.
- `pause()` and `WriterHold` are gone: every Xena plugin's database is copied safely for a backup by the core, with nothing to hold.
- The events are xRewind's own, on `api.getEvents()` (`LookupEvent`, `RollbackEvent`, `RollbackFinishedEvent`, each with its `TYPE`), and on Bukkit also Bukkit events in `co.xenastudios.xrewind.api.bukkit`, which replace 1.x's.

## 1.1.1

### Fixed

- `i:` and `e:` take items as well as blocks, as CoreProtect's do: `/xr lookup a:-container i:diamond` finds who took diamonds from a chest. Before, an item was refused as "isn't a block". The developer API's `Query.Builder.blocks` and `excludeBlocks` take items too.
- While Modrinth is still reviewing xRewind, the update checker asks GitHub for its releases instead, so you hear about new versions either way. It sends GitHub only xRewind's version, as it does Modrinth.

## 1.1.0

Replace the jar and restart. Your config is kept as it is.

### Added

- A developer API, like CoreProtect's, so other plugins can work with xRewind: they can log the blocks and items they change (so a plot reset shows in lookups and can be undone), look up the history, preview, apply and undo rollbacks and restores, and hold the writer for a moment while a backup copies the database. Plugins' lookups and rollbacks run like yours: in the background, a few milliseconds per tick, one rollback at a time. See [Developer API](https://plugins.xenastudios.co/xrewind/developer-api/). It costs nothing unless a plugin uses it.
- Plugins can listen for rollbacks (and stop one before it starts), and for lookups, to keep an audit log of who looked up what, staff commands included. A staff member whose rollback, apply or undo another plugin stopped is told so.
- A purge or a CoreProtect import that the server stops partway says so, with how many changes the purge deleted by then.

### Fixed

- Clicking **Next page** below a lookup's results shows the next page. It ran `<next>` instead, which isn't a command.
- After a purge, the space is handed back to the disk a few thousand pages at a time, so logging never waits on all of it at once.
- A CoreProtect import can't wait forever for its last rows when one of them is a change the database won't take.
- `/xrewind reload` works on an empty server. Paper pauses a server that's been empty for a minute, and the reload waited for the next player to join.
- A rollback or restore typed in the console of an empty server runs straight away, not when the next player joins.
- On MySQL, a connection whose database stops answering gives up after five minutes, or ten seconds to connect, instead of holding the writer forever.

## 1.0.2

Replace the jar and restart. Your config is kept as it is.

### Fixed

- A rollback marks as rolled back only the changes it really made. Before, changes it skipped (a block this Minecraft can't read, a world that isn't loaded, or the rest of a rollback that stopped partway) were marked too, so no later rollback could reach them.
- A database that can't be reconnected to no longer leaks a connection on every try, which on MySQL could use up its connections.
- Three write failures hours apart no longer count as "three in a row": only failures back to back make xRewind write a batch row by row.
- `/xrewind page` goes up to page 500. Much deeper pages read thousands of rows to show seven.
- On MySQL, starting again after a database update that stopped partway carries on, instead of failing on the tables already made.
- A huge TNT chain no longer slows down as xRewind tidies its list of recent breaks, and a preview a player left without applying is let go of.

## 1.0.1

Replace the jar and restart. Your config is kept as it is.

### Fixed

- A rollback that takes under a second says how long to the hundredth: "in 0.04s", not "in 0.0s", which read as if nothing happened.
- `/execute as <player> run xrewind ...`, and command blocks running as a player, now measure `r:` from that player and can `#preview` to them. Before, they were treated as the console.

## 1.0.0

The first release. Drop the jar in and start the server: it logs to SQLite in its own folder, with nothing to set up. Coming from CoreProtect? Run `/xr import coreprotect` to bring your history.

### Logging

- Blocks placed and broken, with what they held (a chest's items, a sign's text), and the torches, signs and rails that fall off with them.
- Explosions (TNT is put down to whoever lit it), fire, buckets and liquids that destroy something, pistons, and mobs that change blocks (endermen, withers, falling sand).
- Items put in and taken out of containers, kills, sign text, and joins and quits.
- Off unless you turn them on: hopper transfers, door and lever clicks, leaf decay, chat and commands.
- Each kind is a switch under `log`, and one that's off isn't even listened for. `excluded-worlds` leaves worlds out.
- Logging costs about 40 nanoseconds per change on the game's threads: everything else happens on one background thread, in batches.

### Looking up

- `/xr inspect`: click a block to see its history, or place one to see what was there.
- `/xr lookup` with CoreProtect's parameters: `u:` `t:` `r:` `a:` `i:` `e:` `w:` and `#count`. `/xr page` and `/xr near`.

### Rolling back

- `/xr rollback` and `/xr restore` with the same parameters, `#preview` to see the result first, and `/xr undo`.
- Blocks come back with what they held, and items taken from containers are put back.
- Blocks are set a few milliseconds per tick, chunk by chunk (region by region on Folia), so even a big rollback doesn't freeze the server.
- A rollback needs `t:`, covers 10 blocks around you without `r:`, and past 100 blocks needs `xrewind.rollback.global`.

### Keeping it tidy

- Automatic purges, free: history older than 30 days is deleted once a day (`purge.keep-days`; 0 keeps everything), and `/xr purge`.
- SQLite by default, MySQL or MariaDB for networks. No driver is bundled: Paper and Folia include them.
- `/xr import coreprotect` reads CoreProtect's database (SQLite or MySQL) and imports blocks, kills, containers, sessions, signs, chat and commands.
- `/xr status` shows where the history goes and whether logging is keeping up.
