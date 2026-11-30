![xTeleport by Xena Studios. A fuchsia map pin over the ring it lands in, and the xTeleport name over a stepped horizon, with the headline "Every teleport your server needs."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xteleport/banner.png)

## Every teleport your server needs.

**xTeleport for Fabric, NeoForge and Forge 1.20.1, server-side.** Homes, TPA, warps, spawn and random teleport in one small mod, with one config, one look, and any command you don't use switched off. Install it on the server; players install nothing.

**[Read the docs](https://plugins.xenastudios.co/xteleport/)** · **[Install](https://plugins.xenastudios.co/xteleport/install/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What it does

- **The whole set:** `/sethome`, `/home`, `/homes`, `/tpa`, `/tpahere`, `/tpaccept`, `/warp`, `/spawn`, `/rtp` and the rest, each one switchable, renamable and with its own permission.
- **Nobody dies arriving.** A home, warp, spawn or TPA that would land a player in lava, inside blocks or over the void is refused with a message.
- **RTP that doesn't lag.** Minecraft's own chunk system loads and generates each spot off the server thread, one candidate at a time, with a cap on searches at once.
- **Warmups, cooldowns and costs**, the costs through [xMoney](https://plugins.xenastudios.co/xmoney/), taken after the warmup and refunded if a teleport fails.
- **Worlds are dimensions:** `/rtp the_nether`, and `world`, `world_nether` and `world_the_end` name the vanilla three.
- **Works with `/back`:** [xUtilities](https://plugins.xenastudios.co/xutilities/)' `/back` returns from every xTeleport teleport.
- **In your players' languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Up and running in a minute

1. On Fabric, install Fabric API and Fabric Language Kotlin; on NeoForge or Forge, Kotlin for Forge.
2. Pick the jar for your loader and Minecraft version: one each for Fabric 1.20.1, 1.21.11 and 26.3, NeoForge 1.21.1, 1.21.11 and 26.3, and Forge 1.20.1. Put it in the server's `mods/` and start the server.
3. Its settings are in `config/xteleport/config.yml`, and the settings every Xena mod shares in `config/xena/`. `/xteleport reload` applies a change.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xteleport](https://plugins.xenastudios.co/xteleport/)**

---

## Requirements

- **Fabric** 1.20.1 (Java 17), 1.21.11 (Java 21) or 26.3 (Java 25), with Fabric Loader, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Fabric Language Kotlin](https://www.curseforge.com/minecraft/mc-mods/fabric-language-kotlin).
- **NeoForge** 1.21.1 or 1.21.11 (Java 21), or 26.3 (Java 25), with [Kotlin for Forge](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge).
- **Forge** 1.20.1 (Java 17), with Kotlin for Forge 4.x.
- **On the server only.** Players join with an unmodded client, or any client the server already takes.
- SQLite out of the box (its driver downloaded once), or MySQL/MariaDB. xMoney is optional, for teleport costs.

---

## Also on

xTeleport also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Hytale (experimental), on its CurseForge Hytale project; and Sponge and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xteleport/download/).

---

## More from Xena Studios

- **[xUtilities](https://plugins.xenastudios.co/xutilities/)**: Every command you need. None you don't. Gamemodes, fly, heal, `/back`, workstations and your own link commands.
- **[xMoney](https://plugins.xenastudios.co/xmoney/)**: The economy, with a ledger of every change. Balances, `/pay` and `/baltop`, for the other Xena plugins and mods to pay with.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xteleport)
