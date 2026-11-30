# xMoney: leaving players off /baltop (2026-11-30)

#405: staff and test accounts sat at the top of `/baltop` and the top placeholders. xMoney 2.0.0
(unreleased) adds `xmoney.baltop.exempt` and `commands.baltop.exempt` (names or uuids).

- **Left off the ranking, not filtered out of it.** An exempt account isn't in the top list's
  sorted set, so `/baltop`, `top_<rank>`, the API's `top` and the count beside the total skip it
  with no extra work per query. Its balance, payments and the ledger don't change. The total keeps
  its money unless `commands.baltop.exempt-in-total: false` (the issue's "or with an option").
- **Remembered in a file, not the database.** Permission plugins can't answer for offline
  players, so a player seen with the permission is remembered, as EssentialsX does. That goes in
  `baltop-exempt.txt` in xMoney's folder, as xVanish's `vanished.txt` does. xMoney's tables are kept
  exactly as 1.x made them, so the 1.x jar put back still reads a 2.0 database (Tables.kt), and a
  new table or column would break that promise. On a network each server remembers the players
  who joined it with the permission. The config's list, which every server reads, covers the rest.
- **Not given to operators** (`default: nobody`), and not a child of anything: "op = exempt" would
  leave every admin off by surprise. A permission plugin's wildcard (`xmoney.*`) still gives it,
  as the docs say.
- **Nothing more at startup.** The `Exemptions` class and the file read come on first use: the
  first join or the first top list once the ledger runs. Startup only builds two more config keys
  and one more permission. Local A/B on Paper 1.21.11: metaspace 1.482 MB on main, 1.483 MB here,
  with the same 459 classes.
- **Every platform:** each adapter's `MoneyServer.hasPermission` answers for a player online
  (Bukkit's permissions, the core's resolvers on Fabric, NeoForge, Forge, Sponge, Minestom and
  Hytale), and the rest is common code.
