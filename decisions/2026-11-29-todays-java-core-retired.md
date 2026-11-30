# Today's Java core retired from main (2026-11-29)

Every plugin is rewritten (M1–M16, M18, M19), so nothing on `main` builds on today's Java core
any more. It and everything that existed only for it leave `main`; the `maintenance` branch keeps
all of it, and today's majors keep releasing from there.

- **Gone:** `core/src` (67 Java files) and its build, the `:core` project's own code (`:core` is
  now only the folder the core's modules sit in); the old Sandbox plugin (`sandbox/src`,
  `sandbox/boot-checks.txt`) and its API test (`sandbox/api`, `sandbox/consumer`,
  `sandbox/paper-consumer`); the conventions only it used, `xena.plugin`, `xena.api` (with
  `apiDump`/`apiCheck` and `ApiSignatures`) and `xena.java` (with `-Pxena.newestPaper`), and
  `XenaPluginExtension` and `VoxelPublish`; the old scaffolder, `scripts/new-plugin.ts` and its
  template; MockBukkit, Vault's API (and JitPack), and the Gradle plugins only `xena.plugin`
  applied (Minotaur, Hangar's publish plugin, resource-factory), from the version catalog and
  build-logic. build-logic now names JetBrains' annotations itself, compile-only: Kotlin's Gradle
  plugin needs a newer copy than the stdlib's for the multiplatform extension's accessors, and
  those plugins had been bringing it.
- **The Plugins workflow builds and tests; the Boot workflow boots.** Its Paper and Folia boot
  only ever booted the old Sandbox, and its newest-API compile only reached `xena.java`
  modules, so both go, with `scripts/affected.sh`'s `checks` and `compile` outputs and
  `xena.ciNewestPaperApi`. `affected-test.sh` no longer works out what today's conventions reach;
  `affected.sh`'s list is now just the files that mean less than everything.
- **What each piece covered stays covered.** Other plugins using a plugin's classes: xMoney's
  two consumers (a `plugin.yml` plugin with `depend`, a Paper plugin with `join-classpath`) and
  the family checks that boot xMarket, xVote and xStats beside xMoney. `xmoney/hook-consumer`, which charged
  through the old core's Vault hook, is now a plain Paper plugin on Vault's API (optional,
  `join-classpath`), so CI still checks that a third-party Paper plugin finds xMoney standing in
  for Vault. `scripts/boot-test.sh`'s reload on a paused Paper server (#67) found only old-core
  jars; it's now `--paused-reload <name>`, which xSample's boot passes, since the rewrite's core
  runs a reload on the global region scheduler that a paused server stops.
- **Left alone:** `sandbox/m0` (the M0 spike, a Gradle build of its own that the root build never
  included) and `sandbox/n0`; `neoskript/`, a separate build that uses nothing from `core/src`.
