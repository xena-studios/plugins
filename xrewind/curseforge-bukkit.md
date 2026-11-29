![xRewind by Xena Studios. A teal pixel rewind icon and the xRewind name over a stepped horizon in teal, with the headline "Every change, logged. Any of it, undone."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xrewind/banner.png)

## Every change, logged. Any of it, undone.

Someone griefed spawn. Someone emptied the shared chest. Someone says they didn't. **xRewind shows you who placed, broke or took what, where and when, and puts it back.** It's a block logger with rollback for Paper, Folia and Spigot, and every feature is free.

**[Read the docs](https://plugins.xenastudios.co/xrewind/)** · **[Switching from CoreProtect](https://plugins.xenastudios.co/xrewind/switching/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **Every feature free.** No premium version, no early-access builds, nothing behind a Patreon. Automatic purges included.
- **You won't feel it running.** Nothing touches the database on a game thread. Each change is queued as a small record and written in batches in the background, and logging you turn off isn't listened for at all.
- **Rollback that doesn't freeze the server.** Each block's final state is worked out once, then applied a few milliseconds per tick, chunk by chunk (region by region on Folia). Preview a rollback before you apply it, and undo it after. A rollback the server stopped carries on as it starts again.
- **In your staff's languages.** Every reply in each player's client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Every change applies on reload**, even what's logged and where it's stored. No restarts.
- **Every Bukkit-family server.** One jar for Paper, Purpur, Folia, Spigot and CraftBukkit from 1.13 to the newest (Folia from 1.20.6), on Java 8 or newer.
- **Easy to switch to.** CoreProtect's command syntax, so habits and guides carry over, and your CoreProtect history comes with you.

---

## What it logs

**On out of the box:** blocks placed and broken, with what they held and what falls off with them · explosions, with TNT traced to whoever lit it · fire · buckets and liquids that destroy something · pistons · mobs that change blocks · sign text · items in and out of containers · kills · joins and quits.

**Off until you turn them on:** hoppers, door and lever clicks, leaf decay, chat and commands.

A rollback brings back what a broken block held: a chest's items, a sign's text.

---

## What your staff get

- `/xr inspect`: click a block to see its history.
- `/xr lookup` with CoreProtect's parameters: `u:` `t:` `r:` `a:` `i:` `e:` `w:`.
- `/xr rollback` and `/xr restore`, with `#preview` to see the result first, and `/xr undo` if you change your mind.
- `/xr purge` to clear old history by hand, on top of the automatic purge (30 days by default), and `/xrewind forget <player>` to delete a player's chat, commands, joins and quits.
- `/xr status` to check that logging is keeping up.
- **Works with the family:** [xPlots](https://plugins.xenastudios.co/xplots/) owners can undo griefing in their own plot, and only there, through xRewind.

Each command has its own permission, all op-only until you give them out, so helpers can look things up without being able to roll anything back.

---

## Where it runs

| | |
| --- | --- |
| **Paper, Purpur, Folia** | Paper 1.13 and newer, Folia 1.20.6 and newer, one jar: everything. Chunks load off the server thread for a rollback; on Folia each region works its own chunks. |
| **Spigot, CraftBukkit** | 1.13 to the newest, the same jar: everything. Chunks load on the server thread, a few a tick; signs' front only. |

---

## Up and running in a minute

1. Put the jar in `plugins/` and start the server. It logs to SQLite in its own folder, with nothing to set up.
2. Turn on anything extra you want logged in xRewind's `config.yml` (`plugins/xRewind/`), or switch to MySQL/MariaDB for a network.
3. Give your staff the permissions they need: `xrewind.inspect`, `xrewind.lookup`, `xrewind.rollback`.

**Coming from CoreProtect?** Install xRewind next to it, run `/xr import coreprotect`, and your history comes across: blocks, kills, containers, sessions, signs, chat and commands. Then remove CoreProtect.

**Coming from xRewind 1.x?** Replace the jar and restart. Your history is read and written exactly as 1.x did, untouched; your config is carried forward, your edited messages move to `lang/en.yml`, and the old file is kept as `config.yml.bak-v1`. Going back to 1.1.1 is a jar swap and a rename, and it reads the database as 2.0 left it: see [Upgrading from 1.x](https://plugins.xenastudios.co/xrewind/upgrade/). Plugins built on 1.x's developer API need updating to 2.0's.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xrewind](https://plugins.xenastudios.co/xrewind/)**

**Requires**

- **Paper, Purpur, Spigot or CraftBukkit** 1.13 or newer, on Java 8 or newer; **Folia** 1.20.6 or newer, on Java 21.
- SQLite out of the box, or MySQL/MariaDB.

---

## Also on

xRewind also runs on Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xRewind for Fabric & NeoForge).

---

## More from Xena Studios

- **[xBans](https://plugins.xenastudios.co/xbans/)**: Bans, mutes and warnings. Nothing slips through. Found who griefed spawn? Ban them, with templates that go from a week to a month to permanent.
- **[xBackup](https://plugins.xenastudios.co/xbackup/)**: Backups that cost nothing. Restores you can trust. Backups of the whole server, with xRewind's SQLite database copied safely while it's being written.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xrewind)
