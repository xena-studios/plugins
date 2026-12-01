---
title: Items in chat
description: "[item] shows the item a player holds, with its tooltip; [inv] and [ender] link to a view of their inventory or ender chest."
sidebar:
  order: 3.6
---

Players write a tag in chat to show what they hold or carry:

| Tag | Shows |
| --- | --- |
| `[item]` or `[i]` | The item in their main hand: its name (`[Diamond Sword]`, or `[Diamond Sword x5]`), with the item's own tooltip when you hover over it, enchantments and all. |
| `[inv]` or `[inventory]` | A link, `[Steve's inventory]`. Clicking it opens a view of their inventory as it was when they wrote it, laid out as the game's own screen, with their armour and off hand along the bottom. |
| `[ender]` or `[echest]` | A link to a view of their ender chest, the same way. |

Anyone who sees the link can open the view, for `chat-items.seconds` (5 minutes) after the message. Nothing in a view can be taken or moved: it's a picture of what they carried, not their real items. The tags work in any case (`[ITEM]`), anywhere in a message, and a message can have several.

```yaml
chat-items:
  enabled: true
  cooldown: 10      # seconds between one player's messages with tags
  seconds: 300      # how long [inv] and [ender] links open their view
  item:
    tags: ["[item]", "[i]"]
    format: "<white>[<item>]</white>"
    format-many: "<white>[<item> x<amount>]</white>"
    permission: "zchat.chat-items.item"
  inventory:
    tags: ["[inv]", "[inventory]"]
    format: "<aqua>[<player>'s inventory]</aqua>"
    permission: "zchat.chat-items.inventory"
  enderchest:
    tags: ["[ender]", "[echest]"]
    format: "<dark_purple>[<player>'s ender chest]</dark_purple>"
    permission: "zchat.chat-items.enderchest"
```

- **Permissions:** each tag needs its own, which every player has by default. Take one away (or blank it to let anyone) to turn that tag off for some players; for them it stays the text they wrote.
- **The cooldown:** a player who uses tags again within `cooldown` seconds gets the tags as plain text and is told to wait (`chat-items.cooldown` in `lang/`). `zchat.bypass.chat-items` skips it.
- **The item's name goes through the [filter](/zchat/moderation/#filter)** and the [advertising check](/zchat/moderation/#advertising): a renamed item's name is censored as a message would be, and one the filter would block shows as its type's name (`[Diamond Sword]`).
- **An empty hand** leaves `[item]` as it was written.
- **Another plugin that shows items** (InteractiveChat on Bukkit) takes over: while it's enabled zChat leaves the tags to it, so the two don't both draw them. To use zChat's instead, remove the other plugin or turn its tags off; to keep the other plugin's, you can also set `chat-items.enabled: false`.
- **Other plugins** can stop a tag through the API's `ChatItemEvent` ([Developer API](/zchat/developer-api/#events)).

## On each platform

| Platform | `[item]` | `[inv]`, `[ender]` |
| --- | --- | --- |
| Paper, Folia | The item's own tooltip | Yes |
| Spigot, CraftBukkit 1.16+ | The item type's tooltip: Spigot has no API for an item's full data, so a renamed or enchanted item's hover shows its type (the name in chat is still its own) | Yes |
| Spigot, CraftBukkit 1.13 to 1.15 | The item type's tooltip, as above | Yes |
| Spigot, CraftBukkit 1.8.8 to 1.12 | The item's name as a text hover (items had no namespaced ids yet) | Yes |
| Fabric, NeoForge, Forge 1.20.1 | The item's own tooltip | Yes |
| Sponge | The item's own tooltip | Yes |
| Minestom | The item's own tooltip | No: the core has no menus on Minestom yet, so the tags stay text |
| Hytale | No: Hytale's chat runs off the world's thread, where a player's inventory can't be read, and Hytale has no hovers or menus to show it in, so the tags stay text | No |
| Network chat | A line from another server shows the item's name, without the hover; `[inv]` and `[ender]` show their text, without the link, since the view lives on the server it was written on | |

The item is read on the thread chat arrives on, as other `[item]` plugins do; the inventory on the player's own thread just after the message (their region's on Folia).
