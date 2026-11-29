# xStats on Hytale, experimental and not yet tried in-game (2026-11-29)

M19 (#136): xStats 2.0.0's Hytale jar, `xstats/hytale`, on platform-hytale, in 2.0.0's unreleased
version. Marked "experimental, not yet tried in-game" in its docs and CHANGELOG, as the lead
decided for every Hytale build ([2026-11-29-xutilities-on-hytale.md](2026-11-29-xutilities-on-hytale.md)).

- **Carries over:** xStats' own stats (playtime, sessions, AFK time from where a player looks),
  the family's stats, leaderboards, `/stats`, the website and its API, the database.
- **The family's plugins** are found by Hytale's plugin manager (`getPlugin(XenaStudios:<Name>)`),
  each by its own class loader, which `FamilyHooks` reads their API through; xStats names them
  optional dependencies so Hytale loads them first. Booted beside xMoney, xBans, xTeleport and
  zChat: all four hooked, and the five plugins together log no warning.
  A family plugin's API is on only once its own database is open, which can be after xStats',
  and Hytale fires nothing then (CI's first boot showed xBans and xTeleport missed), so xStats
  looks for them again every 5 seconds for a minute after it's ready; one already hooked is skipped.
- **Not on Hytale, documented:** Minecraft's stat counters (`vanilla` is `null`: Hytale keeps none
  a plugin reads, so the default config's Minecraft stats stay empty and the docs say to remove
  them), boards (`boards` is `null`: no text displays; the shared reply names Minecraft's
  servers), placeholders, the import of Minecraft's stats files (no world folder for them), the
  server's own ban list (xBans' bans count when it's there).
- **Checks:** console boots (`xstats/hytale/boot-checks.txt`, `family-checks.txt` beside the four
  others) on 0.7.7 per pull request and the newest pre-release nightly; `HytaleStatsServerTest` with
  Hytale's own player objects.
- **Size:** 1,105 KiB shrunk, budget 1,220: the stdlib, the YAML parser and the core inside, as on
  Sponge (1,270 budget); over the 500 KiB target for that reason.
