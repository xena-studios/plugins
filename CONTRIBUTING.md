# Contributing

Thanks for helping with xUtilities, zChat, xMoney, xTeleport, xBans, xVanish, xMarket, xVote, xBackup, xRewind, xLimits, xLimbo, xPlots and xStats. Everyone follows the [code of conduct](https://github.com/xena-studios/.github/blob/main/CODE_OF_CONDUCT.md). Security problems go to [SECURITY.md](SECURITY.md), never a public issue.

`main` is the Kotlin rewrite: every plugin's next major, on one shared core, for every platform it ships on ([ROADMAP.md](ROADMAP.md)). Today's Java plugins live on the `maintenance` branch, with their own build and releases; fixes to today's majors go there.

## Issues

[Open an issue](https://github.com/xena-studios/plugins/issues/new/choose) and pick a form; it asks for what we need. For questions, see [SUPPORT.md](SUPPORT.md).

Spotted a mistake in the docs? Most pages at [plugins.xenastudios.co](https://plugins.xenastudios.co) have an **Edit page** link.

## Building

Needs JDK 25 to run Gradle; the Fabric and NeoForge builds also want JDK 17 and 21 (their older Minecraft lines compile through toolchains), and the boot scripts want the JDK each server needs (8 for Spigot 1.8.8). The wasmWasi tests run on a Node.js that Kotlin's Gradle plugin downloads. The docs need Node 24 (see [docs/README.md](docs/README.md)).

```sh
./gradlew build                                # compile, test on the JVM and wasmWasi, check every jar's budget and API lists
./gradlew :<plugin>:bukkit:runServer           # a Paper server with the plugin's shrunk jar, in <plugin>/bukkit/run/ (runFolia for Folia)
./gradlew -p core/platform-fabric build        # the Fabric mods: a Gradle build of its own, one node per Minecraft line
./gradlew -p core/platform-neoforge build      # the NeoForge mods and Forge 1.20.1's, likewise
./gradlew :<plugin>:common:updateXenaManifest  # after changing a command, setting or message: the docs' reference in docs/src/generated/<plugin>/
./gradlew :<plugin>:api:updateKotlinAbi        # after a deliberate API change: rewrite <plugin>/api/api/ (xena.kmp-api's ABI validation)
./gradlew :<plugin>:bukkit:updateApiFloor      # after a call the floor lacks, behind a check: rewrite <plugin>/bukkit/api-floor.txt
./gradlew build -PupdatePins                   # after bumping a library downloaded at runtime: rewrite gradle/library-pins.txt
```

The Fabric and NeoForge builds aren't projects of the root build ([decisions/2026-11-24-platform-fabric.md](decisions/2026-11-24-platform-fabric.md)): a plugin's `fabric/` and `neoforge/` are branches of `core/platform-fabric` and `core/platform-neoforge`, which build the core's modules and the plugin's `common/` from the root build. Sponge and Minestom adapters have `api-floor.txt` and `api-newest.txt` (`updateApiFloor`, `updateApiNewest`), checked against API 8 or Minestom's floor and the newest.

### Boot tests

Every adapter is booted on real servers, each platform by its own script; each takes the checks files beside the adapter (`boot-checks.txt` and the rest: console commands and what they must log).

| Platform | Script | Example |
|---|---|---|
| Paper, Folia, Spigot and the forks | `scripts/boot-test.sh` (through each plugin's `bukkit/boot.sh`) | `xutilities/bukkit/boot.sh paper 26.3 --java <JDK 25 home>` |
| Fabric | `scripts/boot-fabric.sh` | `scripts/boot-fabric.sh --version 26.3 --checks xutilities/fabric/boot-checks.txt core/platform-fabric/build/libs/xutilities-fabric-*+26.3.jar` |
| NeoForge, Forge 1.20.1 | `scripts/boot-neoforge.sh` (`--loader forge`) | `scripts/boot-neoforge.sh --version 26.3 --checks xutilities/neoforge/boot-checks.txt core/platform-neoforge/build/libs/xutilities-neoforge-*+26.3.jar` |
| Sponge | `scripts/boot-sponge.sh` | `scripts/boot-sponge.sh --version 1.16.5-8.2.0 --checks xutilities/sponge/boot-checks.txt xutilities/sponge/build/r8/xUtilities-Sponge.jar` |
| Minestom | `scripts/boot-minestom.sh` (in core/platform-minestom's test server) | `scripts/boot-minestom.sh --version 1.21.11 --checks xutilities/minestom/boot-checks.txt xutilities/minestom/build/r8/xUtilities-Minestom.jar` |
| Hytale | `scripts/boot-hytale.sh` | `scripts/boot-hytale.sh --checks xutilities/hytale/boot-checks.txt xutilities/hytale/build/r8/xUtilities-Hytale.jar` |
| Velocity, BungeeCord, Waterfall | `scripts/boot-proxy.sh`, alone or in front of a backend | see below |

Each script's header lists its options; run one with no arguments for its usage. The jars come from `./gradlew assemble` (R8's shrunk jars in `build/r8/`, as a release ships) or the Fabric and NeoForge builds' `collect`. `scripts/server-jar.sh` gets the servers that can't be downloaded directly: Spigot through [BuildTools](https://www.spigotmc.org/wiki/buildtools/) (`BUILDTOOLS_JAVA` is the JDK it runs on), and PandaSpigot, Leaf, Leaves, ShreddedPaper and Canvas from their own downloads. Pass `--jvm -Dxena.debug.paste=false` to a boot by hand (the plugins' `boot.sh` and the Fabric script set it), or `/<plugin> debug` uploads its report.

The core's sample plugin, xSample (`core/core-testing/sample`), is built for every platform and boots in every cell; its checks run the platform's own (schedulers, files, the event bridge, text) at startup. On Paper its boot also passes `--paused-reload xSample`: a second, empty server waits for Paper to pause it and runs `/xsample reload`, since the core runs a reload on the global region scheduler, which a paused server stops ([#67](https://github.com/xena-studios/plugins/issues/67)). The family test boots xSample beside xTwin (`core/core-testing/twin`), a second plugin with its own relocated core, and the plugins beside each other, and checks they share the family's board, player cache and folder:

```sh
./gradlew :core:core-testing:sample:bukkit:assemble :core:core-testing:twin:bukkit:assemble
core/core-testing/sample/bukkit/boot.sh "$(scripts/server-jar.sh spigot 1.8.8 | sed -n 's/^jar=//p')" --java <JDK 8 home> \
  --checks core/core-testing/twin/family-checks.txt core/core-testing/twin/bukkit/build/r8/XTwin.jar
```

The loader (`core/core-loader`) is boot-tested on servers older than Paper's downloads, with a BuildTools jar and the JDK that server needs. `--logged` checks how the stdlib got there: `through URLClassLoader.addURL` on Java 8, `through the JDK's trusted lookup` on 9 and later, `Loaded library` where the server reads `libraries:`. `-DIReallyKnowWhatIAmDoingISwear` skips old Spigot's 20-second wait over its age:

```sh
./gradlew :core:core-loader:sandbox:assemble
scripts/boot-test.sh --server spigot-1.8.8.jar --java <JDK 8 home> --jvm -DIReallyKnowWhatIAmDoingISwear=true \
  --checks core/core-loader/sandbox/boot-checks.txt --logged "through URLClassLoader.addURL" \
  core/core-loader/sandbox/build/libs/LoaderSandbox.jar
```

The proxies boot alone (platform checks, console commands and, with `--startup-budget`, startup) or in front of a backend (Paper behind Velocity through modern forwarding, Spigot behind BungeeCord), where a real client joins through the proxy while a plugin's two sides talk over the proxy layer ([decisions/2026-11-25-the-proxy-layer.md](decisions/2026-11-25-the-proxy-layer.md)). A plugin's network test (`<plugin>/bukkit/network.sh`, or its proxy side's `network-checks.txt`) runs this way:

```sh
./gradlew :core:core-testing:sample:velocity:assemble :core:core-testing:sample:bukkit:assemble
scripts/boot-proxy.sh --proxy velocity --java <JDK 25 home> --backend paper --backend-version 1.21.11 --backend-java <JDK 21 home> \
  --backend-plugin core/core-testing/sample/bukkit/build/r8/XSample.jar --grant 'Joiner=xsample.*,xsample.admin' \
  --checks core/core-testing/sample/velocity/pair-checks.txt core/core-testing/sample/velocity/build/r8/XSample-Velocity.jar
```

Real clients join with a `client:` step (`scripts/budgets/bots/client.js`, mineflayer, so Node.js is needed): each adapter's `*client-checks.txt`, with `--seed scripts/boot-seeds/client` so Joiner is an operator. Mineflayer joins up to 26.1, so on Fabric and NeoForge they run on the 1.20 and 1.21 lines ([decisions/2026-11-27-real-clients-on-fabric.md](decisions/2026-11-27-real-clients-on-fabric.md)). A client step must not depend on the random world: build the spots it needs with `/setblock`, summon mobs with `{NoAI:1b}`, and wait for the exact message it expects.

The Boot workflow runs all of it: per pull request the platforms it touches at their floor and newest, the whole matrix nightly.

### Performance budgets

The runtime budgets in ROADMAP.md ("Fast, robust, light") are checked two ways, neither part of `build`, since each takes minutes and wants a quiet machine:

```sh
# The core's hot paths under JMH (markup, messages per language, the event bus, commands,
# config reads), against core/core-benchmarks/budgets.txt: bytes allocated per call held
# close, times loosely. Fails the build when one is over.
./gradlew :core:core-benchmarks:checkBenchmarks
# A real Paper server with a shrunk jar: startup (median of 3 boots), idle and 10-bot tick
# cost from async-profiler, heap and metaspace, against gradle/perf-budgets.txt.
./gradlew :xutilities:bukkit:assemble
scripts/budgets/check.sh --java <JDK 21 home> xutilities/bukkit/build/r8/xUtilities.jar
```

The Boot workflow runs both: its `budgets` job is one matrix line per plugin, and the 10-bot load runs nightly. GitHub's runners have two cores, so reproduce a startup or metaspace number in a two-core container (`docker run --cpus=2`), with nothing else booting. `check.sh` exits 0 within every budget, 1 over one, 2 on a usage error and 3 when the measurement itself failed (a download, a server that didn't start, bots that didn't join). It needs Node.js for the bots (`--bots 0` skips them) and fetches Paper, async-profiler (pinned by SHA-256) and the bots' packages into `.cache/`. The report is `build/budgets/report.md`, and the job summary on GitHub Actions. On Linux, async-profiler wants `sysctl kernel.perf_event_paranoid=1`. `--record-startup` writes a plugin's `startup-classes.txt`, which the shim preloads. The first plugin to enable gets the 150 ms first-plugin budget.

## How it fits together

| Folder | What it is |
|---|---|
| `core/` | The shared core, which every plugin carries relocated into its own package: `core-common` (Kotlin Multiplatform, the JVM and wasmWasi: config, i18n, markup, commands, modules, the scheduler, the family), `core-api` (what plugin APIs share), `core-jvm`, `core-loader` (the Java shims and the library loader), `core-testing` (the fake platform, xSample and xTwin), one `platform-<name>` per platform, `core-benchmarks` and `core-fuzz` |
| `build-logic/` | The Gradle conventions: `xena.kmp`, `xena.kmp-api` and `xena.kotlin-jvm` for Kotlin modules, `xena.java8` for the loader's Java, `xena.fetched-libraries` for jars that download libraries at runtime, `xena.r8` for a jar shrunk with R8 against its line in `gradle/jar-budgets.txt` and, on Bukkit, against its floor's API (`checkApiFloor`), `xena.fabric-mod`, `xena.neoforge-mod`, `xena.sponge-plugin`, `xena.minestom-library` and `xena.hytale-plugin` for those platforms' jars, `xena.manifest` for the docs' reference, and `xena.release` for a plugin's release |
| `xutilities/`, `zchat/`, `xmoney/`, `xteleport/`, `xbans/`, `xvanish/`, `xmarket/`, `xvote/`, `xbackup/`, `xrewind/`, `xlimits/`, `xlimbo/`, `xplots/`, `xstats/` | The plugins, each with its own README: `api/` (its public API), `common/` (all its logic) and a thin adapter per platform it ships on |
| `neoskript/` | NeoSkript, a Gradle build of its own (below) |
| `sandbox/` | Spikes kept for the record, each a build of its own: `m0` (M0's measurements), `n0` (NeoSkript's) |
| `scripts/` | `affected.sh` and its test `affected-test.sh`, `decisions.ts` (writes DECISIONS.md), the boot scripts above, `budgets/check.sh` (the runtime budgets on a real server), `server-jar.sh`, `changelog.sh`, `new-minecraft.sh`, `new-rewrite-plugin.ts` (a new plugin's code), `release.ts` |
| `docs/` | plugins.xenastudios.co (Fumadocs on TanStack Start) |

A plugin's `common/` holds everything it does: its config schema (`ConfigSchema`, with migrations from today's configs), its messages in `lang/en.yml` and the other languages, its commands (`CommandTree`), modules and API, written against the core's `Platform`. Each adapter only starts it on that platform's core (`BukkitPlatform`, `FabricPlatform` and the rest) and hands it the platform's registrars. Its tests run on `core-testing`'s `FakePlatform`.

[DECISIONS.md](DECISIONS.md) explains why things are built this way, one file per decision in [`decisions/`](decisions/). Read the parts your change touches.

## What a change has to keep true

These keep the plugins fast and dependable on a busy server. A change that breaks one won't be merged.

- **`common` stays platform-neutral.** No `java.*` and no platform's API in `commonMain`: the wasmWasi build fails when one creeps in. JVM-only code goes in `jvmMain`, and anything a platform does goes behind the core's interfaces, in the adapter.
- **No repeating tasks**, unless a feature can't work without one, and then only while it's on.
- **Listeners only while their feature is on.** A feature that's off costs nothing.
- **Do the work once.** Parse messages, compile patterns and read config when the config loads, not on every event.
- **Nothing slow on a server thread at startup.** Read only `config.yml` there; translations, databases and everything else load off it.
- **Every setting applies on reload.** No "restart to apply". The one exception is where a plugin keeps its data (`storage`, and the `network` settings that share it), when the plugin must read that data before anyone joins; its Configuration page then says so.
- **Old configs and databases keep working.** Settings that moved are carried forward by the schema's migrations, today's files are copied aside first, and going back to today's jar keeps working or has a documented, tested downgrade.
- **Every platform's threading holds.** Schedule through the core's scheduler (`Where.Global`, `Where.Async`, a player's or a region's), never a server's own: it's right on Folia's regions, on a paused Paper server and everywhere else.
- **The oldest server still runs it.** A Bukkit adapter compiles against Spigot 1.8.8's API; anything newer is called only after checking the server has it, in a class only newer servers load, and listed in `api-floor.txt` (`checkApiFloor` fails otherwise).
- **Nothing copied between plugins.** Code a second plugin needs moves to the core, in its own pull request first; `./gradlew build` fails when the same Java is in two modules ([#48](https://github.com/xena-studios/plugins/issues/48)).
- **The jar stays within its budget,** its line in [`gradle/jar-budgets.txt`](gradle/jar-budgets.txt) (500 KiB is the target; a line over it says why). Going over usually means a library got shaded in by mistake. Startup, heap and metaspace stay within `gradle/perf-budgets.txt`; the Bukkit family's metaspace is close to its limit, so a core change adds no class loaded at startup.
- **Every message is translatable:** in `lang/en.yml`, with the other languages (de, es, fr, pt-BR, ru, pl, zh-CN) drafted and marked for review.

## Tests

| Kind | What it covers |
|---|---|
| Unit tests (`kotlin.test`) | A plugin's logic, in `common/src/commonTest`, run on the JVM and wasmWasi against `core-testing`'s fakes (`FakePlatform`, `FakeCommandSource`, `FakeDatabase` and the rest); adapters' own code in their `src/test`. A test that waits on another thread waits for the exact line it expects, with a timeout, never a fixed sleep. |
| Boot checks | Each adapter's `boot-checks.txt` and the other checks files beside it: console commands the Boot workflow runs on real servers of each platform, at the floor and the newest, and what each must log. Add a line for each new command or feature. |
| Real clients | `*client-checks.txt`: what a mineflayer client sees, joining a real server. |
| The docs' reference | Each plugin's commands, permissions, config and messages, compared with `docs/src/generated/<plugin>/` by `checkXenaManifest`. After changing one, run `./gradlew :<plugin>:common:updateXenaManifest` and commit the result. |
| MySQL | The database code against a real MySQL or MariaDB, when `XR_MYSQL=host:port:database:user:password` is set, as CI sets it. Skipped otherwise. |
| Fuzz and benchmarks | `core/core-fuzz` (Jazzer, on the parsers; the Fuzz workflow) and `core/core-benchmarks` (above). |

## Pull requests

1. Branch from `main` (or fork).
2. Make the change, with its tests and the docs pages that describe it.
3. Add a line to the plugin's `CHANGELOG.md`, under its current section (`## <version> (unreleased)` until its release). Write it for server owners: what changed for them, not how.
4. Run `./gradlew build` (and the Fabric and NeoForge builds if the change reaches them) and open the PR.

CI builds and tests (the Plugins workflow), boots on every platform (the Boot workflow), checks the scaffolder still makes a plugin that builds (Scaffold) and runs CodeQL. `main` requires `plugins-ok`, `boot-ok`, `docs-ok` and `neoskript-ok`. Each workflow skips what a change doesn't touch, so a docs-only PR doesn't wait for boot tests. On a PR, the Plugins workflow builds and tests only the plugins it changes and any that use them, and the Boot workflow boots only the platforms it touches; a change to the core's modules builds every plugin, and a change to `build-logic/`, `gradle/`, the root build files or `scripts/` checks everything, unless `scripts/affected.sh` lists the file as reaching less (a platform's convention or boot script boots only that platform). Every push to `main` checks everything. To see what a PR would run: `git diff --name-only main | scripts/affected.sh`, with bash 4 or newer (macOS's own is 3.2); `scripts/affected-test.sh` checks those rules, case by case. PRs and issues get labelled by plugin automatically.

Commits follow [Conventional Commits](https://www.conventionalcommits.org) with the plugin as scope, or `core` for shared code: `fix(zchat): keep the reply target through a reload`, `feat(xlimbo): ...`, `docs: ...`, `build: ...`.

Contributions are licensed under [GPL-3.0-only](LICENSE).

## Decisions

A choice someone will later ask "why?" about (a library, a limit, a design that rules something out) gets a decision: one file in [`decisions/`](decisions/), named `<date>-<slug>.md` for the day it's settled and a few words of its title, such as `decisions/2026-11-24-smaller-jars.md`. Its first line is `# <title> (<date>)`, with the same date; then why, and what was measured. Link one from another as `decisions/<file>.md` (`../decisions/<file>.md` from a folder).

Don't edit `DECISIONS.md` in the same PR: it's the index, written by `node scripts/decisions.ts`, and leaving it alone is what keeps two PRs that each add a decision from conflicting ([why](decisions/2026-11-24-decisions-one-file-each.md)). The Docs workflow runs `node scripts/decisions.ts --check`, which fails on a misnamed file or a wrong row and notes the decisions not listed yet; release PRs (`scripts/release.ts`) list them. Changing a decision's title or file name changes its row, so then run `node scripts/decisions.ts` and commit the index too.

## Adding a plugin

Plan it in a [New plugin issue](https://github.com/xena-studios/plugins/issues/new?template=new_plugin.yml). Then:

1. **Its brand,** in [xena-studios/brand](https://github.com/xena-studios/brand) (its `pnpm new-plugin <id> <Name> <category>`, with `released: false`): a glyph, an accent that stays clear of every other Xena accent, and its entry in the brand catalog, where a plugin's name, words and colours live. Then `pnpm brand:sync` and `pnpm catalog` in `docs/` put it in the site's lists, the labels and the issue forms, hidden until it ships. Check the id is free as a Modrinth slug, and reserve it as a draft in the xena-studios organization: the update checker reads that slug's versions.
2. **Its code:**

   ```sh
   node scripts/new-rewrite-plugin.ts xshop Shop --platforms    # <id> <Name> [--platforms[=bukkit,fabric,...]] [--no-build | --no-mods]
   ```

   It writes `xshop/api` (`xena.kmp-api`, its signatures committed in `xshop/api/api/`), `xshop/common` (`xena.kmp`: a config, permissions and a `/xshop` command, with a test on the fake platform) and, with `--platforms`, an adapter for each platform (`bukkit`, `fabric`, `neoforge`, `sponge`, `minestom`, `hytale`, `velocity`, `bungee`, or the ones named) that starts the plugin and registers its command, with its `boot-checks.txt`. It gives each jar a line in `gradle/jar-budgets.txt` and the Fabric and NeoForge mods their branch in those builds' `settings.gradle.kts`, writes the API's signatures and the adapters' API lists, and builds it all, those two builds included (`--no-mods` skips them, `--no-build` builds nothing). `settings.gradle.kts` includes the new folders on its own, and `scripts/affected.sh` builds only them when only they change. CI runs it end to end (`scaffold.yml`).
3. **The rest, by hand,** as the plugins before it have them: the TODOs the script leaves (config, lang files, the update checker and bStats in each adapter); `CHANGELOG.md` with `## 1.0.0 (unreleased)`; `README.md`; the store page as `modrinth.draft.md`, which nothing publishes until its release renames it; the docs pages at `docs/src/content/docs/<id>/`, its line in `docs/src/data/versions.json` (`"unreleased"`, so its pages stay at `/<id>/next/`) and in [`docs/src/data/related.json`](docs/src/data/related.json) (each Modrinth page's "More from Xena Studios"); its release project (`xena.release` on the Bukkit adapter, as xUtilities' has it); its cells in `.github/workflows/boot.yml` and its line in the `budgets` job's matrix; and a decision file.

## NeoSkript

[`neoskript/`](neoskript/) is NeoSkript, the drop-in replacement for Skript, moved here with its history ([#201](https://github.com/xena-studios/plugins/issues/201)). Until N1 ([#203](https://github.com/xena-studios/plugins/issues/203)) joins it to the root build it's a Gradle build of its own: run `./gradlew build` in `neoskript/`. Its [README](neoskript/README.md) and [test harness](neoskript/test-harness/README.md) say how it's built and tested. On top of the rules above, a NeoSkript change keeps these true:

- **Scripts behave exactly as on Skript 2.17,** messages and quirks included. Where matching is hard, change NeoSkript (parser, types, values) rather than list a difference. The one other allowed difference is a fix of something genuinely broken in Skript (a bug, data loss, a crash): name it as a fix and teach the differential about it, so it isn't taken for a regression.
- **No script or config change can crash NeoSkript, leak, or leave it half-working.** A bad script is an error on its line; reloads and `/sk disable all` leave no classes, listeners, tasks or commands behind; config.yml never crashes or silently resets; variables are never lost. The reload soak, the fuzzers and the config robustness tests prove it, so add to them with the change.
- **The differential stays at 100%.** The `differential` scenario runs every unit on NeoSkript and on real Skript and fails on any unit not listed as a known difference. Where Skript itself varies between runs, NeoSkript gives its most common answer. To see what Skript really does, run a throwaway Skript server from a copy of a harness run's server folder, and read Skript's source in `neoskript/test-harness/build/corpus/skript/`.
- **A fuzz test failing after you add a `.sk` file is usually the fuzzer:** `ScriptFuzzer` builds its cases from the scripts in the repository, so a new script changes them.
- **Stop only what you started.** Other people and agents run harness servers and Gradle builds on the same machines: never `pkill` or `killall` by name; stop the PIDs you recorded, or let the harness stop its servers.

CI: the NeoSkript workflow builds it and runs the harness's smoke scenarios on Paper and Folia, 1.21.4 and 26.3 (`neoskript-ok`); the NeoSkript Skript baseline runs the rest weekly and on harness changes; NeoSkript CodeQL scans its Java; the NeoSkript website workflow builds neoskript.dev and deploys it from `main`. Every push to `main` that passes replaces the `neoskript-dev` prerelease.

**Releasing NeoSkript,** by hand until N1 puts it in the release pipeline (the Release workflow ignores `neoskript-*` tags): build with `./gradlew :neoskript-plugin:shadowJar -Pversion=<version>` in `neoskript/`, boot it with the harness's `neoskript-boot` scenario on all four servers, tag the commit `neoskript-v<version>`, make its GitHub release with the jar and its `SHA256SUMS` (`--prerelease` for a beta, and `--latest=false` so the plugins' releases stay on top), then upload it to Modrinth (project `neoskript`).

## Releasing

Nothing ships yet: the rewrite's majors are released together once every plugin has run on our own servers (ROADMAP.md, Release). Today's majors release from `maintenance`, by that branch's own `release.yml` and its CONTRIBUTING.md. For maintainers, with Node 24 and the GitHub CLI (`gh`), from an up-to-date `main` with a clean working tree:

**How a release works.** [`release.yml`](.github/workflows/release.yml) is the release ([decisions/2026-11-27-the-release-set.md](decisions/2026-11-27-the-release-set.md)). Each plugin's project on `xena.release` lists every jar it ships (`xenaRelease`), and one run releases one plugin or the whole set to GitHub (with `SHA256SUMS` and build attestations), Modrinth, Hangar (Paper, Velocity, Waterfall), voxel.shop and CurseForge, and writes the SpigotMC and BuiltByBit update posts to paste. A store is skipped until the plugin's `xenaRelease` has its id (`hangarId`, `voxelId`, `curseForgeBukkitId`, `curseForgeModsId`, `curseForgeHytaleId`). Every jar is built and every store's request for every plugin checked against that store's schema and lists before anything is uploaded; then each store is its own job with only its own token, so rerun just the one that failed.

1. **Open the release pull request:** `node scripts/release.ts --together` (every plugin still `unreleased` in `docs/src/data/versions.json`, or name them). It takes `(unreleased)` and its note off each changelog section, deletes `"unreleased"` from each line (the site's switch), renames a new plugin's `modrinth.draft.md` to `modrinth.md` and moves a released plugin's `modrinth.next.md` (its page for the new major) over `modrinth.md`, adds the release to `docs/src/data/releases/<plugin>.json` with each jar's size and SHA-256, and regenerates the catalog and DECISIONS.md. The jars' facts are CI's, never a local build's (R8's bytes differ between machines): first run a dry run on main (`gh workflow run release.yml --ref main -f tags=all`), then pass its run id with `--from-run <id>`, or a release folder with `--site-data <dir>`. `--dry-run` prints it all and changes nothing; `--no-push` commits without pushing. The Release workflow's dry run on that pull request builds every jar again and fails if one differs from what the releases files record.
2. **Merge it** once its checks pass, and wait for the Plugins workflow on `main`'s merge commit.
3. **Release it:** `node scripts/release.ts --tag <pr-number>` checks each version and changelog at the merge commit and that the Plugins workflow passed there, then starts one Release run for every plugin (`--dry-run` shows the command). That run makes each `<plugin>-v<version>` tag with its GitHub release. A real run refuses a changelog section still marked `(unreleased)` or a site line still `unreleased`.

**Dry run:** Actions → Release → Run workflow with `tags: all` (every plugin at its build's version) or a list of tags, `dry-run` ticked; pull requests touching the release code run it too. Locally: `./gradlew -p core/platform-fabric collect`, then `./gradlew <project>:releaseAssemble <project>:releasePublish -Pxena.release.root=release -Pxena.release.dryRun=true` for each project, which leaves each store's checked request in `release/<plugin>/dry-run/`. CurseForge needs `CURSEFORGE_TOKEN` in the `release` environment. A plugin's store page is `releaseStorePage` (`-Pxena.release.dryRun=true` checks and prints it).

**The APIs on Maven Central.** A plugin with an `api/` folder also releases `co.xenastudios.<plugin>:<plugin>-api` and `<plugin>-api-bukkit` ([decisions/2026-11-27-the-apis-on-maven-central.md](decisions/2026-11-27-the-apis-on-maven-central.md)), made from the classes its shipped Bukkit jar has, with sources and Dokka's javadoc. `releaseAssemble` writes the unsigned bundle into `release/<plugin>/maven/`; `releaseMavenCentral` checks it against Central's requirements; release.yml's `maven` job signs it with `gpg` and uploads it to the Central Portal, with the `release` environment's `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD`, `SIGNING_KEY` and `SIGNING_PASSWORD`. `./gradlew <project>:releaseApiDocs` writes the API's HTML reference to its `build/dokka/api`.

**A plugin's first release.** Before tagging it, take `released: false` off its entry in the brand repo's `scripts/plugin-brand.ts`, rebuild there (`pnpm build:plugins`) and merge that; then `pnpm brand:sync` and `pnpm catalog` in `docs/` put it on the family's banners and take "Coming soon" off the README and the site. Once the release has put its first version on Modrinth, fill in the project's disclosures on modrinth.com and submit it for review. Until Modrinth approves it, its page there is a 404 to everyone else, so its id stays in [`docs/src/data/modrinth.json`](docs/src/data/modrinth.json) (the release puts it there): nothing links its Modrinth page, its README row and the other plugins' Modrinth pages link its docs, and its download page lists its GitHub releases. `pnpm catalog:check`, which CI runs, fails on a link to it. When Modrinth approves it, take it off the list, point its README's Download link at Modrinth, and run `pnpm catalog`. xenastudios.co lists the plugins by hand (xena-studios/website, `src/components/sections/Plugins.astro`): add it there too, with a Modrinth link only once it's approved.

Each plugin's Modrinth and Hangar page is its `modrinth.md` (a new plugin's is `modrinth.draft.md` until its release renames it; a released plugin's page for its next major is `modrinth.next.md`, which the release pull request moves over `modrinth.md`). Each CurseForge project's description is `<plugin>/curseforge-<bukkit|mods|hytale>.md`: CurseForge's upload API can't edit descriptions, so a change there is pasted into the project's Description tab by hand (decisions/2026-11-29-curseforge-projects.md). [`modrinth.yml`](.github/workflows/modrinth.yml) publishes it whenever it changes on `main`, through the plugin's `releaseStorePage`, which checks it against both stores' limits first, and every release publishes it again, so **edit the file, never the page on Modrinth or Hangar**. voxel.shop's API can't edit a resource's page, so that one is kept by hand. Text between `<!-- modrinth_exclude.start -->` and `<!-- modrinth_exclude.end -->` is left out. Dry run: `./gradlew <project>:releaseStorePage -Pxena.release.dryRun=true`.

**Hangar, voxel.shop and CurseForge.** A plugin is published to each only once it has a project there. Make the project on [Hangar](https://hangar.papermc.io) under the Xena Studios organization, named as the plugin (`xPlots`), with its summary, icon and the Folia tag if it runs on Folia; the free resource on [voxel.shop](https://voxel.shop), with its page copied from `modrinth.md`; the projects on CurseForge. Then add their ids to the plugin's `xenaRelease` (`hangarId = "xPlots"`, `voxelId = 1234`, the number at the end of the resource's link, `curseForgeBukkitId`, `curseForgeModsId`, `curseForgeHytaleId`). Until then, releases and page syncs skip that store. A new voxel.shop resource also takes no updates until voxel.shop's staff approve it, so until then releases skip it with a warning. Versions with a `-` go to Hangar's Snapshot channel and are marked beta on voxel.shop. The `release` environment holds `HANGAR_API_TOKEN` (an organization API key with `create_version` and `edit_page`), `VOXEL_API_KEY` (with "Post Updates") and `CURSEFORGE_TOKEN`.

## Updates

- **Dependencies:** [Renovate](https://docs.renovatebot.com) opens PRs on Monday mornings ([`renovate.json`](renovate.json), on top of the [org settings](https://github.com/xena-studios/.github/blob/main/renovate-config.json)). Minor and patch updates come in one PR that merges itself once CI passes; majors wait for review. WorldGuard and WorldEdit stay on the newest builds for Java 21 (xPlots boots against Modrinth's jars, pinned in `xplots/bukkit/boot.sh`), and xBackup's downloaded libraries (pinned by SHA-256) get a PR of their own, merged by hand. So does the rewrite's Kotlin, whose stdlib is downloaded too: its PR fails until `./gradlew build -PupdatePins` has updated `gradle/library-pins.txt`. The minimum Paper in `gradle/libs.versions.toml` is never bumped automatically, because raising it drops servers.
- **New Minecraft versions:** [`minecraft.yml`](.github/workflows/minecraft.yml) runs on Mondays, or by hand (**Actions → New Minecraft → Run workflow**). When Paper has a stable build of a newer version, it opens a PR that adds it to `xena.gameVersions` and moves the boot tests onto it. Merge it if the checks pass; Modrinth lists the new version from each plugin's next release.
