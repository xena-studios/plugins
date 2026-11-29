# xUtilities on Hytale, experimental and not yet tried in-game (2026-11-29)

M19 (#136): xUtilities 3.0.0's Hytale jar, `xutilities/hytale`, on platform-hytale
([2026-11-28-platform-hytale.md](2026-11-28-platform-hytale.md)), in 3.0.0's unreleased version
as every platform added before the release.

## The lead's decision: go ahead, marked experimental

Nothing can join a Hytale server in CI (no headless client, and a real one needs an account), so
every player-facing part of a Hytale adapter is checked only by console boots and unit tests. The
lead decided (2026-11-29) to build the adapters anyway: Hytale is experimental in the roadmap,
nothing is released yet, and someone with the game tries each one before any release. So each
plugin's Hytale build says **"experimental, not yet tried in-game"** in its docs and its CHANGELOG
entry, until a person has played on it.

## What carries over, and what says it isn't there

Hytale isn't Minecraft. A command whose idea Hytale hasn't stays registered and says so
(`Features.absent`, the shared change in #330): `/feed isn't on this server: it has no hunger.`
Leaving them out would make Hytale answer "Command not found", and a config that names them, or
a player who knows them from Minecraft, would get no reason.

| Carries over | How, on Hytale |
| --- | --- |
| `/creative`, `/adventure`, `/gamemode`, `gmc`, `gma` | `Player.setGameMode`; Hytale's modes are Adventure and Creative. Ours replace Hytale's `/gamemode`: a plugin's command wins over the server's (seen in a boot). |
| `/fly` | The player's `MovementManager` settings, `fly` `Allowed`/`Disabled`, sent to the client; off also stops flying. |
| `/speed` | A multiple of Hytale's default walking (`baseSpeed`) or flying speeds: Minecraft's 0.2 and 0.1 are Hytale's 1×. |
| `/setrotation` | A `Teleport` to where they stand, with the new rotation (radians: pitch, yaw, roll), velocity kept. |
| `/ping` | The connection's raw ping average over the last second. |
| `/heal` | Health maximized (`EntityStatMap`); burning and harmful effects are Hytale's debuffs, removed as configured. Not when dead (`DeathComponent`). |
| `/repair`, `/clear` | The inventory's section components (`InventoryComponent`): `withDurability(max)`; clear without armor is the hotbar, storage and backpack. |
| `/top` | Blocks read through `SectionReader` on the world's chunk store, 0 to 319: solid is `BlockMaterial.Solid`, a block or fluid that deals damage is unsafe. Hytale's own is `/tp top`, not a root, so nothing clashes. |
| `/back` | Deaths through an ECS system on `DeathComponent` (registered as the plugin sets up), xUtilities' own teleports and the API's; Hytale has no teleport event, as Fabric. Its own `/tp back` stays. |
| Link commands, admin commands | As everywhere. |

Absent: `/survival` and `/spectator` (no such modes), `/feed` (no hunger), `/enderchest` (no Ender
Chests), the seven workstation menus (none of Minecraft's), `/trash` (platform-hytale has no chest
menus; Hytale's UI is its own pages). Sounds: xUtilities' defaults are Minecraft's keys, which play
nothing on Hytale; a Hytale sound event's id plays, and `knowsSound` says "can't tell", so the
defaults don't warn.

## Checks

- `scripts/boot-hytale.sh` with `xutilities/hytale/boot-checks.txt` on 0.7.7 per pull request and
  the newest pre-release nightly: every command from the console, the absent ones' replies, the
  reload, the debug report, a clean log. Booted locally on 0.7.7 and 0.8.0-pre.7.
- `HytaleXServerTest`: the shared plugin with Hytale's features on the fake platform (what's absent
  says so and calls nothing; what carries over reaches the adapter), and the conversions (speed,
  rotation, ping).
- The boot script now compares log lines without their colours: a reply whose highlighted word is
  coloured mid-line (`No player called <Nobody> is online.`) never matched before.
- Not checked by anyone yet: everything a player sees and feels. That's for a person with the game,
  before the release.

## Size

797 KiB shrunk, budget 880: the stdlib, the YAML parser and the core inside, as on Sponge (815 KiB),
since Hytale has no library loader; over the 500 KiB target for that reason.
