![xBans by Xena Studios. A crimson pixel gavel icon and the xBans name over a stepped horizon in crimson, with the headline "Bans, mutes and warnings. Nothing slips through."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xbans/banner.png)

## Bans, mutes and warnings. Nothing slips through.

**xBans for Fabric, NeoForge and Forge 1.20.1, server-side.** Bans, temporary and IP bans, mutes, warnings and kicks, with history, alts, templates and staff limits, every ban and mute in force checked from memory. Install it on the server; players install nothing.

**[Read the docs](https://plugins.xenastudios.co/xbans/)** · **[Install](https://plugins.xenastudios.co/xbans/install/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What it does

- **Bans that hold.** Every ban and mute in force is kept in memory and loaded before anyone can join, so the login check never waits on the database. A banned player is refused at login.
- **Mutes** block chat, Minecraft's `/me` and `/say`, and [zChat](https://plugins.xenastudios.co/zchat/)'s `/msg` and `/reply`. These loaders have no event before other commands run, nor for signs, books or anvils, so the rest of the mute settings is Bukkit's.
- **LiteBans' command syntax:** `/ban Steve -s 7d Hacking`, `/tempmute Alex 1d2h`, `/unban #123`, so staff habits carry over.
- **Templates and escalation:** `/ban Steve hacking` gives 7 days, then 30, then permanent.
- **Nothing is ever deleted.** An unban is recorded beside the ban, with who, when and why.
- **Lookups:** `/history`, `/staffhistory`, `/checkban`, `/warnings`, `/banlist`, `/alts` and `/iphistory`, clickable and paged; staff limits by weight.
- **Networks:** servers sharing one MySQL or MariaDB database share every ban and mute, and network mode takes a banned player off the others within seconds.
- **IP privacy:** IPs stored as salted hashes, or not at all.
- **In your players' languages**, ban screens included: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Up and running in a minute

1. On Fabric, install Fabric API and Fabric Language Kotlin; on NeoForge or Forge, Kotlin for Forge.
2. Pick the jar for your loader and Minecraft version: one each for Fabric 1.20.1, 1.21.11 and 26.3, NeoForge 1.21.1, 1.21.11 and 26.3, and Forge 1.20.1. Put it in the server's `mods/` and start the server.
3. Its settings are in `config/xbans/config.yml`, and the settings every Xena mod shares in `config/xena/`. `/xbans reload` applies a change.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xbans](https://plugins.xenastudios.co/xbans/)**

---

## Requirements

- **Fabric** 1.20.1 (Java 17), 1.21.11 (Java 21) or 26.3 (Java 25), with Fabric Loader, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Fabric Language Kotlin](https://www.curseforge.com/minecraft/mc-mods/fabric-language-kotlin).
- **NeoForge** 1.21.1 or 1.21.11 (Java 21), or 26.3 (Java 25), with [Kotlin for Forge](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge).
- **Forge** 1.20.1 (Java 17), with Kotlin for Forge 4.x.
- **On the server only.** Players join with an unmodded client, or any client the server already takes.
- SQLite out of the box (its driver downloaded once on Fabric), or MySQL/MariaDB.

---

## Also on

xBans also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Hytale (experimental), on its CurseForge Hytale project; and Sponge, Velocity, BungeeCord and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xbans/download/).

---

## More from Xena Studios

- **[xRewind](https://plugins.xenastudios.co/xrewind/)**: Every change, logged. Any of it, undone. A block logger with rollback, every feature free, with CoreProtect's commands.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xbans)
