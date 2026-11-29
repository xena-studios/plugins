![xBackup by Xena Studios. An ice blue pixel safe icon and the xBackup name over a stepped horizon in ice blue, with the headline "Backups that cost nothing. Restores you can trust."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xbackup/banner.png)

## Backups that cost nothing. Restores you can trust.

Most backup plugins zip your whole server every time: slow, big, and a long freeze while they save. **xBackup stores only what changed since the last backup, down to single chunks.** Hourly backups take almost no disk, and the server pauses for milliseconds, on Paper, Folia and Spigot.

**[Read the docs](https://plugins.xenastudios.co/xbackup/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **Every feature free.** No premium version, no early-access builds, nothing behind a Patreon.
- **Only what changed.** Edit one chunk and the next backup stores one chunk, not an 8 MB region file. Everything is stored once, however many backups use it, so a day of hourly backups costs about what changed that day, not 24 copies of the server.
- **You won't feel it running.** Autosave goes off, the worlds are written to disk, xBackup reads what changed, and autosave goes back on. The worlds are read once before that pause, so it covers only what changed since. Hashing, compressing and uploading happen off the server's threads. `/backup status` shows the real pause for every backup.
- **A restore you can trust.** Every file comes back checked against the hash it was saved with. You see what a restore will change before it happens, and it never writes over a running world: it's swapped in on the next start, before any world loads.
- **Databases copied safely.** SQLite databases (block loggers, economies, any plugin's) are copied by SQLite itself, never as raw bytes, and the Xena plugins copy their own between two of their writes, so a backup never holds a half-written database.
- **In your players' languages.** xBackup's messages reach each player in their client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Every change applies on reload**, schedules and remotes included. No restarts.
- **Every Bukkit-family server.** One jar for Paper, Purpur, Folia, Spigot and CraftBukkit from 1.8.8 to the newest (Folia from 1.20.6), on Java 8 or newer.

---

## What it does

- **Backups on a schedule**, every hour by default, counted from the last one so restarts don't reset it, and skipped when nobody has been online.
- **Retention that makes sense:** the newest few, then one an hour for a day, a day for a week, a week for a month and a month for six months. Pin a backup to keep it forever, cap the space backups may use, and always leave free space on the disk.
- **Copies off the server:** a second disk, S3 (AWS, Cloudflare R2, Backblaze B2, Wasabi, MinIO), WebDAV (Nextcloud), SFTP, FTP/FTPS, Google Drive, OneDrive and Dropbox. Only new files are sent, and you can restore straight from a remote.
- **Checked, always:** each backup reads back what it wrote, a share of older data is checked every week, and `/backup verify full` checks everything.
- **Built to survive a crash.** Nothing in a repository is ever changed in place, so a crash, a power cut or a full disk mid-backup leaves every earlier backup whole. A file still being downloaded or saved is left out, never copied half-written.
- **A developer API** for other plugins: run a backup, add a folder, skip a backup during an event.

---

## What your staff get

- `/backup now`, `/backup list` and `/backup status`: back up, see every backup, and see how long the server paused.
- `/backup restore latest world` shows what would change; one click stages it for the next start. Or restore one plugin's folder, or one file.
- `/backup pin`, `/backup prune`, `/backup verify` and `/backup copy <remote>`.
- **From the command line** when the server won't start: `java -jar plugins/xBackup.jar restore latest`, or `--remote offsite` when the disk is gone, on Java 8 or newer, for a Fabric, NeoForge or Forge server's backups too.

Each subcommand has its own permission, `xbackup.<subcommand>`, all op-only until you give them out, so a helper with `xbackup.list` and `xbackup.status` can look without changing anything.

---

## Where it runs

| | |
| --- | --- |
| **Paper, Purpur, Folia** | Paper 1.8.8 and newer, Folia 1.20.6 and newer (worlds written per region), one jar. |
| **Spigot, CraftBukkit** | 1.8.8 to the newest, the same jar: the worlds are saved and xBackup waits, off the server's thread, until the region files stop changing. |

---

## Up and running in a minute

1. Put the jar in `plugins/` and start the server. It backs up every hour into `plugins/xBackup/repository`.
2. Run `/backup now`, then `/backup status`.
3. Add a remote in xBackup's `config.yml`, so a copy lives somewhere else, and run `/xbackup reload`.

**Coming from xBackup 1.x?** Replace the jar and restart. 2.0 reads and writes 1.x's repository byte for byte, so every backup and every remote's copy is used as it is, and there's no new full backup. Your config is carried forward (passwords stay in `secrets.yml`), your edited messages move to `lang/en.yml`, and the old file is kept as `config.yml.bak-v1`. Going back to 1.0.1 is a jar swap and a rename, and 1.0.1 reads 2.0's backups: see [Upgrading from 1.x](https://plugins.xenastudios.co/xbackup/upgrade/). Plugins built on 1.x's developer API need updating to 2.0's.

Full setup, every setting, every remote and how to restore: **[plugins.xenastudios.co/xbackup](https://plugins.xenastudios.co/xbackup/)**

**Requires**

- **Paper, Purpur, Spigot or CraftBukkit** 1.8.8 or newer, on Java 8 or newer; **Folia** 1.20.6 or newer, on Java 21.

---

## Also on

xBackup also runs on Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xBackup for Fabric & NeoForge); and Sponge, from its [download page](https://plugins.xenastudios.co/xbackup/download/).

---

## More from Xena Studios

- **[xRewind](https://plugins.xenastudios.co/xrewind/)**: Every change, logged. Any of it, undone. Its SQLite database is copied by SQLite itself, so a backup never holds a half-written block log.
- **[xPlots](https://plugins.xenastudios.co/xplots/)**: Rentable plots, set up in a minute. Its SQLite database and every plot's saved state, backed up with the rest of the server.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xbackup)
