![xTeleport by Xena Studios. A fuchsia map pin over the ring it lands in, and the xTeleport name over a stepped horizon, with the headline "Every teleport your server needs."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xteleport/banner.png)

## Every teleport your server needs.

> **Experimental, not yet tried in-game.** xTeleport's Hytale build starts on Hytale's server in our tests and its commands work from the console, but no one has joined a server with it yet: there's no Hytale client we can run in tests. Tell us what you find on [GitHub](https://github.com/xena-studios/plugins/issues).

**xTeleport for Hytale's server.** Homes, TPA, warps, spawn and random teleport for Hytale's server, with one config and one look.

**[Read the docs](https://plugins.xenastudios.co/xteleport/)** · **[xTeleport on Hytale](https://plugins.xenastudios.co/xteleport/hytale/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What works on Hytale

- **Homes, TPA, warps, spawn and `/rtp`**, each command switchable, renamable and with its own permission.
- **Random teleport** loads each spot's column through the world's chunk store and reads it on the world's thread.
- **`world`** is Hytale's default world.
- **Not on Hytale:** the warm-up countdown (no action bar), beds, Minecraft's biomes and a world border plugins read.
- **Costs** through [xMoney](https://plugins.xenastudios.co/xmoney/) when it's on the server.
- **In your players' languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Install

Put `xTeleport-Hytale.jar` in the server's `mods/` folder and restart. Its files are in `mods/XenaStudios_xTeleport/`, and the settings every Xena plugin shares in `mods/xena/`. Hytale ships no database driver, so SQLite's (or MySQL's) is downloaded once into `mods/xena/libraries/`. `/xteleport reload` applies a change to its settings.

---

## Requirements

- **Hytale's server**, 0.7.7 or newer: built against that release and checked nightly against its newest pre-release. Hytale is in early access and changes between releases, so an update to Hytale can need an update to xTeleport.
- Nothing else: the jar carries the Kotlin it needs.

---

## Also on

xTeleport also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xTeleport for Fabric & NeoForge); and Sponge and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xteleport/download/).

---

## More from Xena Studios

- **[xUtilities](https://plugins.xenastudios.co/xutilities/)**: Every command you need. None you don't. Gamemodes, fly, heal, `/back`, workstations and your own link commands.
- **[xMoney](https://plugins.xenastudios.co/xmoney/)**: The economy, with a ledger of every change. Balances, `/pay` and `/baltop`, for the other Xena plugins and mods to pay with.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xteleport)
