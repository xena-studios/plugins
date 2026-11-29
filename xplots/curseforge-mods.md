![xPlots by Xena Studios. A lime pixel signpost icon and the xPlots name over a stepped horizon in lime, with the headline "Rentable plots, set up in a minute."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xplots/banner.png)

## Rentable plots, set up in a minute.

**xPlots for Fabric, NeoForge and Forge 1.20.1, server-side.** Rentable plots, the box-server staple: select the whole area, say how big each plot is, and confirm. Every plot and every sign is made for you. Install it on the server; players install nothing.

**[Read the docs](https://plugins.xenastudios.co/xplots/)** · **[Install](https://plugins.xenastudios.co/xplots/install/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What it does

- **Setup in a minute:** one selection, with the wand or by typing the corners, becomes a grid of plots with paths between them, outlined in particles before anything changes.
- **Its own regions:** fields are protected through the core's world hooks, with flags for explosions, fire, fluids, pistons and mob griefing.
- **Rent through [xMoney](https://plugins.xenastudios.co/xmoney/), or an item**, paid ahead, renewing itself from the owner's balance with `auto-renew`.
- **Plots come back clean:** each plot is saved when it's made and put back when its rent runs out, a few milliseconds per tick.
- **For players:** click a sign to rent, `/plots` to pay ahead, add members from a menu of heads, buy member slots, go home or give the plot up.
- **With the family:** plot homes in [xTeleport](https://plugins.xenastudios.co/xteleport/), and `/plots rollback` through [xRewind](https://plugins.xenastudios.co/xrewind/), only inside the plot.
- **Worlds are named by their dimension** (`minecraft:overworld`).
- **In your players' languages:** every message, sign and menu in English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Up and running in a minute

1. On Fabric, install Fabric API and Fabric Language Kotlin; on NeoForge or Forge, Kotlin for Forge.
2. Pick the jar for your loader and Minecraft version: one each for Fabric 1.20.1, 1.21.11 and 26.3, NeoForge 1.21.1, 1.21.11 and 26.3, and Forge 1.20.1. Put it in the server's `mods/` and start the server.
3. Its settings are in `config/xplots/config.yml`, and the settings every Xena mod shares in `config/xena/`. `/xplots reload` applies a change.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xplots](https://plugins.xenastudios.co/xplots/)**

---

## Requirements

- **Fabric** 1.20.1 (Java 17), 1.21.11 (Java 21) or 26.3 (Java 25), with Fabric Loader, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Fabric Language Kotlin](https://www.curseforge.com/minecraft/mc-mods/fabric-language-kotlin).
- **NeoForge** 1.21.1 or 1.21.11 (Java 21), or 26.3 (Java 25), with [Kotlin for Forge](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge).
- **Forge** 1.20.1 (Java 17), with Kotlin for Forge 4.x.
- **On the server only.** Players join with an unmodded client, or any client the server already takes.
- xMoney for rent in money (an item currency needs nothing). SQLite out of the box, or MySQL/MariaDB.

---

## Also on

xPlots also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project.

---

## More from Xena Studios

- **[xMoney](https://plugins.xenastudios.co/xmoney/)**: The economy, with a ledger of every change. Balances, `/pay` and `/baltop`, for the other Xena plugins and mods to pay with.
- **[xRewind](https://plugins.xenastudios.co/xrewind/)**: Every change, logged. Any of it, undone. A block logger with rollback, every feature free, with CoreProtect's commands.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xplots)
