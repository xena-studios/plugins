---
title: Formatting text
description: Every message is MiniMessage. The tags you'll use most.
sidebar:
  order: 5
---

Every player-facing message in every plugin is written in [MiniMessage](https://docs.advntr.dev/minimessage/format.html), the text format Paper uses. Tags go in angle brackets and close with a slash.

| You write | You get |
| --- | --- |
| `<red>Hello</red>` | red text |
| `<bold>Hello</bold>` | bold text |
| `<gradient:gold:red>Hello</gradient>` | a gradient |
| `<#5EE08A>Hello` | any hex colour |
| `<click:open_url:'https://example.com'>Click me</click>` | a clickable link |
| `<hover:show_text:'More info'>Hover me</hover>` | a tooltip |

Combine them freely. A clickable, underlined link with a tooltip, as xUtilities' link commands use (`<prefix>` and `<highlight>` come from [the theme](#the-theme)):

```yaml
message: "<prefix>Join our Discord: <click:open_url:'https://discord.gg/example'><hover:show_text:'<gray>Click to open'><highlight><underlined>discord.gg/example"
```

## Colour codes

Coming from another plugin? The `&` codes it took work too, in every config and `lang/` file, mixed freely with the tags:

| You write | It's read as |
| --- | --- |
| `&0` to `&9`, `&a` to `&f` | the sixteen colours: `&c` is `<red>`, `&7` is `<gray>`, `&a` is `<green>` |
| `&l` `&o` `&n` `&m` `&k` | `<bold>` `<italic>` `<underlined>` `<strikethrough>` `<obfuscated>` |
| `&r` | `<reset>`: back to plain |
| `&#B48CFF` or `&x&B&4&8&C&F&F` | `<#B48CFF>`, any hex colour |

As in Minecraft, a colour code ends the `&` colour and styles before it: `&l&c` is red, not bold, so put the colour first (`&c&l`). Codes work in either case (`&C`), `§` works as well as `&`, and an `&` that starts no code (`Tom & Jerry`) is shown as it is. Write `\&c` to show `&c` itself (`\\&c` inside "double quotes", where YAML reads the backslash first).

```yaml
message: "&8[&#B48CFFShop&8] &7You bought <highlight><item></highlight> for &a<price>&7."
```

Codes are read only in what you write in the config and `lang/` files. What players type (chat, `/msg`, a ban's reason) and the placeholders filled in with it are never read as codes, so a player's `&c` stays `&c`.

## The theme

Every plugin's config starts with a `theme`: the look its messages share.

```yaml
theme:
  prefix: "<#B48CFF>»</#B48CFF> "
  base: "<gray>"
  highlight: "<#B48CFF>"
  success: "<#5EE08A>"
  error: "<#FF6B6B>"
```

| In a message | What it is |
| --- | --- |
| `<prefix>` | The `prefix` text. The default messages start with it, so setting it to your server's name brands every message at once. Blank for none. |
| `<highlight>...</highlight>` | Names and values, such as a player or a number. |
| `<success>...</success>` | Something turned on or done. |
| `<error>...</error>` | Something refused or turned off. |

`base` is the colour of any text with no tag of its own, so it needs no tag. A style is MiniMessage tags (`<gold><bold>`) or bare names (`gold bold`). Gradients can't be a style, but they can go in the prefix.

The default messages use only these, so a new look takes five lines. Messages you write can use them too, or set any colour directly.

## Placeholders

Some messages take placeholders, also in angle brackets: `<player>`, `<seconds>`, `<server>` and so on. Each plugin's configuration page lists which placeholders each message accepts.

A placeholder fills in text, never another tag's setting: `<click:run_command:'/msg <player>'>` runs `/msg <player>` as written. The exceptions are the placeholders made for clicks, such as the update notice's `<url>` and a page footer's `<next>` and `<previous>`, so `<click:open_url:'<url>'>` opens the new version's page.

## Test a message

Adventure's [MiniMessage viewer](https://webui.advntr.dev/) shows what a message will look like before you put it in a config.
