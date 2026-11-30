![xStats by Xena Studios. A green pixel podium icon and the xStats name over a stepped horizon in green, with the headline "Every player's stats, on your own website."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xstats/banner.png)

## Every player's stats, on your own website.

**xStats for Fabric, NeoForge and Forge 1.20.1, server-side.** Player stats, leaderboards and a stats website your server hosts itself, with nothing to sign in to. Install it on the server; players install nothing.

**[Read the docs](https://plugins.xenastudios.co/xstats/)** · **[Install](https://plugins.xenastudios.co/xstats/install/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What it does

- **Minecraft's own stats**, playtime that leaves out AFK time, and sessions, read from the counters the server already keeps: one save every five minutes is its only repeating task.
- **History from day one:** on first start it reads every player's stats from the world's own files.
- **Leaderboards by day, week, month and all time**, in `/leaderboard` and as boards in the world (Minecraft's text displays).
- **A website, built in:** player search, profiles with 30-day charts, leaderboards and server totals, in your server's name, logo and colours, with a documented JSON API.
- **Placeholders on Fabric** through [Text Placeholder API](https://modrinth.com/mod/placeholder-api) when it's installed: `%xstats:stat kills_monthly%` and the rest, and its values as stats. NeoForge and Forge have no placeholders.
- **The family's stats**, with nothing to set up: xMoney's earnings, xVote's votes, xBans' punishments, xTeleport's teleports and the rest.
- **Private when players want:** `/stats private` takes a player off the website. No IP addresses are stored.
- **In your players' languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Up and running in a minute

1. On Fabric, install Fabric API and Fabric Language Kotlin; on NeoForge or Forge, Kotlin for Forge.
2. Pick the jar for your loader and Minecraft version: one each for Fabric 1.20.1, 1.21.11 and 26.3, NeoForge 1.21.1, 1.21.11 and 26.3, and Forge 1.20.1. Put it in the server's `mods/` and start the server.
3. Its settings are in `config/xstats/config.yml`, and the settings every Xena mod shares in `config/xena/`. `/xstats reload` applies a change.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xstats](https://plugins.xenastudios.co/xstats/)**

---

## Requirements

- **Fabric** 1.20.1 (Java 17), 1.21.11 (Java 21) or 26.3 (Java 25), with Fabric Loader, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Fabric Language Kotlin](https://www.curseforge.com/minecraft/mc-mods/fabric-language-kotlin).
- **NeoForge** 1.21.1 or 1.21.11 (Java 21), or 26.3 (Java 25), with [Kotlin for Forge](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge).
- **Forge** 1.20.1 (Java 17), with Kotlin for Forge 4.x.
- **On the server only.** Players join with an unmodded client, or any client the server already takes.
- SQLite out of the box (its driver downloaded once on Fabric), or MySQL/MariaDB. Text Placeholder API is optional, on Fabric.

---

## Also on

xStats also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Hytale (experimental), on its CurseForge Hytale project; and Sponge, Velocity and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xstats/download/).

---

## More from Xena Studios

- **[xVote](https://plugins.xenastudios.co/xvote/)**: Votes in. Rewards out. A built-in Votifier, rewards per site, streaks and a vote party, paid once even across a network.
- **[xMoney](https://plugins.xenastudios.co/xmoney/)**: The economy, with a ledger of every change. Balances, `/pay` and `/baltop`, for the other Xena plugins and mods to pay with.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xstats)
