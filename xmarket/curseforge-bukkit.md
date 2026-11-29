![xMarket by Xena Studios. A gold pixel market stall icon and the xMarket name over a stepped horizon in gold, with the headline "A server shop, priced from day one."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xmarket/banner.png)

## A server shop, priced from day one.

Players want to buy and sell. Owners want a shop that doesn't take a week of price lists and doesn't leak money through a crafting loop. **xMarket is a server shop with `/sell`, `/sellgui` and `/worth`, and a complete, balanced price list out of the box**, on Paper, Folia and Spigot.

**[Read the docs](https://plugins.xenastudios.co/xmarket/)** · **[Switching from EconomyShopGUI or ShopGUI+](https://plugins.xenastudios.co/xmarket/switching/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **A price list you don't have to write.** Every item a survival player can get, 1,812 of them in 16 categories, potions and enchanted books by type. Raw materials have hand-set prices; every crafted item costs what its recipe does, so nothing can be bought, crafted and sold for a profit. That's tested for every recipe of every supported version, and `/shop audit` checks your own edits the same way.
- **Every feature free.** Items with their full data, command entries (ranks, kits, keys), item and experience currencies, limits per player or for the whole server, discounts and sell boosts by permission, requirements through PlaceholderAPI, history and stats. No premium version.
- **Works out of the box.** Install it with [xMoney](https://plugins.xenastudios.co/xmoney/), or any economy your server already has, and `/shop` works. No economy at all? Price a category in diamonds or experience levels.
- **No dupes by design.** Shop menus hold no real items. Buying takes the money, then makes the items; selling takes the items, then pays, and gives them back if the payment fails. `/sellgui`'s chest sells or gives back everything as it closes, a quit or a death included.
- **Edit it in game.** `/shop edit add` adds the item in your hand, with all its data. The files stay readable, one per category.
- **Tune the economy.** `/shop stats` says how much the shop added to or took out of the economy this week, and what sold most. One `multiplier` scales every price.
- **You won't feel it running.** No repeating tasks; prices and limits answered from memory; history written off the game's threads; Folia's regions respected.
- **In your players' languages.** Every message and menu in each player's client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Every Bukkit-family server.** One jar for Paper, Purpur, Folia, Spigot and CraftBukkit from 1.8.8 to the newest (Folia from 1.20.6), on Java 8 or newer.
- **Easy to switch to.** `/xmarket import` reads EconomyShopGUI's and ShopGUI+'s shops and EssentialsX's worth.yml, with a dry run first.

---

## Commands

- **Players:** `/shop [category]`, `/shop buy <item> [amount]`, `/sell hand|all|<item>`, `/sellgui` and `/worth [item]`.
- **Staff:** `/shop history [player]`, `/shop stats`, `/shop audit` and `/shop edit`, and `/xmarket reload | debug | import | forget`.

Every command can be renamed, given aliases or turned off, and each has its own permission.

---

## Where it runs

| | Money from |
| --- | --- |
| **Paper, Purpur, Folia, Spigot, CraftBukkit** | 1.8.8 to the newest (Folia from 1.20.6), one jar: xMoney, or Vault and any economy plugin. |

---

## Up and running in a minute

1. Put the jar in `plugins/`, beside your economy, and start the server.
2. Run `/shop`: the whole price list is there.
3. Change prices in xMarket's category files (`plugins/xMarket/shops/`) or with `/shop edit`, check them with `/shop audit`, and `/xmarket reload`.

**Coming from EconomyShopGUI, ShopGUI+ or EssentialsX's worth?** Leave its folder in `plugins/` and run `/xmarket import economyshopgui --dry-run` (or `shopguiplus`, or `essentials`), then the same without `--dry-run`: each of its sections becomes an xMarket category beside the default ones. These are Bukkit plugins, so the import is on Bukkit.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xmarket](https://plugins.xenastudios.co/xmarket/)**

**Requires**

- **Paper, Purpur, Spigot or CraftBukkit** 1.8.8 or newer, on Java 8 or newer; **Folia** 1.20.6 or newer, on Java 21. PlaceholderAPI is optional, for entries' requirements.
- Something to pay with, as above, unless every category is priced in items or experience.

---

## Also on

xMarket also runs on Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xMarket for Fabric & NeoForge); and Sponge, from its [download page](https://plugins.xenastudios.co/xmarket/download/).

---

## More from Xena Studios

- **[xMoney](https://plugins.xenastudios.co/xmoney/)**: The economy and Vault, in one plugin. The economy behind the shop, with every purchase and sale a line in its ledger.
- **[xStats](https://plugins.xenastudios.co/xstats/)**: Every player's stats, on your own website. Items bought from and sold to the market as stats, on leaderboards and your stats website.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xmarket)
