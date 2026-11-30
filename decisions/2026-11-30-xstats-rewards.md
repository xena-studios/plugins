# xStats' milestones, login streaks and how leaderboards look (2026-11-30)

Wave 6, from the owner's Season 7 server: #398 (playtime milestone rewards), #399 (daily login
streak rewards) and #401 (each stat's colour and format, and text for empty places), in xStats
2.0.0's unreleased version.

- **Schema 3, made only when it's wanted.** Milestones and streaks need two tables, `rewards` (one
  row per player and reward, by key: `m:<stat>:<total>`, `s:<days>:<started>`) and `streaks` (one
  row per player). They're migration 3, but `Tables.MIGRATIONS` stays at 1.x's two: the open runs
  `Tables.REWARDS` only while the config turns milestones or streaks on, or when the database is
  already at 3 (a `NEWER_SCHEMA` refusal of 1 and 2 is retried with 3), and a reload that turns
  them on makes the tables at their first use. So a server that never uses them stays at schema 2,
  and 1.0.1 still opens its database, as decisions/2026-11-28-xstats-2.md promised. Once at 3, the
  way back is on the upgrade page (drop the two tables, set the schema to 2). `/xstats forget`
  clears both tables when they're there, and `/xstats migrate` moves them.
- **Given once, by the database.** A reward is claimed with an insert-or-ignore of its row before
  it's given: only the server whose row went in gives it, so a network never gives one twice, and
  a crash between the two loses a reward rather than doubling it. Each server keeps the keys it
  has read per player, so a check is a map lookup until something is due.
- **When milestones are checked:** after each save that reached the database (the engine's
  `afterWrite`), for players online, and as a player joins (once their row exists). No listener
  and no task of their own: the save already runs every `collecting.save-every-minutes`, and its
  playtime is the AFK-aware one, so #400's shared AFK state changes playtime and milestones
  follow. A milestone is a stat's all-time total, the network's on a network.
- **`past: give | skip`.** A milestone is noted in `meta` (`seen:<key>`) the first time any server
  sees it. With `skip`, the server that notes it first marks everyone already past it as skipped
  (`skipped = 1`), and so does the end of an import (the first start's history counts as being
  past). With `give`, those players get it the next time they're online.
- **Streaks** are the days of `periods.timezone`, kept in the database so a network counts every
  server. `missed-day: reset` starts again at 1; `lower` takes a day off for each day missed (to 0,
  which starts a new streak), then adds the day's join. A streak reward's key has the day the
  streak started, so a new streak earns it again and one lowered and climbing back doesn't.
- **Rewards' shape** is xVote's without items, money or sounds: `commands` (the console's),
  `message` and `broadcast`, with the theme's tags. Commands run through a new
  `StatsServer.dispatch` on each adapter (the global thread on Paper and Folia, the server thread
  on Fabric, NeoForge and Forge, Sponge's main thread, Minestom's and Hytale's console). Not on the
  proxy, which counts nothing.
- **Events:** `MilestoneReachedEvent` and `StreakRewardEvent`, cancellable, on the database thread,
  also as Bukkit events. A cancelled milestone stays claimed: it isn't offered again at every save.
- **Startup cost: about 8 KB of metaspace on Paper** (1.597 against main's 1.589 MB on the same
  machine; CI had main at 1.481). `Rewards` (in `co.xenastudios.xstats.rewards`) is made only when
  the config turns either on, and parses the reward maps itself, so a server without them loads
  none of it. What's always loaded is one section class for both `milestones` and `streaks` (their
  keys `null` in the other), the reward maps kept as written by the `stats` config type (one class
  for both), `past` and `missed-day` as checked words rather than enums, and no `{}` in the written
  config (a bare key: a flow mapping loads four YAML parser classes). The colour and format checks
  live in `Format`, loaded only when a stat sets one, and Bukkit's command runner is a class of its
  own. The config's comments are short and point at the docs page, since they're in the class too.
  The Velocity and Fabric jars grew about 8 KiB, over their budgets' 10%: raised, with the reason.
- **Colour and format (#401)** are a stat's `colour` (a name or `#RRGGBB`) and `format` (a style:
  `auto`, `number`, `compact`, `time`, `hours`, `km`, `m`, `hearts`, `raw`, or words around one in
  braces). The format is used wherever a value is written, the website included, so every place
  agrees as before; the colour on `/leaderboard`, boards and `top_..._value`, which writes it as
  `§` codes (what PlaceholderAPI's readers and Text Placeholder API's literal text take).
  `leaderboards.empty-name` and `empty-value` fill an empty place's `_name` and `_value`; `_raw`
  stays blank so maths on it doesn't break. A stat from another plugin's API keeps its unit's way.
