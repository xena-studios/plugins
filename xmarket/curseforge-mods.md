![xMarket by Xena Studios. A gold pixel market stall icon and the xMarket name over a stepped horizon in gold, with the headline "A server shop, priced from day one."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xmarket/banner.png)

## A server shop, priced from day one.

**xMarket for Fabric, NeoForge and Forge 1.20.1, server-side.** A server shop with `/sell`, `/sellgui` and `/worth`, and a complete, balanced price list out of the box. Install it on the server; players install nothing.

**[Read the docs](https://plugins.xenastudios.co/xmarket/)** · **[Install](https://plugins.xenastudios.co/xmarket/install/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What it does

- **A price list you don't have to write:** 1,812 items in 16 categories, where every crafted item costs what its recipe does, so nothing can be bought, crafted and sold for a profit. `/shop audit` checks your own edits.
- **Money from** [xMoney](https://plugins.xenastudios.co/xmoney/) on every loader, or on Fabric any mod with the Common Economy API. Or price a category in an item or experience levels, with no economy at all.
- **No dupes by design:** shop menus hold no real items, and `/sellgui`'s chest sells or gives back everything as it closes, a quit or a death included.
- **Edit it in game** with `/shop edit add`, and see what the shop added to or took out of the economy with `/shop stats`.
- **Limits, discounts and sell boosts** by permission, command entries, history and stats.
- **In your players' languages:** every message and menu in English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Up and running in a minute

1. On Fabric, install Fabric API and Fabric Language Kotlin; on NeoForge or Forge, Kotlin for Forge.
2. Pick the jar for your loader and Minecraft version: one each for Fabric 1.20.1, 1.21.11 and 26.3, NeoForge 1.21.1, 1.21.11 and 26.3, and Forge 1.20.1. Put it in the server's `mods/` and start the server.
3. Its settings are in `config/xmarket/config.yml` and its category files in `config/xmarket/shops/`, and the settings every Xena mod shares in `config/xena/`. `/xmarket reload` applies a change.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xmarket](https://plugins.xenastudios.co/xmarket/)**

---

## Requirements

- **Fabric** 1.20.1 (Java 17), 1.21.11 (Java 21) or 26.3 (Java 25), with Fabric Loader, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Fabric Language Kotlin](https://www.curseforge.com/minecraft/mc-mods/fabric-language-kotlin).
- **NeoForge** 1.21.1 or 1.21.11 (Java 21), or 26.3 (Java 25), with [Kotlin for Forge](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge).
- **Forge** 1.20.1 (Java 17), with Kotlin for Forge 4.x.
- **On the server only.** Players join with an unmodded client, or any client the server already takes.
- Something to pay with, as above, unless every category is priced in items or experience. Importing from other shops is for Bukkit plugins, so it's on Bukkit.

---

## Also on

xMarket also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; and Sponge, from its [download page](https://plugins.xenastudios.co/xmarket/download/).

---

## More from Xena Studios

- **[xMoney](https://plugins.xenastudios.co/xmoney/)**: The economy, with a ledger of every change. Balances, `/pay` and `/baltop`, for the other Xena plugins and mods to pay with.
- **[xStats](https://plugins.xenastudios.co/xstats/)**: Every player's stats, on your own website. Playtime that leaves out AFK time, leaderboards by day, week and month, placeholders, and a stats site your server hosts itself.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xmarket)
