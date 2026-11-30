![zChat by Xena Studios. A green pixel chat bubble icon and the zChat name over a stepped horizon in green, with the headline "Format your chat. Keep it clean."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/zchat/banner.png)

## Format your chat. Keep it clean.

Every rank wants its own chat style. Someone always finds a way to spell the word you blocked, and someone else sends the same message ten times. **zChat gives every rank its format, catches the words people try to sneak past, and keeps spam in check**, in one small chat plugin built to run on every message without costing you anything, on Paper, Folia and Spigot.

**[Read the docs](https://plugins.xenastudios.co/zchat/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **Every feature free.** No premium version, no early-access builds, nothing behind a Patreon.
- **You won't feel it running, even in busy chat.** Formats and the filter are prepared once when the config loads, the cheapest checks run first, and each message is drawn once, not once for every player who sees it. Nothing runs on a timer but the daily update check and bStats, and you can turn both off.
- **A filter that's hard to dodge.** It catches `s p a c e d` words, `b4dw0rd`, `baaadword` and `bädword`, but leaves innocent words like *class* alone.
- **Players can't break your chat.** What players type is shown as plain text, so nobody can sneak in colours, fake links or hover text. Give them the colour permission and they get colours and styles, never clicks or hovers.
- **Works with what you have.** Ranks are picked by permission, so any permissions plugin works, like LuckPerms. PlaceholderAPI placeholders work in your formats when it's installed.
- **In your players' languages.** zChat's own messages reach each player in their client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese. Your chat formats are yours, the same for everyone.
- **Every change applies on reload**, even turning commands on or off. No restarts.
- **Every Bukkit-family server.** One jar for Paper, Purpur, Folia, Spigot and CraftBukkit from 1.8.8 to the newest (Folia from 1.20.6), on Java 8 or newer.

---

## What it does

**Chat formats per rank.** VIP, Staff, Admin, or any rank you add, each with its own style. Players get the highest-weight rank they have, and everyone else gets your default.

    formatting:
      groups:
        vip:
          weight: 10
          permission: "zchat.group.vip"
          format: "<gold>[VIP] <player></gold> <dark_gray>»</dark_gray> <white><message></white>"

Full MiniMessage, so you can use colours, gradients, hover text and links, with `<player>`, `<displayname>`, `<message>` and any PlaceholderAPI placeholder.

**A chat filter.** Censor or block the words you list, however they're spelled, and any regex patterns you add. It covers private messages too.

**Anti-spam.** A cooldown between messages, three seconds by default, and anti-repeat, which stops the same message being sent again and again, even with the case or spacing changed.

**Mentions.** Write a player's name in chat, with or without `@`, and it's highlighted and they hear a ping. Operators can `@everyone`, or anyone you give the permission.

**Private messages.** `/msg` and `/reply` for everyone, replacing Minecraft's `/msg`, `/tell` and `/w`.

**Network chat.** With zChat on your Velocity or BungeeCord proxy too, chat, `/msg` and mentions reach players on every Bukkit-family server of the network, each line signed so no other server can fake one.

Every feature can be turned off and reworded, and every command renamed and given its own permission.

---

## What your staff get

- `/filter add <word>`: when someone finds a new word to dodge with, add it in game. It applies at once.
- `/mutechat` (or `/mc`): mute chat for everyone without `zchat.bypass.mute`.
- `/clearchat` (or `/cc`): wipe chat from every player's screen.
- `/socialspy` (or `/spy`): see every private message.
- Bypass permissions for the mute, the cooldown, anti-repeat and the filter.
- **Works with the family:** [xBans](https://plugins.xenastudios.co/xbans/)' mutes hold in zChat's chat and `/msg`, and vanished staff are left out of mentions and `/msg`.

And every player gets `/togglechat` (or `/tc`) to hide chat for themselves. Staff commands are op-only until you give them out.

---

## Where it runs

| | |
| --- | --- |
| **Paper, Purpur, Folia** | Paper 1.8.8 and newer, Folia 1.20.6 and newer, one jar. Chat keeps the player's signature, so a reported message is what they signed. |
| **Spigot, CraftBukkit** | 1.8.8 to the newest, the same jar. From 1.19 a formatted line goes out as the server's own message, as Spigot sends chat a plugin changed. |

---

## Up and running in a minute

1. Put the jar in `plugins/`, and start the server.
2. Style your ranks in zChat's `config.yml` (`plugins/zChat/`), add your filter words, and run `/zchat reload`.
3. Give your ranks their `zchat.group.<rank>` permission, and your staff `zchat.command.mutechat`, `zchat.command.clearchat` and `zchat.command.filter`.

**Coming from zChat 3.x?** Replace the jar and restart. Your formats, filter words, commands and permissions work as they did: the config is carried forward, your edited messages move to `lang/en.yml` (so players keep seeing your words), and the old file is kept as `config.yml.bak-v2`. Players' `/togglechat` and `/socialspy` choices come across the first time they join. Going back to 3.2 is a jar swap and a rename: see [Upgrading from 3.x](https://plugins.xenastudios.co/zchat/upgrade/). Plugins built on 3.x's developer API need updating to 4.0's.

Full setup, every setting and every permission: **[plugins.xenastudios.co/zchat](https://plugins.xenastudios.co/zchat/)**

**Requires**

- **Paper, Purpur, Spigot or CraftBukkit** 1.8.8 or newer, on Java 8 or newer; **Folia** 1.20.6 or newer, on Java 21. PlaceholderAPI is optional.

---

## Also on

zChat also runs on Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (zChat for Fabric & NeoForge); Hytale (experimental), on its CurseForge Hytale project; and Sponge, Velocity, BungeeCord and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/zchat/download/).

---

## More from Xena Studios

- **[xBans](https://plugins.xenastudios.co/xbans/)**: Bans, mutes and warnings. Nothing slips through. Mutes that hold in chat and `/msg`, by every alias, with a history of who was muted and why.
- **[xUtilities](https://plugins.xenastudios.co/xutilities/)**: Every command you need. None you don't. The everyday commands, `/fly`, `/heal` and `/back`, in the same look.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/zchat)
