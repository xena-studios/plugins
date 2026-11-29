![xUtilities by Xena Studios. An amber pixel wrench icon and the xUtilities name over a stepped horizon in amber, with the headline "Every command you need. None you don't."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xutilities/banner.png)

## Every command you need. None you don't.

**xUtilities for Fabric, NeoForge and Forge 1.20.1, server-side.** Gamemodes, flight, speed, `/top`, `/back`, heal and feed, inventory tools, workstation menus anywhere, and link commands like `/discord` that you write yourself, with every one you don't use switched off. Install it on the server; players install nothing.

**[Read the docs](https://plugins.xenastudios.co/xutilities/)** · **[Install](https://plugins.xenastudios.co/xutilities/install/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What it does

- **Every command and menu**, as on Paper: `/fly`, `/speed`, `/top`, `/back`, `/heal`, `/feed`, `/repair`, `/clear`, `/enderchest`, `/ping`, `/setrotation`, the gamemodes, and `/craft`, `/anvil`, `/smith`, `/grinder`, `/loom`, `/stonecutter` and `/cartography` with no block placed.
- **Only what you want.** Every command can be turned off, renamed, given its own permission and reworded. A command that's off isn't registered at all.
- **Your own link commands**, like `/vote` or `/rules`, with no code.
- **`/back`** remembers deaths and xUtilities' own teleports, and other mods' when they tell it through the API: these loaders have no event for every teleport.
- **In your players' languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese, each player their own (on Fabric 1.20.1, from their first moments after joining).
- **Every change applies on reload**, `/xu reload`, even turning commands on or off.

---

## Up and running in a minute

1. On Fabric, install Fabric API and Fabric Language Kotlin; on NeoForge or Forge, Kotlin for Forge.
2. Pick the jar for your loader and Minecraft version: one each for Fabric 1.20.1, 1.21.11 and 26.3, NeoForge 1.21.1, 1.21.11 and 26.3, and Forge 1.20.1. Put it in the server's `mods/` and start the server.
3. Its settings are in `config/xutilities/config.yml`, and the settings every Xena mod shares in `config/xena/`. `/xutilities reload` applies a change.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xutilities](https://plugins.xenastudios.co/xutilities/)**

---

## Requirements

- **Fabric** 1.20.1 (Java 17), 1.21.11 (Java 21) or 26.3 (Java 25), with Fabric Loader, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Fabric Language Kotlin](https://www.curseforge.com/minecraft/mc-mods/fabric-language-kotlin).
- **NeoForge** 1.21.1 or 1.21.11 (Java 21), or 26.3 (Java 25), with [Kotlin for Forge](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge).
- **Forge** 1.20.1 (Java 17), with Kotlin for Forge 4.x.
- **On the server only.** Players join with an unmodded client, or any client the server already takes.

---

## Also on

xUtilities also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Hytale (experimental), on its CurseForge Hytale project; and Sponge and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xutilities/download/).

---

## More from Xena Studios

- **[xTeleport](https://plugins.xenastudios.co/xteleport/)**: Every teleport your server needs. Homes, TPA, warps, spawn and random teleport in one plugin, with warmups, cooldowns and costs.
- **[zChat](https://plugins.xenastudios.co/zchat/)**: Format your chat. Keep it clean. Chat formats per rank, a filter that's hard to dodge, mentions and private messages.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xutilities)
