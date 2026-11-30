# xTeleport: combat, warmups by rank, the boss bar countdown (2026-11-30)

Wave 6, from the owner's Season 7 server: #402, #403 and #404, in xTeleport 2.0.0's unreleased
version, on every platform xTeleport runs on. Core piece: `PlayerMeta` (#418).

- **Combat is refused before anything starts, and again just before the teleport.** The check is
  in `Teleporter.precheck` (so every command, the menus that run them, `/rtp`, accepting a `/tpa`
  and the API share it) for the player who moves, and once more after the warmup, before
  `PreTeleportEvent` and payment. `/tpahere`'s sender doesn't move, so asking isn't refused.
- **The permission is `xteleport.combat.bypass`**, not the issue's `teleport.bypass.combat`, to
  match `xteleport.warmup.bypass` and the other bypasses.
- **`combat.enabled` is on by default:** with no combat plugin and the own tag off it does
  nothing, and a server that installs one expects it to count. The own tag (`combat.own-tag`) is
  0, off, by default, and its listener is a module that's there only while it's on and no combat
  plugin is installed.
- **Combat plugins by reflection**, not compile-time dependencies: CombatLogX
  (`getCombatManager().isInCombat`), PvPManager (4.x `CombatPlayer.get(p).isInCombat()`, then
  the old `getPlayerHandler().get(p).isInCombat()`), DeluxeCombat
  (`new DeluxeCombatAPI().isInCombat(p)`, not checked against its jar: it's paid and its docs
  weren't reachable) and CombatTagPlus (`getTagManager().isTagged(uuid)`). One whose API doesn't
  match is said once in the console and skipped. Mod platforms, Sponge, Minestom and Hytale have no
  combat plugin with an API; there, an add-on's `registerCombat` (new in the API, every platform)
  or the own tag.
- **API:** `TeleportResult.IN_COMBAT`; `TeleportOptions.checkCombat` / `withCheckCombat`, false
  in `immediate()` as #402 asks, true otherwise; `registerCombat` and `inCombat`.
- **Rank values, in order:** meta `xteleport-<kind>-<command>`, meta `xteleport-<kind>`, the
  lowest `xteleport.<kind>.<command>.<n>`, the lowest `xteleport.<kind>.<n>`, then the config
  (`<kind>` is `warmup` or `cooldown`). Meta first because the issue makes numbered permissions
  the fallback; the lowest number wins because a rank's own is usually the shorter wait, and a
  default group's number is inherited. Numbered permissions can only be asked one node at a time
  off Bukkit, so they're asked for a fixed list (0–60 and common longer values); Bukkit lists a
  player's permissions, so any number works there. A cooldown is read for the payer as it starts
  (on arrival). An API teleport's own warmup and cooldown are kept.
- **Boss bar:** `teleports.countdown` (`action-bar`, `boss-bar`, `both`, `none`), with the bar's
  colour and style; it updates four times a second so it empties smoothly, and is hidden when the
  warmup ends however it ends. xTeleport has its own `BarColor` and `BarStyle` (xVanish has the
  same shape in its own module, #415); moving them to the core is for when a third plugin wants
  them.
