![xStats by Xena Studios. A green pixel podium icon and the xStats name over a stepped horizon in green, with the headline "Every player's stats, on your own website."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xstats/banner.png)

## Every player's stats, on your own website.

> **Experimental, not yet tried in-game.** xStats's Hytale build starts on Hytale's server in our tests and its commands work from the console, but no one has joined a server with it yet: there's no Hytale client we can run in tests. Tell us what you find on [GitHub](https://github.com/xena-studios/plugins/issues).

**xStats for Hytale's server.** Playtime, sessions, leaderboards and a stats website your server hosts itself, for Hytale's server.

**[Read the docs](https://plugins.xenastudios.co/xstats/)** · **[xStats on Hytale](https://plugins.xenastudios.co/xstats/hytale/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What works on Hytale

- **Playtime, sessions and AFK time**, and the Xena plugins' stats on the server: xMoney's balance and earnings, xBans' punishments, xTeleport's teleports, zChat's messages.
- **Daily, weekly and monthly leaderboards**, `/stats`, and the [website](https://plugins.xenastudios.co/xstats/website/) with its API.
- **The database:** SQLite, or MySQL shared across servers.
- **Not on Hytale:** Minecraft's own stats (Hytale keeps no such counters for plugins, so take them out of `stats`), boards in the world and placeholders.
- **In your players' languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Install

Put `xStats-Hytale.jar` in the server's `mods/` folder and restart. Its files are in `mods/XenaStudios_xStats/`, and the settings every Xena plugin shares in `mods/xena/`. Hytale ships no database driver, so SQLite's (or MySQL's) is downloaded once into `mods/xena/libraries/`. `/xstats reload` applies a change to its settings.

---

## Requirements

- **Hytale's server**, 0.7.7 or newer: built against that release and checked nightly against its newest pre-release. Hytale is in early access and changes between releases, so an update to Hytale can need an update to xStats.
- Nothing else: the jar carries the Kotlin it needs.

---

## Also on

xStats also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xStats for Fabric & NeoForge); and Sponge, Velocity and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xstats/download/).

---

## More from Xena Studios

- **[xMoney](https://plugins.xenastudios.co/xmoney/)**: The economy, with a ledger of every change. Balances, `/pay` and `/baltop`, for the other Xena plugins and mods to pay with.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xstats)
