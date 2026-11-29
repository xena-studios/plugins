# xTeleport on Hytale, experimental and not yet tried in-game (2026-11-29)

M19 (#136): xTeleport 2.0.0's Hytale jar, `xteleport/hytale`, on platform-hytale, in 2.0.0's
unreleased version. Marked "experimental, not yet tried in-game" in its docs and CHANGELOG, as the
lead decided for every Hytale build ([2026-11-29-xutilities-on-hytale.md](2026-11-29-xutilities-on-hytale.md)).

- **Worlds:** Hytale's, by name; `world` (the config's main world, as on Bukkit) is the universe's
  default world unless one is called that, as Fabric maps `world` to the overworld. A world is 320
  blocks high from 0, no roof, no End; its spawn the first of its spawn provider's points (the
  list Hytale deprecated for a per-player asynchronous one: a world's spawn is read on the spot).
- **`/rtp`:** a Minecraft chunk's column is loaded by asking the world's chunk store for the
  section at each 32 blocks of height (`getChunkSectionReferenceAtBlockAsync`, which generates what
  isn't there; `only-generated` asks whether the column is in memory), on the world's thread.
  Blocks are read with `SectionReader`: solid is `BlockMaterial.Solid` (and full: Hytale says
  nothing finer), a block or fluid that deals damage hurts, a fluid is liquid and water by its id.
  Biomes are `""`, so none of `blocked-biomes` matches. No world border: 60,000,000.
  Booted in the Void world: two searches loaded and read their columns and found nothing to stand on.
- **Damage** (warm-ups cancel on a hit) is an ECS `DamageEventSystem` on players; **respawns** are a
  death system's `onComponentRemoved` (Hytale takes the `DeathComponent` away as a player
  respawns), after which xTeleport moves them where its `respawn` settings say. Both registered
  as the plugin sets up, idle while nothing listens. A **first join** is a player the family's
  cache hasn't seen as their connection is set up (`PlayerSetupConnectEvent`).
- **Not on Hytale, documented:** the action bar (so no warm-up countdown), beds, the EssentialsX
  import. Costs through xMoney, an optional dependency in the manifest so its classes are in reach.
- **Checks:** console boots (`xteleport/hytale/boot-checks.txt`: a real `/rtp` search, warps, the
  reload, the debug report) on 0.7.7 per pull request and the newest pre-release nightly;
  `HytaleTeleportServerTest` for block kinds and rotations. Everything a player does needs a
  person with the game before the release.
- **Size:** 983 KiB shrunk, budget 1,080: the stdlib, the YAML parser and the core inside, as on
  Sponge; over the 500 KiB target for that reason.
