![xVanish by Xena Studios. A pink pixel ghost icon and the xVanish name over a stepped horizon in pink, with the headline "Hidden from players. No trace left behind."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xvanish/banner.png)

## Hidden from players. No trace left behind.

> **Experimental, not yet tried in-game.** xVanish's Hytale build starts on Hytale's server in our tests and its commands work from the console, but no one has joined a server with it yet: there's no Hytale client we can run in tests. Tell us what you find on [GitHub](https://github.com/xena-studios/plugins/issues).

**xVanish for Hytale's server.** Vanish for staff on Hytale's server, with levels and the staff notices.

**[Read the docs](https://plugins.xenastudios.co/xvanish/)** · **[xVanish on Hytale](https://plugins.xenastudios.co/xvanish/hytale/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What works on Hytale

- **Hidden through Hytale's own per-viewer hiding:** a vanished player isn't sent to those who mayn't see them, and is off their player list. Staff who may see vanished players still do.
- **Silent joins and leaves:** hidden as they first enter a world, before anyone's told.
- **Safe while hidden:** no damage, public chat held back, and flight.
- **`/vanish`, levels, `xvanish.see`, the list and network mode**, and [zChat](https://plugins.xenastudios.co/zchat/) leaves vanished players out of mentions and `/msg`.
- **Not on Hytale:** the server list, night vision, collisions, mobs, pickups, sleeping, the boss bar and the rest of the switches Hytale has nothing for.
- **In your players' languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Install

Put `xVanish-Hytale.jar` in the server's `mods/` folder and restart. Its files are in `mods/XenaStudios_xVanish/`, and the settings every Xena plugin shares in `mods/xena/`. `/xvanish reload` applies a change to its settings.

---

## Requirements

- **Hytale's server**, 0.7.7 or newer: built against that release and checked nightly against its newest pre-release. Hytale is in early access and changes between releases, so an update to Hytale can need an update to xVanish.
- Nothing else: the jar carries the Kotlin it needs.

---

## Also on

xVanish also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xVanish for Fabric & NeoForge); and Sponge and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xvanish/download/).

---

## More from Xena Studios

- **[zChat](https://plugins.xenastudios.co/zchat/)**: Format your chat. Keep it clean. Chat formats per rank, a filter that's hard to dodge, mentions and private messages.
- **[xBans](https://plugins.xenastudios.co/xbans/)**: Bans, mutes and warnings. Nothing slips through. Checked from memory at every join and chat message, with templates, staff limits, alts and IP bans, and LiteBans' commands.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xvanish)
