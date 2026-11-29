![zChat by Xena Studios. A green pixel chat bubble icon and the zChat name over a stepped horizon in green, with the headline "Format your chat. Keep it clean."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/zchat/banner.png)

## Format your chat. Keep it clean.

> **Experimental, not yet tried in-game.** zChat's Hytale build starts on Hytale's server in our tests and its commands work from the console, but no one has joined a server with it yet: there's no Hytale client we can run in tests. Tell us what you find on [GitHub](https://github.com/xena-studios/plugins/issues).

**zChat for Hytale's server.** Chat formats per group, a filter that's hard to dodge, anti-spam, mentions and private messages.

**[Read the docs](https://plugins.xenastudios.co/zchat/)** · **[zChat on Hytale](https://plugins.xenastudios.co/zchat/hytale/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What works on Hytale

- **Everything zChat does elsewhere:** formats, the filter, anti-spam and anti-repeat, mentions, `/msg`, `/reply`, `/socialspy`, `/mutechat`, `/clearchat`, `/togglechat` and `/filter`, through Hytale's own chat event.
- **Who sees whom:** a player Hytale hides from another, as a vanish plugin does, isn't mentioned to them and can't be messaged by them.
- **Not on Hytale:** network chat and `%placeholders%`; other plugins can give formats tags through zChat's API. Hytale has no display names, so `<displayname>` is the username.
- **Sounds:** give a mention or message a Hytale sound event's id to hear one.
- **In your players' languages:** zChat's own messages in English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.

---

## Install

Put `zChat-Hytale.jar` in the server's `mods/` folder and restart. Its files are in `mods/XenaStudios_zChat/`, and the settings every Xena plugin shares in `mods/xena/`. `/zchat reload` applies a change to its settings.

---

## Requirements

- **Hytale's server**, 0.7.7 or newer: built against that release and checked nightly against its newest pre-release. Hytale is in early access and changes between releases, so an update to Hytale can need an update to zChat.
- Nothing else: the jar carries the Kotlin it needs.

---

## Also on

zChat also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (zChat for Fabric & NeoForge); and Sponge, Velocity, BungeeCord and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/zchat/download/).

---

## More from Xena Studios

- **[xBans](https://plugins.xenastudios.co/xbans/)**: Bans, mutes and warnings. Nothing slips through. Checked from memory at every join and chat message, with templates, staff limits, alts and IP bans, and LiteBans' commands.
- **[xUtilities](https://plugins.xenastudios.co/xutilities/)**: Every command you need. None you don't. Gamemodes, fly, heal, `/back`, workstations and your own link commands.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/zchat)
