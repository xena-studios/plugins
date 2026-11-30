![xBackup by Xena Studios. An ice blue pixel safe icon and the xBackup name over a stepped horizon in ice blue, with the headline "Backups that cost nothing. Restores you can trust."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xbackup/banner.png)

## Backups that cost nothing. Restores you can trust.

**xBackup for Fabric, NeoForge and Forge 1.20.1, server-side.** Incremental backups that store only what changed since the last one, down to single chunks, copied off-site and restored safely. Install it on the server; players install nothing.

**[Read the docs](https://plugins.xenastudios.co/xbackup/)** · **[Install](https://plugins.xenastudios.co/xbackup/install/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What it does

- **Only what changed.** Edit one chunk and the next backup stores one chunk. Everything is stored once, however many backups use it.
- **A short, exact pause:** saving off and the worlds flushed, as `/save-off` and `/save-all flush` do, then saving back on. Hashing, compressing and uploading happen off the server's threads; `/backup status` shows the real pause.
- **A restore you can trust:** every file checked against the hash it was saved with, a preview of what changes, and the restore swapped in on the next start, before any world loads.
- **Copies off the server:** a second disk, S3, WebDAV, SFTP, FTP/FTPS, Google Drive, OneDrive and Dropbox.
- **Retention that makes sense**, pins, a space cap, and checks: each backup reads back what it wrote.
- **From the command line** when the server won't start: `java -jar` on xBackup's jar restores a Fabric, NeoForge or Forge server's backups, on Java 8 or newer.
- **In your players' languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Up and running in a minute

1. On Fabric, install Fabric API and Fabric Language Kotlin; on NeoForge or Forge, Kotlin for Forge.
2. Pick the jar for your loader and Minecraft version: one each for Fabric 1.20.1, 1.21.11 and 26.3, NeoForge 1.21.1, 1.21.11 and 26.3, and Forge 1.20.1. Put it in the server's `mods/` and start the server.
3. Its settings are in `config/xbackup/config.yml`, and the settings every Xena mod shares in `config/xena/`. `/xbackup reload` applies a change.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xbackup](https://plugins.xenastudios.co/xbackup/)**

---

## Requirements

- **Fabric** 1.20.1 (Java 17), 1.21.11 (Java 21) or 26.3 (Java 25), with Fabric Loader, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Fabric Language Kotlin](https://www.curseforge.com/minecraft/mc-mods/fabric-language-kotlin).
- **NeoForge** 1.21.1 or 1.21.11 (Java 21), or 26.3 (Java 25), with [Kotlin for Forge](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge).
- **Forge** 1.20.1 (Java 17), with Kotlin for Forge 4.x.
- **On the server only.** Players join with an unmodded client, or any client the server already takes.
- The repository is `config/xbackup/repository` unless you move it, ideally to a second disk.

---

## Also on

xBackup also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; and Sponge, from its [download page](https://plugins.xenastudios.co/xbackup/download/).

---

## More from Xena Studios

- **[xRewind](https://plugins.xenastudios.co/xrewind/)**: Every change, logged. Any of it, undone. A block logger with rollback, every feature free, with CoreProtect's commands.
- **[xPlots](https://plugins.xenastudios.co/xplots/)**: Rentable plots, set up in a minute. Select an area and every plot and sign is made for you; players rent, add members and pay ahead.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xbackup)
