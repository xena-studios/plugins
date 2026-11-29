![xBans by Xena Studios. A crimson pixel gavel icon and the xBans name over a stepped horizon in crimson, with the headline "Bans, mutes and warnings. Nothing slips through."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xbans/banner.png)

## Bans, mutes and warnings. Nothing slips through.

> **Experimental, not yet tried in-game.** xBans's Hytale build starts on Hytale's server in our tests and its commands work from the console, but no one has joined a server with it yet: there's no Hytale client we can run in tests. Tell us what you find on [GitHub](https://github.com/xena-studios/plugins/issues).

**xBans for Hytale's server.** Bans, mutes, warnings and kicks for Hytale's server, every ban and mute in force checked from memory.

**[Read the docs](https://plugins.xenastudios.co/xbans/)** · **[xBans on Hytale](https://plugins.xenastudios.co/xbans/hytale/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What works on Hytale

- **Bans that hold:** a banned player is refused at Hytale's connection setup, before they're in a world.
- **Mutes** block chat and [zChat](https://plugins.xenastudios.co/zchat/)'s `/msg` and `/reply`. Not `mutes.blocked-commands`: Hytale tells plugins nothing before a command runs.
- **LiteBans' command syntax**, templates and escalation, history, alts, staff limits and IP privacy, as elsewhere.
- **The database:** SQLite, or MySQL shared across servers.
- **In your players' languages**, ban screens included: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Install

Put `xBans-Hytale.jar` in the server's `mods/` folder and restart. Its files are in `mods/XenaStudios_xBans/`, and the settings every Xena plugin shares in `mods/xena/`. Hytale ships no database driver, so SQLite's (or MySQL's) is downloaded once into `mods/xena/libraries/`. `/xbans reload` applies a change to its settings.

---

## Requirements

- **Hytale's server**, 0.7.7 or newer: built against that release and checked nightly against its newest pre-release. Hytale is in early access and changes between releases, so an update to Hytale can need an update to xBans.
- Nothing else: the jar carries the Kotlin it needs.

---

## Also on

xBans also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xBans for Fabric & NeoForge); and Sponge, Velocity, BungeeCord and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xbans/download/).

---

## More from Xena Studios

- **[xUtilities](https://plugins.xenastudios.co/xutilities/)**: Every command you need. None you don't. Gamemodes, fly, heal, `/back`, workstations and your own link commands.
- **[zChat](https://plugins.xenastudios.co/zchat/)**: Format your chat. Keep it clean. Chat formats per rank, a filter that's hard to dodge, mentions and private messages.
- **[xTeleport](https://plugins.xenastudios.co/xteleport/)**: Every teleport your server needs. Homes, TPA, warps, spawn and random teleport in one plugin, with warmups, cooldowns and costs.
- **[xMoney](https://plugins.xenastudios.co/xmoney/)**: The economy, with a ledger of every change. Balances, `/pay` and `/baltop`, for the other Xena plugins and mods to pay with.
- **[xStats](https://plugins.xenastudios.co/xstats/)**: Every player's stats, on your own website. Playtime that leaves out AFK time, leaderboards by day, week and month, placeholders, and a stats site your server hosts itself.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xbans)
