# The scaffolder writes every platform's adapter (2026-11-29)

Issue #162: `scripts/new-rewrite-plugin.ts --platforms` wrote stubs from M1 ("being written"),
and its Fabric stub was a root-build project on `:core:platform-fabric`, which the root build
never includes. It now writes what the plugins have, modelled on xSample's and xUtilities'
adapters: `bukkit/` (the loader's shim, `plugin.yml` and `paper-plugin.yml`, R8, run-paper),
`fabric/` and `neoforge/` as branches of platform-fabric's and platform-neoforge's own builds
(it adds the branch, the folder and the common module's substitution to their
`settings.gradle.kts`), `sponge/`, `minestom/`, `hytale/` on their conventions, and `velocity/`
and `bungee/` on the shims. `--platforms` alone is all eight; `--platforms=bukkit,fabric` names
some.

- **Each adapter starts the same plugin and registers its command,** through the platform's
  command and permission registrars, on the global thread; the shared class has `enable()` and
  `disable()` for that. Config, lang files, the update checker and bStats are TODOs, as each
  plugin's are its own.
- **Every jar gets a budget line,** a skeleton's size and some room (built on 2026-11-29: Bukkit
  122 KiB of 450, Fabric 201-216 of 400, NeoForge and Forge 208-209 of 400, Sponge 554 of 800,
  Minestom 188 of 400, Hytale 551 of 800, Velocity 105 and BungeeCord 99 of 450), and the
  adapters' API lists (`api-floor.txt`, `api-newest.txt`) are written from the shrunk jars by
  their update tasks before the first build.
- **The Scaffold workflow runs it with `--platforms`:** the root build's part in one job
  (`--no-mods`), and the Fabric and NeoForge builds' nodes in a job each, reading the Boot
  workflow's Loom and NeoForm caches. Locally the scaffolder builds all three.
- Not written: the brand, docs, CHANGELOG, store page, `xena.release` setup and boot.yml cells,
  which CONTRIBUTING.md's "Adding a plugin" lists.
