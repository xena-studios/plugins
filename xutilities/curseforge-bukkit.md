![xUtilities by Xena Studios. An amber pixel wrench icon and the xUtilities name over a stepped horizon in amber, with the headline "Every command you need. None you don't."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xutilities/banner.png)

## Every command you need. None you don't.

Your players want `/fly`, `/back`, `/craft` and a link to your Discord. Your staff want `/gamemode`, `/heal` and `/clear`. **xUtilities gives you the ones you need, and lets you switch off every one you don't.** Drop it on your lobby, your survival server and your minigames alike.

**[Read the docs](https://plugins.xenastudios.co/xutilities/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **Every feature free.** No premium version, no early-access builds, nothing behind a Patreon.
- **Only what you want.** Every command can be turned off, renamed, given its own permission and reworded. A command that's off isn't registered at all, so it's gone from tab completion and another plugin can have its name.
- **You won't feel it running.** Nothing runs on a timer but the daily update check and bStats, and you can turn both off. `/back`'s listener exists only while `/back` is on.
- **It doesn't stop over a typo.** A bad value in the config falls back to its default with a warning in the console. xUtilities never stops over config.
- **Your words, your colours.** Every message is MiniMessage, and one theme restyles them all at once, shared with every other Xena plugin unless you give xUtilities its own.
- **In your players' languages.** Each player reads xUtilities in their own client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Every change applies on reload**, even turning commands on or off and adding link commands. No restarts.
- **Every Bukkit-family server.** One jar for Paper, Purpur, Folia, Spigot and CraftBukkit from 1.8.8 to the newest (Folia from 1.20.6), on Java 8 or newer.

---

## What players get

**Get around:** `/fly` · `/speed` · `/top` to the highest block above you · `/back` to where you were before your last teleport, or where you died.

**Workstations anywhere:** `/craft` · `/anvil` · `/smith` · `/grinder` · `/loom` · `/stonecutter` · `/cartography` open the real menus with no block placed, and `/trash` gets rid of junk.

**Stay alive:** `/heal` · `/feed` · `/repair` (or `/repair all`) · `/enderchest`.

**Your links, one command away:** `/discord`, `/store` and `/website` come ready to fill in, and you can add your own, like `/vote` or `/rules`, with no code:

    info-commands:
      vote:
        aliases: ["votes"]
        message: "<prefix>Vote for us: <click:open_url:'https://example.com/vote'><highlight><underlined>example.com/vote"

---

## What your staff get

- `/gamemode`, plus `/survival` `/creative` `/adventure` `/spectator` (or `/gms` `/gmc` `/gma` `/gmsp`). Giving a rank `/gamemode` doesn't give it creative: each mode needs its own permission.
- `/clear`, `/ping` and `/setrotation`.
- `/fly`, `/speed`, `/heal`, `/feed`, `/repair`, `/clear`, `/enderchest`, `/setrotation` and `/ping` work on other players too, with a separate `.others` permission.
- `/xu reload`, `/xu info`, which shows which commands are on and any config problems, and `/xu debug`, a report to share when you ask for help.

Every command has its own permission, op-only until you give it out. `/ping` and your link commands work for everyone.

---

## Where it runs

| | |
| --- | --- |
| **Paper, Purpur, Spigot, CraftBukkit** | 1.8.8 to the newest, one jar. The workstation menus other than `/craft` need Paper 1.14 or Spigot 1.21.4, and `/ping` Paper or Spigot 1.17; on older servers they say so instead of failing. |
| **Folia** | 1.20.6 and newer, the same jar. |

---

## Up and running in a minute

1. Put the jar in `plugins/`, and start the server.
2. Put your own links in xUtilities' `config.yml` (`plugins/xUtilities/`), switch off anything you don't need, and run `/xu reload`.
3. Give your ranks their permissions, such as `xutilities.command.fly` and `xutilities.command.back`.

**Coming from xUtilities 2.x?** Replace the jar and restart. Your config is carried forward, your edited messages move to `lang/en.yml` (so players keep seeing your words), and the old file is kept as `config.yml.bak-v2`. Every command, alias, permission and link command works as it did. Going back to 2.1 is a jar swap and a rename: see [Upgrading from 2.x](https://plugins.xenastudios.co/xutilities/upgrade/). Plugins built on 2.x's developer API need updating to 3.0's.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xutilities](https://plugins.xenastudios.co/xutilities/)**

**Requires**

- **Paper, Purpur, Spigot or CraftBukkit** 1.8.8 or newer, on Java 8 or newer; **Folia** 1.20.6 or newer, on Java 21.

---

## Also on

xUtilities also runs on Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xUtilities for Fabric & NeoForge); Hytale (experimental), on its CurseForge Hytale project; and Sponge and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xutilities/download/).

---

## More from Xena Studios

- **[xTeleport](https://plugins.xenastudios.co/xteleport/)**: Every teleport your server needs. Homes, TPA, warps and `/rtp` to go with xUtilities' `/back`, which takes players back from every xTeleport teleport.
- **[zChat](https://plugins.xenastudios.co/zchat/)**: Format your chat. Keep it clean. Chat formats per rank and a filter, with messages themed the same way as xUtilities' own.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xutilities)
