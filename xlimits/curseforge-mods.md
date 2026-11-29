![xLimits by Xena Studios. A cyan pixel gauge icon and the xLimits name over a stepped horizon in cyan, with the headline "Cap every farm. Delete nothing."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xlimits/banner.png)

## Cap every farm. Delete nothing.

**xLimits for Fabric, NeoForge and Forge 1.20.1, server-side.** Entity and block limits per chunk that refuse what's new and remove nothing, crammed farms slowed instead of wiped, and the busiest chunks shown to staff. Install it on the server; players install nothing.

**[Read the docs](https://plugins.xenastudios.co/xlimits/)** · **[Install](https://plugins.xenastudios.co/xlimits/install/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What it does

- **Caps per chunk that remove nothing:** animals, monsters, villagers, vehicles, armour stands, item frames, or any type, and blocks such as hoppers and spawners. Past a cap, new ones don't come, and the player is told why.
- **Crammed farms slowed, not killed:** no collisions past a threshold, back to normal as the farm empties.
- **Pets** capped per player.
- **Find the problem:** `/xlimits here`, `/xlimits top` and `/xlimits near`, and staff alerts with a teleport.
- **A way back:** `/xlimits restore` puts every slowed mob back.
- **No repeating tasks, no database**, and listeners only for what's on.
- **Bukkit's only:** redstone clocks, TNT, falling blocks and portals, and per-mob `no-ai` and `no-breeding`, which these loaders have no events for. Load profiles read players online only.
- **In your players' languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Up and running in a minute

1. On Fabric, install Fabric API and Fabric Language Kotlin; on NeoForge or Forge, Kotlin for Forge.
2. Pick the jar for your loader and Minecraft version: one each for Fabric 1.20.1, 1.21.11 and 26.3, NeoForge 1.21.1, 1.21.11 and 26.3, and Forge 1.20.1. Put it in the server's `mods/` and start the server.
3. Its settings are in `config/xlimits/config.yml`, and the settings every Xena mod shares in `config/xena/`. `/xlimits reload` applies a change.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xlimits](https://plugins.xenastudios.co/xlimits/)**

---

## Requirements

- **Fabric** 1.20.1 (Java 17), 1.21.11 (Java 21) or 26.3 (Java 25), with Fabric Loader, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Fabric Language Kotlin](https://www.curseforge.com/minecraft/mc-mods/fabric-language-kotlin).
- **NeoForge** 1.21.1 or 1.21.11 (Java 21), or 26.3 (Java 25), with [Kotlin for Forge](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge).
- **Forge** 1.20.1 (Java 17), with Kotlin for Forge 4.x.
- **On the server only.** Players join with an unmodded client, or any client the server already takes.

---

## Also on

xLimits also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project.

---

## More from Xena Studios

- **[xRewind](https://plugins.xenastudios.co/xrewind/)**: Every change, logged. Any of it, undone. A block logger with rollback, every feature free, with CoreProtect's commands.
- **[xBackup](https://plugins.xenastudios.co/xbackup/)**: Backups that cost nothing. Restores you can trust. Only what changed is stored, chunk by chunk, and copied to S3, SFTP, WebDAV or a cloud drive.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xlimits)
