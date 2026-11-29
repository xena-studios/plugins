![xPlots by Xena Studios. A lime pixel signpost icon and the xPlots name over a stepped horizon in lime, with the headline "Rentable plots, set up in a minute."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xplots/banner.png)

## Rentable plots, set up in a minute.

Small plots, close together, that players rent with in-game money: the box-server staple. Usually that means a WorldGuard region and a sign for every plot, made by hand. **With xPlots you select the whole area, say how big each plot is, and confirm. Every plot and every sign is made for you**, on Paper, Folia and Spigot.

**[Read the docs](https://plugins.xenastudios.co/xplots/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **Every feature free.** No premium version, no early-access builds, nothing behind a Patreon.
- **Setup in a minute, not an afternoon.** One selection becomes a grid of plots with paths between them. You see it outlined in particles before anything changes, then the signs go up on their own.
- **Plots come back clean.** Each plot is saved when it's made. When its rent runs out or it's abandoned, it's put back exactly as it was, a few milliseconds per tick.
- **No region per plot.** xPlots protects its own fields, with flags for what explosions, fire, fluids, pistons and mobs may do in them. WorldGuard and WorldEdit are used when they're there, never needed.
- **Rent that renews itself.** With `auto-renew`, a plot renews from its owner's balance an hour before it runs out, online or not, charged once even across a crash.
- **Your economy or your own coin.** Rent goes through [xMoney](https://plugins.xenastudios.co/xmoney/) or, on Bukkit, any economy on Vault, or it can take an item instead: match it by material, name and custom model data, so a box server's Coin works as it is.
- **You won't feel it running.** Finding which plot a block is in is a bit of arithmetic, the same for ten plots or ten thousand. There's one timer, set for the next rent to run out, and signs are checked once a minute, only in loaded chunks. With no field yet, nothing runs at all.
- **In your players' languages.** Every message, sign and menu in each player's client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Every change applies on reload**, prices, rent periods, signs and menus included. Only a change of storage waits for a restart.
- **Every Bukkit-family server.** One jar for Paper, Purpur, Folia, Spigot and CraftBukkit from 1.13 to the newest (Folia from 1.20.6), on Java 8 or newer.

---

## What players get

- **Click a free plot's sign to rent it.** A menu shows the price, how long it lasts and how many members it holds first, so nothing gets rented by accident.
- **`/plots`, or click your own sign,** to pay rent ahead (up to a week by default, so a plot is never lost to a missed window), turn renewing on or off, add or remove members from a menu of player heads, buy more member slots, teleport home or abandon the plot.
- **Members** can build, open chests and use doors in the plot. The owner doesn't take up a member slot.
- **Warnings** a day and an hour before the rent runs out, sent when they next join if they were offline.
- **Signs that keep up:** who rents it, how long is left and how many members it has, changing colour when time is short.
- **With the family:** each rented plot is a home in [xTeleport](https://plugins.xenastudios.co/xteleport/)'s `/homes`, and with [xRewind](https://plugins.xenastudios.co/xrewind/), `/plots rollback <player>` undoes what someone did in your plot, and only there.

---

## What your staff get

- `/xplots wand` and `/xplots field create`: a whole field of plots from one selection, with any plot size (`size:5` or `size:5x7`) and path width. `/xplots select` takes a WorldEdit selection.
- **Fields** are groups of plots that share a price, rent period, member slots, reset setting and flags. A VIP field is just another field with a higher price.
- `/xplots plot create` for a single plot that doesn't fit the grid, and sneak-click with the wand to move a sign or open a plot's staff menu.
- `/xplots plot evict`, `reset`, `setowner`, `addmember`, `removemember` and `rollback`, all tab-completed with plot names like `box-12`.
- `xplots.bypass` to build anywhere, and `xplots.limit.<n>` to let a rank rent more than one plot at a time.
- **PlaceholderAPI:** `%xplots_owned%`, `%xplots_time_left%`, `%xplots_plot%`, `%xplots_plot_owner%`.
- **A developer API**, xPlots' first: fields, plots, renting and members behind cancellable events, price modifiers and access rules.

---

## Where it runs

| | |
| --- | --- |
| **Paper, Purpur** | 1.13 and newer, one jar: everything. Chunks load off the server thread to save and put back plots. |
| **Folia** | 1.20.6 and newer, the same jar: everything, each sign and each plot's reset on its own region's thread. WorldGuard doesn't run on Folia, so xPlots protects its fields alone there. |
| **Spigot, CraftBukkit** | 1.13 to the newest, the same jar: everything. Chunks load on the server thread. |

---

## Up and running in a minute

1. Put the jar in `plugins/` and start the server. Plots are kept in SQLite in its own folder, with nothing to set up.
2. Run `/xplots wand` and click two opposite corners of the plot area. The height of your selection is how high players can build.
3. Run `/xplots field create box size:5 path:2`, check the outline, and `/xplots confirm`.

Then set prices, rent periods and member slots in xPlots' `config.yml` (`plugins/xPlots/`), or per field with `/xplots field set`.

**Coming from xPlots 1.x?** Replace the jar and restart. Your fields, plots, rents, members, signs and saved blocks are read as they are; your config is carried forward (1.x's `currency.type: vault` still works), your edited messages, sign lines and menu texts move to `lang/en.yml`, and the old file is kept as `config.yml.bak-v1`. Going back to 1.0.2 is a jar swap and a rename, and it reads the database again: see [Upgrading from 1.x](https://plugins.xenastudios.co/xplots/upgrade/).

Full setup, every setting and every permission: **[plugins.xenastudios.co/xplots](https://plugins.xenastudios.co/xplots/)**

**Requires**

- **Paper, Purpur, Spigot or CraftBukkit** 1.13 or newer, on Java 8 or newer; **Folia** 1.20.6 or newer, on Java 21. To pay rent with money, xMoney or Vault with an economy plugin (not needed for item currency). WorldGuard, WorldEdit and PlaceholderAPI are optional.
- SQLite out of the box, or MySQL/MariaDB.

---

## Also on

xPlots also runs on Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xPlots for Fabric & NeoForge).

---

## More from Xena Studios

- **[xMoney](https://plugins.xenastudios.co/xmoney/)**: The economy and Vault, in one plugin. Rent paid through Vault, with no Vault.jar installed.
- **[xRewind](https://plugins.xenastudios.co/xrewind/)**: Every change, logged. Any of it, undone. See who placed or broke what on a plot, and put it back.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xplots)
