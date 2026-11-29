![xMoney by Xena Studios. An emerald pixel coin icon and the xMoney name over a stepped horizon in emerald, with the headline "The economy and Vault, in one plugin."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xmoney/banner.png)

## The economy and Vault, in one plugin.

A shop, jobs or vote plugin that pays money usually needs two plugins: Vault, which is only the go-between, and an economy plugin behind it. **xMoney is both: plugins written for Vault or VaultUnlocked find it, and the money, with no Vault jar installed.** Balances, `/pay` and `/baltop`, with a ledger of every change, on Paper, Folia and Spigot.

**[Read the docs](https://plugins.xenastudios.co/xmoney/)** · **[Switching to xMoney](https://plugins.xenastudios.co/xmoney/switching/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **Every feature free.** No premium version, no early-access builds, nothing behind a Patreon.
- **One jar instead of two.** xMoney carries Vault's API and VaultUnlocked's and answers both. Plugins that depend on Vault load and work as they always have. Checked on real servers with ChestShop, EconomyShopGUI and LuckPerms.
- **No money goes missing unexplained.** Every change to every balance is a line in the ledger: who, how much, the balance after, and why ("ChestShop", "paid Alex", "given by Steve"). After a dupe, you can see exactly what happened.
- **You won't feel it running.** Every balance is in memory, so a shop asking about an offline player never waits on the disk. Changes are saved by one background thread as they happen, with no timer, and the ledger line and the balance always together, even after a crash.
- **Amounts that add up.** Money is counted in whole numbers, not floating point: 0.1 + 0.2 is exactly 0.30, and NaN, negative or enormous amounts from badly behaved plugins are refused, never turned into money.
- **In your players' languages.** xMoney's messages reach each player in their client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Every change applies on reload**, except where balances are kept, which takes a restart.
- **Every Bukkit-family server.** One jar for Paper, Purpur, Folia, Spigot and CraftBukkit from 1.8.8 to the newest (Folia from 1.20.6), on Java 8 or newer.
- **Easy to switch to.** One command brings your balances from EssentialsX, CMI, or whatever economy plugin is registered with Vault now, with a dry run that shows the total first.

---

## What players get

- `/balance`, `/pay` (with a confirm button for big payments) and `/baltop`, for players online or not.
- Amounts typed the way people type them: `250`, `1,000`, `12.5`, `1.5k`, `2m`.
- Your currency's name, symbol, decimals and format, which every plugin that asks for them shows too.

---

## What your staff get

- `/eco give`, `take`, `set`, `reset` and `history`: every change to a player's balance, newest first, with why.
- `/xmoney status` to check that saving is keeping up.
- **PlaceholderAPI:** `%xmoney_balance%` (formatted, raw or short like `1.2k`) and the top 100 by rank, answered from memory. In [zChat](https://plugins.xenastudios.co/zchat/)'s formats, `<balance>` works everywhere.
- **Networks (experimental):** servers sharing one MySQL or MariaDB database share balances, and can never spend the same money twice.

`/balance`, `/pay` and `/baltop` are for everyone. The rest has its own permission, op-only until you give it out.

---

## Where it runs

| | How other plugins find the money |
| --- | --- |
| **Paper, Purpur, Folia, Spigot 1.15.2+** | Through Vault's and VaultUnlocked's APIs, which xMoney carries: don't install Vault or VaultUnlocked beside it. Folia from 1.20.6. |
| **Spigot and CraftBukkit 1.8.8 to 1.15.1** | Through Vault too, but there the server can't let a plugin stand in for another: put [Vault.jar](https://www.spigotmc.org/resources/vault.34315/) beside xMoney, and every plugin finds xMoney's economy. |

---

## Up and running in a minute

1. Remove Vault or VaultUnlocked (below Spigot 1.15.2, keep Vault.jar). Put the jar in `plugins/` and start the server. Balances are kept in SQLite in its own folder, with nothing to set up.
2. Set your currency's name, symbol and decimals in xMoney's `config.yml` (`plugins/xMoney/`), and `/xmoney reload`.
3. Give your staff the permissions they need: `xmoney.eco` and its parts, such as `xmoney.eco.give`.

**Coming from EssentialsX or CMI?** Keep it installed for now and run `/xmoney import essentials` (or `cmi`, or `vault` for any other economy plugin). Check the count and the total, then add `confirm`, and remove the old plugin.

**Coming from xMoney 1.x?** Replace the jar and restart. Your balances and ledger are read as they are, with nothing converted; your config is carried forward, your edited messages move to `lang/en.yml` (so players keep seeing your words), and the old file is kept as `config.yml.bak-v1`. Going back to 1.0.1 is a jar swap and a rename, and it reads every change 2.0 made: see [Upgrading from 1.x](https://plugins.xenastudios.co/xmoney/upgrade/). Plugins that use Vault need nothing; plugins built on 1.x's own developer API need updating to 2.0's.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xmoney](https://plugins.xenastudios.co/xmoney/)**

**Requires**

- **Paper, Purpur, Spigot or CraftBukkit** 1.8.8 or newer, on Java 8 or newer; **Folia** 1.20.6 or newer, on Java 21. Vault.jar only below 1.15.2, never on Paper or Folia. PlaceholderAPI is optional.
- SQLite out of the box, or MySQL/MariaDB.

**Licences:** xMoney is GPL-3.0. Its Bukkit jar includes the classes of [VaultUnlockedAPI](https://github.com/TheNewEconomy/VaultUnlockedAPI) 2.20, with [Vault's API](https://github.com/MilkBowl/VaultAPI), unmodified, under the LGPL-3.0; the licence texts are in the jar.

---

## Also on

xMoney also runs on Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xMoney for Fabric & NeoForge); Hytale (experimental), on its CurseForge Hytale project; and Sponge and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xmoney/download/).

---

## More from Xena Studios

- **[xVote](https://plugins.xenastudios.co/xvote/)**: Votes in. Rewards out. Pays vote rewards into xMoney balances through Vault.
- **[xPlots](https://plugins.xenastudios.co/xplots/)**: Rentable plots, set up in a minute. Plots players rent with xMoney, through Vault.
- **[xTeleport](https://plugins.xenastudios.co/xteleport/)**: Every teleport your server needs. Teleport costs, taken from xMoney balances through Vault.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xmoney)
