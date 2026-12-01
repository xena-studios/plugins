---
title: Top voters
description: "Rewards for last month's (or week's) top voters: decided at midnight, broadcast, kept for /vote winners, and paid once, on a network too."
sidebar:
  order: 4.5
---

When a month ends, xVote can reward that month's top voters by place: 1st, 2nd, 3rd, and as many places as you like. It can do the same for weeks. Nothing resets: totals already know their month, so this only decides the winners and pays them.

## Set it up

Make the rewards in `rewards`, as for votes, then give each place its rewards in `top-voters` in `config.yml`:

```yaml
rewards:
  top-1:
    money: 1000
    items: ["diamond_block 5"]
    message: "<prefix>You were <highlight>#<place></highlight> of <period> with <votes> votes!"
  top-2:
    money: 500
  top-3:
    money: 250

top-voters:
  monthly:
    "1":
      rewards: [top-1]
    "2":
      rewards: [top-2]
    "3":
      rewards: [top-3]
  weekly: {}
  ties: first
```

Then `/xvote reload`. Empty `monthly` and `weekly` (the default) is off, and then none of it runs.

A top voter's rewards can use `<place>`, `<votes>` (their votes that month or week) and `<period>` (`2026-11`, or a week's first day, `2026-11-23`), as well as `<player>`, `<uuid>`, `<total>` and `<streak>`. In commands, `<site>` is `top-month` or `top-week`.

## What happens at midnight

At midnight on the 1st, in `counting.time-zone` (for weeks, at midnight on `counting.week-starts`), within a minute:

1. **The month is decided.** Every player's counted votes from that month are ranked, most first, and each place that has rewards gets its winner. The result is kept in the database.
2. **The winners are broadcast** to everyone online: `top-voters.month` and a `top-voters.line` for each, in [`lang/`](/xvote/messages/).
3. **Winners who are online are paid** at once. **A winner who is offline is paid when they next join**, on any server, as votes for them are.

`/vote winners` shows last month's winners again (`/vote winners week` last week's), for anyone with `xvote.use`.

Only a month (or week) that ends after you turn this on is paid: turning it on doesn't pay last month. A server that was stopped at midnight decides the month as it starts. If it was stopped for longer than a whole month, only the last month is paid.

## Ties

Players with the same votes, by `top-voters.ties`:

- **`first`** (the default): whoever reached that many first places higher, as on `/vote top`. Every place has one winner.
- **`share`**: they share the place, and each gets its rewards. The places they fill are skipped: two players tied for first are both 1st, and the next is 3rd, so 2nd's rewards go to nobody.

## On a network

Give every server the same `top-voters` (and `counting.time-zone`). Each server checks at midnight, and the first to look decides the month, in the database: the others find it decided and don't decide it again. The deciding server tells the rest on the change feed, and each broadcasts the winners to its own players and pays the winners on it. Every place is taken in the database before it's paid (`UPDATE ... WHERE claim IS NULL`), as each vote is, so a winner is paid once on the whole network, on the server they're on or the first one they join. A winner who leaves before their reward reaches them gives it back, for the next server they're on.

The proxy takes no part: it never pays anything, so it never decides either. Its `top-voters` does nothing.

## For developers

`XVote.api().winners(Period.MONTH)` returns last month's winners, as kept. `TopVotersEvent` is fired once on the network when a month (or week) is decided, for announcing it elsewhere, and `TopVoterRewardEvent` (cancellable) before each winner is paid: see [Developer API](/xvote/developer-api/#events).

## The database

The winners are kept in the `winners` table (with your `table-prefix`), made the first time this is on, and the `state` table says which months were decided. The table isn't one of the schema's steps, so the schema is still 2 and 1.0.1 still opens the database if you go back; it leaves the table alone. `/xvote forget <player>` deletes a player's places too.
