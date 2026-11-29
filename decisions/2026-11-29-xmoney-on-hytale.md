# xMoney on Hytale, experimental and not yet tried in-game (2026-11-29)

M19 (#136): xMoney 2.0.0's Hytale jar, `xmoney/hytale`, on platform-hytale, in 2.0.0's unreleased
version. Marked "experimental, not yet tried in-game" in its docs and CHANGELOG, as the lead
decided for every Hytale build ([2026-11-29-xutilities-on-hytale.md](2026-11-29-xutilities-on-hytale.md)).

- **Everything carries over**: an economy is accounts, commands and a database, which the shared
  code does; the adapter only says who's online and sends text. Names for players offline come
  from the family's player cache, as on Fabric, Sponge and Minestom.
- **Other plugins reach it through xMoney's API** (`XMoney.api()`): Hytale has no economy service.
  Hytale's plugin class loaders let a plugin reach another's classes only as its dependency, so a
  plugin using xMoney names it in its manifest's `Dependencies`; xMoney names zChat an optional
  dependency for zChat's `<balance>` tags, as xBans does for its mutes.
- **Imports:** EssentialsX's files and CMI's SQLite from `mods/`, where a Bukkit server's plugin
  folders come over; no Vault import (no Vault). Booted with an EssentialsX seed: one balance read,
  imported, and on `/baltop`.
- **Checks:** console boots (`xmoney/hytale/boot-checks.txt` with `--seed xmoney/hytale/import-seed`)
  on 0.7.7 per pull request and the newest pre-release nightly; `HytaleMoneyServerTest` with
  Hytale's own player objects and the family's cache.
- **Size:** 973 KiB shrunk, budget 1,070: the stdlib, the YAML parser and the core inside, as on
  Sponge, since Hytale has no library loader; over the 500 KiB target for that reason.
