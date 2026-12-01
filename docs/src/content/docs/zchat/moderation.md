---
title: Moderation
description: The chat filter, cooldown, anti-repeat, chat mute, clearing chat, and hiding chat.
sidebar:
  order: 3.2
---

Each tool has an `enabled` switch, so turn off any you don't want.

## Filter

Censors or blocks words, in chat and in [private messages](/zchat/mentions/#private-messages).

```yaml
filter:
  enabled: true
  mode: "censor"      # censor, or block
  censor-char: "*"
  smart: true
  words: ["badword1", "badword2"]
  patterns: []
```

- **`censor`** replaces what matched with `censor-char` and lets the message through.
- **`block`** stops the message and tells the player `filter.blocked` (in [`lang/`](/zchat/messages/)).

### Words

`words` are matched as **whole words**, ignoring case, so `ass` catches *ass* but leaves *class* and *assassin* alone. Put `*` at either end to also catch longer words: `bad*` catches *badly* and *bads*. Without it, plurals aren't caught: `bad` alone misses *bads*.

With **`smart: true`** (the default), the filter also sees through the usual tricks:

| Typed | Caught as |
| --- | --- |
| `b a d w o r d`, `b.a.d.w.o.r.d` | spaced or dotted out |
| `b4dw0rd`, `b@dw0rd` | numbers and symbols for letters (`4`→a, `0`→o, `1`→i, `3`→e, `5`→s, `7`→t, `@`→a, `$`→s) |
| `baaaadword` | stretched letters |
| `bädwörd`, `ｂａｄｗｏｒｄ` | accents, full-width and other look-alike letters |
| `bad​word` | invisible characters, such as zero-width spaces |
| `you're a b a d w o r d` | a spaced-out word, even after a one-letter word |
| `ba dw or d` | a word split into pieces of one or two letters |

It censors exactly what the player typed, so `b a d w o r d` becomes `* * * * * * *`. Spaced-out digits alone, like `4 5 5`, are left as numbers. Pieces of two letters are joined only when together they make a whole filter word, so short words in ordinary chat (*is it to an*) are left alone; words with a `*` aren't looked for this way, since `*ass*` would catch *as so*. Turn `smart` off to match words only as typed.

Players with the [colour permission](/zchat/formats/#letting-players-use-colours) are filtered on their words with the tags taken out, so `bad<reset>word` is still caught. A censored message loses its colours.

### Changing words in game: `/filter`

When someone finds a new word to dodge with, staff can add it without opening the config:

| Command | What it does |
| --- | --- |
| `/filter add <word>` | Adds the word. It applies at once. |
| `/filter remove <word>` | Removes it. |
| `/filter list` | Shows the words, to you only. |
| `/filter test <message>` | Shows what the filter, [caps](#caps) and [advertising](#advertising) checks would do to a message, without sending it, and which caught it. Handy to check a new word catches what you meant. |

The words are saved to `filter.words` in `config.yml`, the same list you'd edit by hand, with your comments kept. A word is one word, lowercased, with `*` only at its start or end; anything else belongs in `patterns`. Adding a word without `*` reminds you that it won't catch plurals (turn that off by blanking `filter.added-tip` in `lang/`). If `config.yml` isn't valid YAML, `/filter` changes nothing and says so in the console.

`/filter` needs `zchat.command.filter` (`op` by default). Its aliases (`chatfilter`) and permission are under `filter.command`; its messages are `filter.*` in `lang/`.

### Patterns

For anything words can't express, `patterns` are regular expressions (Java's, on Bukkit, Fabric, NeoForge, Forge and Sponge), matched anywhere in the message as typed, ignoring case: `"free\\s*money"`. They aren't smart. A pattern that isn't a valid regular expression is skipped, with a warning in the console.

Words and patterns are compiled when the config loads, not per message. Players with `zchat.bypass.filter` are never filtered.

:::note[Secure chat]
Players who turn on Minecraft's **Only Show Secure Chat** see messages as the player signed them, before zChat changed them, so they see censored words uncensored. `block` mode isn't affected. This is how Minecraft's chat signing works, for every chat plugin.
:::

## Caps

Lowers or blocks messages mostly in capitals, in chat and private messages.

```yaml
filter:
  caps:
    enabled: true
    percent: 70        # more than this many of the letters, in percent, are capitals
    min-letters: 8     # in a message of at least this many letters
    action: "lowercase"  # lowercase, or block
```

- **`lowercase`** sends the message in lower case.
- **`block`** stops it and tells the player `caps.blocked` (in [`lang/`](/zchat/messages/)).

Only letters count, so numbers and punctuation don't push a message over, and short ones (`GG`, `OK`) pass with `min-letters`. It has its own `enabled`, apart from the words filter's. Players with `zchat.bypass.caps` skip it.

## Advertising

Catches other servers' addresses and IPs, in chat and private messages: `play.example.net`, `1.2.3.4:25565`, and the usual dodges, spaces around the dots (`example . net`), the dot written out (`example dot net`, `example(dot)net`, `example[.]net`) and full-width dots.

```yaml
filter:
  advertising:
    enabled: true
    action: "censor"   # censor, or block
    allowed: ["example.net"]
    alert: true
```

- **`censor`** hides the address with `filter.censor-char` and lets the message through; **`block`** stops the message and tells the player `advertising.blocked`.
- **`allowed`** are your own domains and IPs, never caught. A domain allows its subdomains: `example.net` allows `play.example.net` and `store.example.net`. Put your server's here (`example.net` is a placeholder).
- **`alert`** tells staff with `zchat.alert.advertising` (`op` by default), in their language, and the console, who tried and what they wrote (`advertising.alert` in `lang/`).

A domain counts only when it ends in a known top-level domain (servers' usual ones, `.com`, `.net`, `.gg`, `.io`, `.me`... and every country's), so `i.e.`, `lol.ok` or a version like `1.21.11` pass; two-letter ones that are everyday English words (`.is`, `.it`, `.to`, `.no`...) aren't looked for. An IP is four numbers of 0 to 255. Players with `zchat.bypass.advertising` skip it, and another plugin can let an address through with the API's `AdvertisingEvent` ([Developer API](/zchat/developer-api/#events)). The same check runs on a renamed item's name in [`[item]`](/zchat/items/).

## Cooldown

Sets a minimum gap between one player's messages.

```yaml
cooldown:
  enabled: true
  seconds: 3
```

`seconds` can have decimals, such as `1.5`. The message is `cooldown.wait`, whose `<seconds>` is the whole seconds left. Players with `zchat.bypass.cooldown` are never held back.

## Anti-repeat

Stops a player sending the same message again soon after, the spam a cooldown alone misses.

```yaml
anti-repeat:
  enabled: true
  seconds: 30
  similarity: 90
```

A message counts as a repeat if it's at least `similarity` percent like the player's last one within `seconds`. Messages are compared the way the smart filter sees them, so changing the case, spacing or punctuation doesn't make a message new. `100` catches only exact repeats. Messages under three letters, like *gg* or *ok*, are always let through. Players with `zchat.bypass.anti-repeat` are never stopped.

## Mute chat: `/mutechat`

`/mutechat` (alias `/mc`) turns a global mute on or off. While chat is muted, only players with `zchat.bypass.mute` can talk; anyone else is told `mutechat.blocked`. Private messages still work. The mute lasts through `/zchat reload`, until someone turns it off or the server restarts.

## Clear chat: `/clearchat`

`/clearchat` (alias `/cc`) pushes everyone's chat out of view with `lines` blank lines (default 100), sent as one message, then shows `clearchat.cleared`. Players with `zchat.bypass.clearchat` keep their chat.

## Hide chat: `/togglechat`

`/togglechat` (alias `/tc`) lets a player hide other players' chat messages for themselves, and show them again. Everyone can use it by default. Their own messages, private messages and commands still work, and they aren't pinged by [mentions](/zchat/mentions/#mentions).

With `remember: true` (the default), the choice is kept when they rejoin, in `players.records` in zChat's folder; `/zchat forget <player>` deletes a player's. (3.x kept it on the player; a 3.x choice is brought over the first time they join 4.0.)

## What runs first

For each message, zChat checks the cheapest things first: mute, then cooldown, then filter, then anti-repeat, then mentions and the format. Mute providers from other plugins (a punishment plugin's mutes) are asked right after the chat mute. A message stopped early costs almost nothing, and one that gets through is drawn once for everyone.
