![xUtilities by Xena Studios. An amber pixel wrench icon and the xUtilities name over a stepped horizon in amber, with the headline "Every command you need. None you don't."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xutilities/banner.png)

## Every command you need. None you don't.

> **Experimental, not yet tried in-game.** xUtilities's Hytale build starts on Hytale's server in our tests and its commands work from the console, but no one has joined a server with it yet: there's no Hytale client we can run in tests. Tell us what you find on [GitHub](https://github.com/xena-studios/plugins/issues).

**xUtilities for Hytale's server.** The small commands a server needs, those whose ideas carry over to Hytale, with every one you don't use switched off.

**[Read the docs](https://plugins.xenastudios.co/xutilities/)** · **[xUtilities on Hytale](https://plugins.xenastudios.co/xutilities/hytale/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What works on Hytale

- **Commands:** `/gamemode` with Hytale's two modes (`/creative` and `/adventure`), `/fly`, `/speed`, `/setrotation`, `/ping`, `/heal`, `/repair`, `/clear`, `/top`, `/back` and your own link commands, like `/discord`.
- **`/back`** remembers deaths, xUtilities' own teleports and those other plugins report through its API: Hytale has no event for a teleport.
- **Not on Hytale**, because the game hasn't the idea: `/survival` and `/spectator`, `/feed`, `/enderchest`, the workstation menus and `/trash`. Each says so when used.
- **Sounds:** give a command a Hytale sound event's id to hear one; the defaults are Minecraft's.
- **In your players' languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Install

Put `xUtilities-Hytale.jar` in the server's `mods/` folder and restart. Its files are in `mods/XenaStudios_xUtilities/`, and the settings every Xena plugin shares in `mods/xena/`. `/xutilities reload` applies a change to its settings.

---

## Requirements

- **Hytale's server**, 0.7.7 or newer: built against that release and checked nightly against its newest pre-release. Hytale is in early access and changes between releases, so an update to Hytale can need an update to xUtilities.
- Nothing else: the jar carries the Kotlin it needs.

---

## Also on

xUtilities also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xUtilities for Fabric & NeoForge); and Sponge and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xutilities/download/).

---

## More from Xena Studios

- **[xTeleport](https://plugins.xenastudios.co/xteleport/)**: Every teleport your server needs. Homes, TPA, warps, spawn and random teleport in one plugin, with warmups, cooldowns and costs.
- **[zChat](https://plugins.xenastudios.co/zchat/)**: Format your chat. Keep it clean. Chat formats per rank, a filter that's hard to dodge, mentions and private messages.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xutilities)
