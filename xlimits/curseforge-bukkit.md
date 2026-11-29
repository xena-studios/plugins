![xLimits by Xena Studios. A cyan pixel gauge icon and the xLimits name over a stepped horizon in cyan, with the headline "Cap every farm. Delete nothing."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xlimits/banner.png)

## Cap every farm. Delete nothing.

A villager breeder or a mob grinder can take a server down on its own. The usual answer is a "lag fixer" that wipes entities on a timer, and players lose their animals without knowing why. **xLimits caps and slows the things that overload a server instead, tells players why, and shows staff where the load is. Limits and diagnostics, not a lag fixer: nothing is ever deleted**, on Paper, Folia and Spigot.

**[Read the docs](https://plugins.xenastudios.co/xlimits/)** · **[Recommended Paper settings](https://plugins.xenastudios.co/xlimits/paper-settings/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **Every feature free.** No premium version, no early-access builds, nothing behind a Patreon.
- **Caps per chunk that remove nothing.** Animals, monsters, villagers, vehicles, armour stands, item frames, or any type. Past a cap, new ones don't come, from spawners, breeding, spawn eggs, dispensers and placing too, which Paper's own limits don't cover.
- **Crammed farms slowed, not killed.** No collisions, no AI or no breeding past a threshold, back to normal as the farm empties. Named, tamed and leashed mobs and villagers are left alone.
- **A way back.** Slowed mobs carry a marker; `/xlimits restore` puts every one back.
- **You won't feel it running.** No repeating tasks, no database, and listeners only for what's on.
- **In your players' languages.** Every message in each player's client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Every Bukkit-family server.** One jar for Paper, Purpur, Folia, Spigot and CraftBukkit from 1.13.2 to the newest (Folia from 1.20.6), on Java 8 or newer.
- **Easy to switch to** from FarmControl and Insights, with one command.

---

## What it limits

- **Entities per chunk**, by kind or by type, with a message to the player saying why.
- **Blocks per chunk:** hoppers, spawners, pistons, observers, anything.
- **Redstone clocks, TNT, falling blocks, portals and pets**, each a switch.
- **Load profiles:** stricter limits while the server is busy, from players online, TPS or MSPT, with hysteresis. On Folia, each region its own.

---

## What your staff get

- `/xlimits here`: your chunk against every limit, with Paper's settings beside them.
- `/xlimits top` and `/xlimits near`: the busiest chunks, a click away.
- **Alerts** when a chunk goes over, with a teleport and, with [xRewind](https://plugins.xenastudios.co/xrewind/), "who built this".
- `/xlimits restore` and `/xlimits reload`.

---

## Where it runs

| | |
| --- | --- |
| **Paper, Purpur, Folia** | Paper 1.13 and newer, Folia 1.20.6 and newer, one jar: everything. On Folia every check runs on the region that owns the chunk, and each region has its own load profile. |
| **Spigot, CraftBukkit** | 1.13 to the newest, the same jar: everything but TPS and MSPT profiles (Spigot doesn't say its TPS); farm slowing's `no-ai` needs 1.15. |

---

## Up and running in a minute

1. Put the jar in `plugins/` and start the server. The defaults are safe for a survival server.
2. Stand in a busy farm and run `/xlimits here`.
3. Tune the caps in xLimits' `config.yml` (`plugins/xLimits/`), and `/xlimits reload`.

**Coming from FarmControl or Insights?** `/xlimits import farmcontrol --dry-run` (or `insights`) shows what comes across, the same without `--dry-run` writes it into xLimits' config, and then remove the other plugin: two limiters refuse each other's spawns.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xlimits](https://plugins.xenastudios.co/xlimits/)**

**Requires**

- **Paper, Purpur, Spigot or CraftBukkit** 1.13 or newer, on Java 8 or newer; **Folia** 1.20.6 or newer, on Java 21. xRewind is optional.

---

## Also on

xLimits also runs on Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xLimits for Fabric & NeoForge).

---

## More from Xena Studios

- **[xRewind](https://plugins.xenastudios.co/xrewind/)**: Every change, logged. Any of it, undone. "Who built this" in xLimits' alerts: the player who placed the farm, from xRewind's history.
- **[xBackup](https://plugins.xenastudios.co/xbackup/)**: Backups that cost nothing. Restores you can trust. Backups of the whole server, so a farm gone wrong is never more than an hour old.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xlimits)
