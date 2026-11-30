![xMoney by Xena Studios. An emerald pixel coin icon and the xMoney name over a stepped horizon in emerald, with the headline "The economy and Vault, in one plugin."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xmoney/banner.png)

## The economy, with a ledger of every change.

**xMoney for Fabric, NeoForge and Forge 1.20.1, server-side.** Balances, `/pay` and `/baltop`, with a ledger of every change, for other mods to pay with. Install it on the server; players install nothing.

**[Read the docs](https://plugins.xenastudios.co/xmoney/)** · **[Install](https://plugins.xenastudios.co/xmoney/install/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What it does

- **Other mods find it.** On Fabric through Patbox's [Common Economy API](https://github.com/Patbox/common-economy-api), which xMoney carries; on NeoForge and Forge, which have no shared economy API, through xMoney's own API.
- **No money goes missing unexplained.** Every change to every balance is a line in the ledger: who, how much, the balance after, and why. `/eco history` shows it.
- **Amounts that add up.** Money is counted in whole numbers, not floating point, and NaN, negative or enormous amounts are refused.
- **Nothing lost on a crash.** A balance and its ledger line are saved together, in order, by one background writer. Every balance is in memory, so nothing waits on the disk.
- **For players:** `/balance`, `/pay` (with a confirm button for big payments) and `/baltop`, with amounts typed as people type them: `1,000`, `1.5k`, `2m`.
- **For staff:** `/eco give`, `take`, `set`, `reset` and `history`, and `/xmoney status`.
- **Networks (experimental):** servers sharing one MySQL or MariaDB database share balances.
- **In your players' languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Up and running in a minute

1. On Fabric, install Fabric API and Fabric Language Kotlin; on NeoForge or Forge, Kotlin for Forge.
2. Pick the jar for your loader and Minecraft version: one each for Fabric 1.20.1, 1.21.11 and 26.3, NeoForge 1.21.1, 1.21.11 and 26.3, and Forge 1.20.1. Put it in the server's `mods/` and start the server.
3. Its settings are in `config/xmoney/config.yml`, and the settings every Xena mod shares in `config/xena/`. `/xmoney reload` applies a change.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xmoney](https://plugins.xenastudios.co/xmoney/)**

---

## Requirements

- **Fabric** 1.20.1 (Java 17), 1.21.11 (Java 21) or 26.3 (Java 25), with Fabric Loader, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Fabric Language Kotlin](https://www.curseforge.com/minecraft/mc-mods/fabric-language-kotlin).
- **NeoForge** 1.21.1 or 1.21.11 (Java 21), or 26.3 (Java 25), with [Kotlin for Forge](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge).
- **Forge** 1.20.1 (Java 17), with Kotlin for Forge 4.x.
- **On the server only.** Players join with an unmodded client, or any client the server already takes.
- SQLite out of the box (its driver downloaded once on Fabric), or MySQL/MariaDB.

---

## Also on

xMoney also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Hytale (experimental), on its CurseForge Hytale project; and Sponge and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xmoney/download/).

**Licences:** xMoney is GPL-3.0. Its Fabric jars include the [Common Economy API](https://github.com/Patbox/common-economy-api) (LGPL-3.0).

---

---

## More from Xena Studios

- **[xVote](https://plugins.xenastudios.co/xvote/)**: Votes in. Rewards out. A built-in Votifier, rewards per site, streaks and a vote party, paid once even across a network.
- **[xPlots](https://plugins.xenastudios.co/xplots/)**: Rentable plots, set up in a minute. Select an area and every plot and sign is made for you; players rent, add members and pay ahead.
- **[xTeleport](https://plugins.xenastudios.co/xteleport/)**: Every teleport your server needs. Homes, TPA, warps, spawn and random teleport in one plugin, with warmups, cooldowns and costs.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xmoney)
