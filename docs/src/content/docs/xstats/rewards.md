---
title: Milestones and streaks
description: "Rewards when a player's playtime, kills or any other stat reaches a number, and for days in a row of joining: given once, even on a network."
sidebar:
  order: 4.6
---

xStats can reward players for what it already counts: **milestones** when a stat's all-time total reaches a number (1 hour played, 100 kills), and **login streaks** for days in a row with a join. Both are off until you add some to `config.yml`; until then none of it is loaded, and the database stays as 1.x left it.

## Milestones

```yaml
milestones:
  stats:
    playtime:
      1h:
        commands: ["give <player> diamond 1"]
        message: "<prefix>An hour played! Here's a diamond."
      24h:
        commands: ["lp user <player> parent add regular"]
        broadcast: "<prefix><highlight><player></highlight> has played for a day!"
    kills:
      100:
        message: "<prefix>100 kills. <value> and counting."
  past: give
```

Under `stats`, each stat's id from `stats:` (or one of the family's, such as `xvote_votes`), then each total. Write times as `1h`, `30m`, `2d` or `1h30m`, distances as `10km` or `500m`, and other stats as numbers: `100`, `2.5k`.

Each reward has any of:

- `commands`: run by the console, one after another. `<player>`, `<uuid>`, `<stat>` (the stat's id), `<milestone>` and `<value>` are filled in.
- `message`: sent to the player.
- `broadcast`: sent to everyone online, and written to the console.

Messages can use the same placeholders (with `<stat>` the stat's name) and your theme's tags, such as `<prefix>` and `<highlight>`.

- **Once per player, even on a network.** Who was given what is in the database (`rewards`), so a player never gets a milestone twice: not after a restart, and not on another server of the network, where the network's total counts.
- **When.** At each save (`collecting.save-every-minutes`, 5 minutes by default) and as a player joins, for players who are online. So a milestone can come a few minutes after it's reached.
- **AFK time doesn't count** towards playtime while `collecting.afk-aware` is on (the default), as for playtime everywhere else.
- **A player already past a milestone** when you add it (or past it by the history the first start imports from the world's stats files) gets it the next time they're online with `past: give`, or never with `past: skip`. A milestone reached after it was added is always given.
- Another plugin can stop one with the [`MilestoneReachedEvent`](/xstats/developer-api/#events); a milestone stopped that way isn't offered again.

## Login streaks

```yaml
streaks:
  enabled: true
  missed-day: reset
  rewards:
    7:
      commands: ["give <player> emerald 7"]
      message: "<prefix>A week in a row! Here are 7 emeralds."
    30:
      broadcast: "<prefix><highlight><player></highlight> has joined 30 days in a row!"
```

A streak is the number of days in a row a player joined, with days as `periods.timezone` has them. `%xstats_streak%` shows it, and `%xstats_streak_best%` their longest ([Placeholders](/xstats/placeholders/)).

- `missed-day: reset` starts a streak again at 1 day after a day without a join. `lower` takes a day off it for each day missed instead, so 10 days and a day away is 9, then 10 again with that day's join.
- Rewards are given when a streak reaches their number of days, once per streak, with `<streak>` filled in besides the milestones' placeholders. A streak that starts again earns them again; one lowered and climbing back doesn't.
- On a network, a streak is the player's on every server: a join anywhere counts.
- The [`StreakRewardEvent`](/xstats/developer-api/#events) can stop one.

## The database

Milestones and streaks keep two tables of their own, `rewards` and `streaks` ([Database](/xstats/database/)), made the first time either is turned on. That moves the database from schema 2 to 3, which xStats 1.0.1 won't open: to go back to 1.x after using them, see [Upgrading](/xstats/upgrade/#going-back-to-101).

## On each platform

Everywhere xStats counts stats: Paper, Folia, Spigot, Fabric, NeoForge, Forge, Sponge, Minestom and Hytale. Commands run as each server's console. Not on the proxy, which counts nothing itself: put the rewards on the servers.
