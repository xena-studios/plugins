![xRewind by Xena Studios. A teal pixel rewind icon and the xRewind name over a stepped horizon in teal, with the headline "Every change, logged. Any of it, undone."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xrewind/banner.png)

## Every change, logged. Any of it, undone.

**xRewind for Fabric, NeoForge and Forge 1.20.1, server-side.** A block logger with rollback: see who placed, broke or took what, where and when, and put it back. Install it on the server; players install nothing.

**[Read the docs](https://plugins.xenastudios.co/xrewind/)** · **[Install](https://plugins.xenastudios.co/xrewind/install/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What it does

- **Every block, container, kill and session change**, heard through the core's mixins, which cost one check of a field for a kind of change nothing listens for.
- **The inspector**, chat and clicks; a block's whole contents (a chest's items, a sign's text, a banner's patterns) come back with a rollback. Signs being written and commands aren't logged here: these loaders have no event for them.
- **CoreProtect's command syntax:** `/xr lookup u: t: r: a:`, `/xr rollback`, `/xr restore`, with `#preview` first and `/xr undo` after.
- **Rollback that doesn't freeze the server**, a few milliseconds per tick, and one the server stopped carries on as it starts again.
- **You won't feel it running:** nothing touches the database on a game thread, and logging you turn off isn't listened for.
- **Automatic purges** (30 days by default), and `/xrewind forget <player>` for a player's chat, commands and sessions.
- **In your staff's languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Up and running in a minute

1. On Fabric, install Fabric API and Fabric Language Kotlin; on NeoForge or Forge, Kotlin for Forge.
2. Pick the jar for your loader and Minecraft version: one each for Fabric 1.20.1, 1.21.11 and 26.3, NeoForge 1.21.1, 1.21.11 and 26.3, and Forge 1.20.1. Put it in the server's `mods/` and start the server.
3. Its settings are in `config/xrewind/config.yml`, and the settings every Xena mod shares in `config/xena/`. `/xrewind reload` applies a change.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xrewind](https://plugins.xenastudios.co/xrewind/)**

---

## Requirements

- **Fabric** 1.20.1 (Java 17), 1.21.11 (Java 21) or 26.3 (Java 25), with Fabric Loader, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Fabric Language Kotlin](https://www.curseforge.com/minecraft/mc-mods/fabric-language-kotlin).
- **NeoForge** 1.21.1 or 1.21.11 (Java 21), or 26.3 (Java 25), with [Kotlin for Forge](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge).
- **Forge** 1.20.1 (Java 17), with Kotlin for Forge 4.x.
- **On the server only.** Players join with an unmodded client, or any client the server already takes.
- SQLite out of the box (its driver downloaded once on Fabric), or MySQL/MariaDB.

---

## Also on

xRewind also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project.

---

## More from Xena Studios

- **[xBans](https://plugins.xenastudios.co/xbans/)**: Bans, mutes and warnings. Nothing slips through. Checked from memory at every join and chat message, with templates, staff limits, alts and IP bans, and LiteBans' commands.
- **[xBackup](https://plugins.xenastudios.co/xbackup/)**: Backups that cost nothing. Restores you can trust. Only what changed is stored, chunk by chunk, and copied to S3, SFTP, WebDAV or a cloud drive.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xrewind)
