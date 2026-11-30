# Fabric startup is budgeted, from CPU samples on the startup threads (2026-11-29)

#162 (Budgets): `scripts/budgets/check.sh` measured startup on Paper only.

- **How:** `scripts/budgets/fabric-startup.sh` boots the newest Fabric line once to set up (world,
  configs, libraries), then three timed boots, each with async-profiler's CPU samples (200 us, as
  the idle profile) from the JVM's start to 2 s after "Done (". A mod's startup is the CPU time
  on the main thread (where Fabric runs the entrypoints; it's `DestroyJavaVM` by the time the
  samples are written) and the server thread (what a mod queues for the server's start), in
  stacks through its packages (`fabric_startup.py`); the median of the boots. A Fabric mod has
  no shim to time it, as Bukkit's `Startup times` line does, and its start is spread over two
  threads, so it's sampled rather than read from the log. Waiting isn't counted; a mod's startup
  threads seldom wait in its code. async-profiler's download is shared with check.sh
  (`scripts/budgets/profiler.sh`).
- **CI:** boot.yml's `budgets-fabric` job, one cell per mod (each alone, so each is the first),
  on every pull request that changes something Fabric builds.
- **Measured on CI (ms, median of 3, newest line 26.3, two runs on different runners):** xBackup
  228 then 130 (after #367), xBans 147 / 205, xStats 141 / 194, zChat 178 / 132, xMarket 173 / 101,
  xVanish 131 / 167, xLimits 157 / 156, xRewind 131 / 150, xSample 146 / 119, xUtilities 131 / 130,
  xTeleport 104 / 127, xPlots 136 / 116, xMoney 127 / 110, xVote 109 / 97. The three boots of one
  job agree within about 10%; the same mod moves by up to 40% from one runner to the next.
- **Investigated:** xBackup's Fabric, NeoForge and Sponge entries read the family's settings and
  all eight lang files on the main thread, which its Bukkit entry stopped doing long ago; #367
  moved that to an async task (228 to 130 ms). What remains in every mod is the first YAML parse
  (the family's config and the mod's `config.yml`) and the first use of the stdlib's, the YAML
  parser's and the mod's own classes, on the main thread: Paper's path loads most of those ahead
  on another thread from the jar's startup list, which Fabric has no hook for before the
  entrypoint runs.
- **Budgets:** `fabric-startup-first-ms 250` (the highest reading, 205, plus the runner spread),
  `fabric-startup-ms 150` for a mod that isn't the first. Above Paper's 150 / 100 for the reasons
  above; tighten them if a startup list for Fabric (loaded on a thread from the entrypoint) is
  ever built.
