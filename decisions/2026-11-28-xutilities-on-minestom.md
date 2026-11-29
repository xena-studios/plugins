# xUtilities on Minestom, and Maven Central for every Minestom library (2026-11-28)

xUtilities 3.0's Minestom library (M18, #138), `co.xenastudios.xutilities:xutilities-minestom`, in `xutilities/minestom`, on platform-minestom ([2026-11-28-platform-minestom.md](2026-11-28-platform-minestom.md)). Like every platform added before the release, it goes into 3.0.0, the unreleased version. What wasn't obvious:

- **The server's program starts it:** `XUtilitiesMinestom.start()` after `MinecraftServer.init()`, before `server.start(...)`; `start(Path)` for another folder than `config/`, `stop()`, and `permissions(hook)`, which sets the one permission hook every Xena plugin reads. `docs/.../xutilities/minestom.mdx` has the Gradle and Maven lines, from the manifest (`<MinestomSetup plugin />`).
- **What a server without vanilla's mechanics can't do:** the workstation menus (an anvil's window has no logic in Minestom) and `/enderchest` (Minestom keeps no Ender Chests) say so when used, with the message `/ping` uses on a server without latencies (`unavailable`); a new `Features.enderChest` in common carries that reason, `null` everywhere else. Everything else works through Minestom's own API: game modes, flight, walking speed (the movement-speed attribute's base) and flying speed, rotation, latency, health, hunger, fire and harmful effects (by key, as on Sponge), item damage (`DataComponents.DAMAGE`), clearing, `/top` (each block's registry entry: `Block.isSolid()` is `solid()` from 26.x, which `checkApiNewest` caught), `/trash` (a chest of its own), sounds by key, and teleports, into another instance too.
- **`/back` hears deaths** (`PlayerDeathEvent`), its own teleports and those other plugins report through the API, as on Fabric and Sponge: Minestom has no teleport event.
- **No update checker on Minestom:** the library's updates come through the program's build, from Maven Central.
- **Booted:** console checks on Minestom's 1.21.11 and 26.2 builds, and a real client on 1.21.11 (`/fly` and `/heal` in German, `/gamemode`'s completion, `/back` after a death, a language change). The jar is 424 KiB.

## Maven Central for the Minestom libraries

`xena.release-api` now publishes a plugin's `minestom/` module beside its API, wherever there is one: `co.xenastudios.<plugin>:<plugin>-minestom`, in the same bundle as `<plugin>-api` and `<plugin>-api-bukkit`, which release.yml's `maven` job signs and uploads as before (nothing is published before the release milestone).

- **The jar is the shipped one,** the minestom module's R8 output, copied under the release project's own task (`minestomJar`): a publication can't name another project's output before it's built, with the configuration cache.
- **Its POM** names the Kotlin stdlib and snakeyaml-engine-kmp-jvm (which brings okio and urlencoder) as `compile` dependencies, at the versions the build pins, and Minestom's floor build as `provided`, so the program's own Minestom is used. The library carries the API's classes (the same relocated names `<plugin>-api` has), so a Minestom server needs only it.
- **Sources** are the API's relocated view plus the module's own; **javadoc** is the API's Dokka, the part of the library callers use.
- **Checked:** `./gradlew :xutilities:bukkit:releaseMavenBundle :xutilities:bukkit:releaseMavenCentral -Pxena.release.dryRun=true` writes and passes the three artifacts.
