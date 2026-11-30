![xVanish by Xena Studios. A pink pixel ghost icon and the xVanish name over a stepped horizon in pink, with the headline "Hidden from players. No trace left behind."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xvanish/banner.png)

## Hidden from players. No trace left behind.

Staff need to watch a suspected cheater without being seen. Most vanish plugins hide them from the tab list and leave a trail everywhere else: a pressure plate clicks, a chest lid opens, a mob turns to look, the server list counts one more. **xVanish hides staff everywhere a player could notice them, keeps them hidden through relogs and restarts, and never runs a task it doesn't need**, on Paper, Folia and Spigot.

**[Read the docs](https://plugins.xenastudios.co/xvanish/)** · **[Switching from SuperVanish](https://plugins.xenastudios.co/xvanish/switching/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **Every feature free.** Silent containers and network sync included: no premium version, no early-access builds, nothing behind a Patreon.
- **Hidden everywhere.** The world and the tab list (Bukkit's own `hidePlayer`, so every plugin's `canSee` agrees), join and quit messages with fake ones, the server list, the locator bar, death and advancement messages, sleeping and mob spawning.
- **No trace in the world.** No targeting, pickup, pressure plates, farmland, sculk, collisions or raids; projectiles pass through. Each one a switch.
- **Silent containers.** Look inside chests, barrels and shulker boxes without a lid moving or a sound.
- **Levels.** `xvanish.see` and `xvanish.level.<n>` keep senior staff hidden from junior staff.
- **On Folia**, with every player hidden on their own thread, and nobody seeing a vanished player for even a tick.
- **Works with the family.** zChat's mentions and `/msg`, xTeleport's `/tpa`, xStats' leaderboards and every Xena plugin leave vanished staff out.
- **In your players' languages.** Every message in each player's client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Every Bukkit-family server.** One jar for Paper, Purpur, Folia, Spigot and CraftBukkit from 1.8.8 to the newest (Folia from 1.20.6), on Java 8 or newer.
- **Easy to switch to.** `/sv` and `/pv`, SuperVanish's and PremiumVanish's permissions, and who was vanished imported with one command.

---

## What your staff get

- `/vanish` (or `/v`, and SuperVanish's `/sv` and `/pv`), for themselves or another player, and the list of who's hidden.
- Night vision and flight while vanished, a boss bar that says so, and chat held back so nothing slips out by accident.
- Staff notices when someone vanishes or reappears, and fake join and quit messages to match.
- **PlaceholderAPI:** `%xvanish_vanished%` and the rest, for scoreboards and TAB.
- **Networks:** servers sharing one MySQL database keep a player vanished as they move between them.
- **A developer API**, so any plugin can ask who's hidden, or hide players itself.

---

## Where it runs

| | |
| --- | --- |
| **Paper, Purpur, Folia** | Paper 1.8.8 and newer, Folia 1.20.6 and newer, one jar: everything. |
| **Spigot, CraftBukkit** | 1.8.8 to the newest, the same jar: everything but advancement messages and mob spawning, which only Paper lets a plugin change. A few switches need a newer Minecraft, such as raids (1.14), sculk (1.17) and the locator bar (1.21.6). |

---

## Up and running in a minute

1. Put the jar in `plugins/` and start the server. Who's vanished is kept in SQLite in its own folder, with nothing to set up.
2. Give your staff `xvanish.vanish` to vanish and `xvanish.see` to see each other (operators have both), and `xvanish.level.<n>` where seniors should stay hidden from juniors.
3. Turn any switch on or off in xVanish's `config.yml` (`plugins/xVanish/`), and `/xvanish reload`.

**Coming from SuperVanish or PremiumVanish?** Swap its jar for xVanish's and leave its folder, then run `/xvanish import supervanish --dry-run` (or `premiumvanish`) and the same without `--dry-run`: who was vanished comes across, and `/sv` and `/pv` keep working.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xvanish](https://plugins.xenastudios.co/xvanish/)**

**Requires**

- **Paper, Purpur, Spigot or CraftBukkit** 1.8.8 or newer, on Java 8 or newer; **Folia** 1.20.6 or newer, on Java 21. PlaceholderAPI is optional.

---

## Also on

xVanish also runs on Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xVanish for Fabric & NeoForge); Hytale (experimental), on its CurseForge Hytale project; and Sponge and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xvanish/download/).

---

## More from Xena Studios

- **[zChat](https://plugins.xenastudios.co/zchat/)**: Format your chat. Keep it clean. Mentions and `/msg` that leave vanished staff out, so nobody pings or messages them by accident.
- **[xBans](https://plugins.xenastudios.co/xbans/)**: Bans, mutes and warnings. Nothing slips through. Bans, mutes and warnings for whoever your hidden staff catch.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xvanish)
