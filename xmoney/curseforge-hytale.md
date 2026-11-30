![xMoney by Xena Studios. An emerald pixel coin icon and the xMoney name over a stepped horizon in emerald, with the headline "The economy and Vault, in one plugin."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xmoney/banner.png)

## The economy, with a ledger of every change.

> **Experimental, not yet tried in-game.** xMoney's Hytale build starts on Hytale's server in our tests and its commands work from the console, but no one has joined a server with it yet: there's no Hytale client we can run in tests. Tell us what you find on [GitHub](https://github.com/xena-studios/plugins/issues).

**xMoney for Hytale's server.** An economy for Hytale's server: balances, `/pay` and `/baltop`, with a ledger of every change.

**[Read the docs](https://plugins.xenastudios.co/xmoney/)** · **[xMoney on Hytale](https://plugins.xenastudios.co/xmoney/hytale/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What works on Hytale

- **Balances, `/balance`, `/pay`, `/baltop` and `/eco`**, with the ledger of every change and `/eco history`.
- **Other plugins** reach the economy through xMoney's own API (`XMoney.api()`), with xMoney named in their `manifest.json`'s dependencies: Hytale has no shared economy service like Vault.
- **The database:** SQLite, or MySQL shared across servers.
- **Moving a server:** `/xmoney import` reads EssentialsX's and CMI's files brought to `mods/Essentials/` and `mods/CMI/`.
- **[zChat](https://plugins.xenastudios.co/zchat/)'s `<balance>` tags** when zChat is on the server too.
- **In your players' languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Install

Put `xMoney-Hytale.jar` in the server's `mods/` folder and restart. Its files are in `mods/XenaStudios_xMoney/`, and the settings every Xena plugin shares in `mods/xena/`. Hytale ships no database driver, so SQLite's (or MySQL's) is downloaded once into `mods/xena/libraries/`. `/xmoney reload` applies a change to its settings.

---

## Requirements

- **Hytale's server**, 0.7.7 or newer: built against that release and checked nightly against its newest pre-release. Hytale is in early access and changes between releases, so an update to Hytale can need an update to xMoney.
- Nothing else: the jar carries the Kotlin it needs.

---

## Also on

xMoney also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xMoney for Fabric & NeoForge); and Sponge and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xmoney/download/).

---

## More from Xena Studios

- **[xTeleport](https://plugins.xenastudios.co/xteleport/)**: Every teleport your server needs. Homes, TPA, warps, spawn and random teleport in one plugin, with warmups, cooldowns and costs.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xmoney)
