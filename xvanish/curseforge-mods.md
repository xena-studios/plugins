![xVanish by Xena Studios. A pink pixel ghost icon and the xVanish name over a stepped horizon in pink, with the headline "Hidden from players. No trace left behind."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xvanish/banner.png)

## Hidden from players. No trace left behind.

**xVanish for Fabric, NeoForge and Forge 1.20.1, server-side.** Vanish for staff: hidden from other players' tab list and world, with their messages left out, and kept hidden through relogs and restarts. Install it on the server; players install nothing.

**[Read the docs](https://plugins.xenastudios.co/xvanish/)** · **[Install](https://plugins.xenastudios.co/xvanish/install/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What it does

- **Hidden from players:** the tab list and the world, with join, quit, death and advancement messages left out, and fake join and quit messages to match.
- **Safe while hidden:** invulnerable, chat held back so nothing slips out, flight, night vision, a boss bar that says so, and off the locator bar.
- **Levels:** `xvanish.see` and `xvanish.level.<n>` keep senior staff hidden from junior staff.
- **Works with the family:** zChat's mentions and `/msg`, xTeleport's `/tpa` and every Xena mod leave vanished staff out.
- **Networks:** servers sharing one MySQL database keep a player vanished as they move between them.
- **Not on these loaders:** the server list, targeting, pickup, pressure plates, sculk, raids, silent containers, collisions, sleeping and spawning, which they have no events for. Those switches do nothing here.
- **In your players' languages:** English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Up and running in a minute

1. On Fabric, install Fabric API and Fabric Language Kotlin; on NeoForge or Forge, Kotlin for Forge.
2. Pick the jar for your loader and Minecraft version: one each for Fabric 1.20.1, 1.21.11 and 26.3, NeoForge 1.21.1, 1.21.11 and 26.3, and Forge 1.20.1. Put it in the server's `mods/` and start the server.
3. Its settings are in `config/xvanish/config.yml`, and the settings every Xena mod shares in `config/xena/`. `/xvanish reload` applies a change.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xvanish](https://plugins.xenastudios.co/xvanish/)**

---

## Requirements

- **Fabric** 1.20.1 (Java 17), 1.21.11 (Java 21) or 26.3 (Java 25), with Fabric Loader, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Fabric Language Kotlin](https://www.curseforge.com/minecraft/mc-mods/fabric-language-kotlin).
- **NeoForge** 1.21.1 or 1.21.11 (Java 21), or 26.3 (Java 25), with [Kotlin for Forge](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge).
- **Forge** 1.20.1 (Java 17), with Kotlin for Forge 4.x.
- **On the server only.** Players join with an unmodded client, or any client the server already takes.

---

## Also on

xVanish also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Hytale (experimental), on its CurseForge Hytale project; and Sponge and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xvanish/download/).

---

## More from Xena Studios

- **[zChat](https://plugins.xenastudios.co/zchat/)**: Format your chat. Keep it clean. Chat formats per rank, a filter that's hard to dodge, mentions and private messages.
- **[xBans](https://plugins.xenastudios.co/xbans/)**: Bans, mutes and warnings. Nothing slips through. Checked from memory at every join and chat message, with templates, staff limits, alts and IP bans, and LiteBans' commands.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xvanish)
