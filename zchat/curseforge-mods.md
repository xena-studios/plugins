![zChat by Xena Studios. A green pixel chat bubble icon and the zChat name over a stepped horizon in green, with the headline "Format your chat. Keep it clean."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/zchat/banner.png)

## Format your chat. Keep it clean.

**zChat for Fabric, NeoForge and Forge 1.20.1, server-side.** A chat format per rank, a filter that's hard to dodge, a cooldown and anti-repeat, mentions and private messages, in one small mod built to run on every message without costing you anything. Install it on the server; players install nothing.

**[Read the docs](https://plugins.xenastudios.co/zchat/)** · **[Install](https://plugins.xenastudios.co/zchat/install/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## What it does

- **Chat formats per rank**, in full MiniMessage: colours, gradients, hover text and links, with `<player>`, `<displayname>` and `<message>`.
- **A filter that's hard to dodge:** `s p a c e d` words, `b4dw0rd`, `baaadword` and `bädword`, but not innocent words like *class*. It covers private messages too.
- **Anti-spam:** a cooldown between messages and anti-repeat.
- **Mentions** with a ping, and **`/msg` and `/reply`** in place of Minecraft's `/msg`, `/tell` and `/w`.
- **Staff tools:** `/filter add`, `/mutechat`, `/clearchat` and `/socialspy`, and `/togglechat` for every player.
- **Players can't break your chat:** what they type is shown as typed, and the colour permission gives colours and styles, never clicks or hovers.
- **In your players' languages:** zChat's own messages in English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Not on these loaders yet:** `%placeholders%` in formats (other mods can give formats tags through zChat's API), selectors such as `@p` in `/msg`, and network chat through a proxy, which is for Bukkit-family servers.

---

## Up and running in a minute

1. On Fabric, install Fabric API and Fabric Language Kotlin; on NeoForge or Forge, Kotlin for Forge.
2. Pick the jar for your loader and Minecraft version: one each for Fabric 1.20.1, 1.21.11 and 26.3, NeoForge 1.21.1, 1.21.11 and 26.3, and Forge 1.20.1. Put it in the server's `mods/` and start the server.
3. Its settings are in `config/zchat/config.yml`, and the settings every Xena mod shares in `config/xena/`. `/zchat reload` applies a change.

Full setup, every setting and every permission: **[plugins.xenastudios.co/zchat](https://plugins.xenastudios.co/zchat/)**

---

## Requirements

- **Fabric** 1.20.1 (Java 17), 1.21.11 (Java 21) or 26.3 (Java 25), with Fabric Loader, [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) and [Fabric Language Kotlin](https://www.curseforge.com/minecraft/mc-mods/fabric-language-kotlin).
- **NeoForge** 1.21.1 or 1.21.11 (Java 21), or 26.3 (Java 25), with [Kotlin for Forge](https://www.curseforge.com/minecraft/mc-mods/kotlin-for-forge).
- **Forge** 1.20.1 (Java 17), with Kotlin for Forge 4.x.
- **On the server only.** Players join with an unmodded client, or any client the server already takes.

---

## Also on

zChat also runs on Paper, Purpur, Folia, Spigot and CraftBukkit, on its CurseForge Bukkit plugin project; Hytale (experimental), on its CurseForge Hytale project; and Sponge, Velocity, BungeeCord and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/zchat/download/).

---

## More from Xena Studios

- **[xBans](https://plugins.xenastudios.co/xbans/)**: Bans, mutes and warnings. Nothing slips through. Checked from memory at every join and chat message, with templates, staff limits, alts and IP bans, and LiteBans' commands.
- **[xUtilities](https://plugins.xenastudios.co/xutilities/)**: Every command you need. None you don't. Gamemodes, fly, heal, `/back`, workstations and your own link commands.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/zchat)
