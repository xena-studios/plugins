---
title: Placeholders
description: "xStats' placeholders: PlaceholderAPI on Bukkit and Text Placeholder API on Fabric, for scoreboards, TAB, holograms and ajLeaderboards."
sidebar:
  order: 4.7
---

With [PlaceholderAPI](https://modrinth.com/plugin/placeholderapi) installed on Bukkit, xStats adds these. Each is answered from memory, from the last save, so they're cheap enough for a scoreboard that refreshes every tick.

`<stat>` is a stat's id from the config, such as `kills` or `mob_kills`, or one of the family's, such as `xvote_votes`. `<period>` is `daily`, `weekly`, `monthly` or `all`; leave it out for all time. Only stats with `periods: true` (and the family's) have daily, weekly and monthly numbers.

| Placeholder | What it shows |
| --- | --- |
| `%xstats_<stat>%` | The player's all-time value, as players read it: `1,234`, `3h 12m`, `1.2 km`. |
| `%xstats_<stat>_<period>%` | Their value for a period: `%xstats_kills_monthly%`. |
| `%xstats_<stat>_raw%`, `%xstats_<stat>_<period>_raw%` | The bare number, for plugins that sort or add up: seconds for times, centimetres for distances. |
| `%xstats_rank_<stat>%`, `%xstats_rank_<stat>_<period>%` | Their place on the leaderboard, or blank if they're not on it. |
| `%xstats_top_<stat>_<n>_name%` | Who's in place `n`: `%xstats_top_kills_1_name%`. Add a period: `%xstats_top_kills_monthly_1_name%`. |
| `%xstats_top_<stat>_<n>_value%`, `%xstats_top_<stat>_<n>_raw%` | Their value, written out (in the stat's `colour`, if it has one) or as a bare number. |
| `%xstats_kd%` | Kills per death, from the `kills` and `deaths` stats: `2.50`. |
| `%xstats_afk%` | `true` while the player is AFK, else `false`: the same AFK state as xUtilities' `/afk` (see [the API](/xstats/developer-api/#afk)). |
| `%xstats_streak%`, `%xstats_streak_best%` | Their [login streak](/xstats/rewards/#login-streaks) in days, and their longest. Blank while `streaks.enabled` is off. |

Leaderboard placeholders reach as far as `leaderboards.size` (100 places). A place nobody has yet, or past that, shows `leaderboards.empty-name` and `empty-value` (blank unless you set them, such as `---` and `-`); `_raw` stays blank.

## How values look

Each stat in `stats:` can set how its numbers are written and their colour:

```yaml
stats:
  kills:
    name: Player kills
    source: player_kills
    colour: gold
    format: "{compact} kills"
```

- `format` is used everywhere a value is written: placeholders, `/stats`, `/leaderboard`, boards in the world and the website. It's one of `auto` (by the stat's unit, as before), `number` (`1,234`), `compact` (`1.2k`, `3.4M`), `time` (`1h 30m`), `hours` (`12.5h`), `km` (`12.5 km`), `m` (`350 m`), `hearts` (`4.5 hearts`) or `raw` (`1234`); or words around one in braces, such as `"{compact} coins"`. `time` and `hours` read the number as seconds, `km` and `m` as centimetres, as xStats keeps them.
- `colour` is a name (`gold`, `aqua`) or `#RRGGBB`, for the value on `/leaderboard`, boards in the world and `%xstats_top_<stat>_<n>_value%`. In placeholders it's written as `§` colour codes (`§6`, or `§x§1§2§a§b§3§4` for `#12ab34`), which scoreboards, TAB and holograms read.

**ajLeaderboards** works with the `_raw` placeholders, but xStats' own `top` placeholders and boards already give you leaderboards per day, week and month without it.

## On Fabric, NeoForge and Forge

With [Text Placeholder API](https://modrinth.com/mod/placeholder-api) installed, the same placeholders are `%xstats:stat <params>%`, where `<params>` is what follows `xstats_` above: `%xstats:stat kills_monthly%`, `%xstats:stat top_kills_1_name%`, `%xstats:stat rank_playtime%`. Kills per death is `%xstats:kd%`.
