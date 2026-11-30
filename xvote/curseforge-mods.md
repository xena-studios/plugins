![xVote by Xena Studios. A cobalt pixel icon of a ticked ballot over its box and the xVote name over a stepped horizon in cobalt, with the headline "Votes in. Rewards out."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xvote/banner.png)

## Votes in. Rewards out.

**xVote for Fabric, NeoForge and Forge 1.20.1, server-side.** Receives votes from server lists and rewards players for them, in one mod, paying every vote exactly once, even across a network. Install it on the server; players install nothing.

**[Read the docs](https://plugins.xenastudios.co/xvote/)** · **[Install](https://plugins.xenastudios.co/xvote/install/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What it does

- **A Votifier built in:** v1 and v2, byte for byte as NuVotifier speaks them, on its own threads, with limits that keep floods and slow connections out.
- **Every vote paid once.** Each vote is a row in a ledger; offline players are paid when they join.
- **Rewards your way:** money through [xMoney](https://plugins.xenastudios.co/xmoney/), items through Minecraft's `/give`, sounds through `/playsound`, console commands, messages and broadcasts, with a chance each, on every vote, per site, streaks, every Nth vote and totals, and a vote party.
- **For players:** `/vote` with each site's link and when it opens again, `/vote top`'s leaderboards, and reminders.
- **Networks:** behind Velocity or BungeeCord with xVote on the proxy, votes reach the server through the database they share.
- **In your players' languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Up and running in a minute

1. On Fabric, install Fabric API and Fabric Language Kotlin; on NeoForge or Forge, Kotlin for Forge.
2. Pick the jar for your loader and Minecraft version: one each for Fabric 1.20.1, 1.21.11 and 26.3, NeoForge 1.21.1, 1.21.11 and 26.3, and Forge 1.20.1. Put it in the server's `mods/` and start the server.
3. Its settings are in `config/xvote/config.yml`, and the settings every Xena mod shares in `config/xena/`. `/xvote reload` applies a change.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xvote](https://plugins.xenastudios.co/xvote/)**

---

## Requirements

- **Fabric** 1.20.1 (Java 17), 1.21.11 (Java 21) or 26.3 (Java 25), with Fabric Loader, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Fabric Language Kotlin](https://www.curseforge.com/minecraft/mc-mods/fabric-language-kotlin).
- **NeoForge** 1.21.1 or 1.21.11 (Java 21), or 26.3 (Java 25), with [Kotlin for Forge](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge).
- **Forge** 1.20.1 (Java 17), with Kotlin for Forge 4.x.
- **On the server only.** Players join with an unmodded client, or any client the server already takes.
- A second port for the receiver. xMoney for money rewards. SQLite out of the box, or MySQL/MariaDB.

---

## Also on

xVote also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; and Sponge, Velocity, BungeeCord and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xvote/download/).

---

## More from Xena Studios

- **[xMoney](https://plugins.xenastudios.co/xmoney/)**: The economy, with a ledger of every change. Balances, `/pay` and `/baltop`, for the other Xena plugins and mods to pay with.
- **[xStats](https://plugins.xenastudios.co/xstats/)**: Every player's stats, on your own website. Playtime that leaves out AFK time, leaderboards by day, week and month, placeholders, and a stats site your server hosts itself.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xvote)
