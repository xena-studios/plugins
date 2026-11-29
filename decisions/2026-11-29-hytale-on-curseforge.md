# The Hytale jars in the release, for CurseForge's Hytale projects, dry run only (2026-11-29)

M19 (#136): each plugin built for Hytale (xUtilities, zChat, xBans, xMoney, xTeleport, xVanish,
xStats) releases its Hytale jar with its other jars, `jar("hytale")` in its `xenaRelease` with
`ReleasePlatform.HYTALE`, which goes to GitHub and to CurseForge's Hytale project only
(`CurseForgeClass.HYTALE`, through `legacy.curseforge.com`; Modrinth and Hangar don't list Hytale).
The pipeline had the Hytale class, its store task (`releaseCurseForgeHytale`) and its slot in the
Release workflow's matrix already ([2026-11-28-platform-hytale.md](2026-11-28-platform-hytale.md));
this adds the jars.

**For the owner, before the first release (nothing here is published until then):**

1. Make each plugin's Hytale project on CurseForge, and put its id in the plugin's `xenaRelease`
   as `curseForgeHytaleId = <id>` (`<plugin>/bukkit/build.gradle.kts`, beside `jar("hytale")`).
   Until an id is set, a dry run prints the upload it would make and says "(no HYTALE project id
   yet: a real release skips this)", and a real release skips CurseForge's Hytale project.
2. The jar's game version is the Hytale release it's built against, `hytale-server` in
   `gradle/libs.versions.toml` (`0.7.7` today). CurseForge's names for Hytale's versions aren't
   known here: run the Release workflow by hand as a dry run with `CURSEFORGE_TOKEN` set, which
   looks the names up read-only and fails if none matches, and change `gameVersions` if
   CurseForge names it otherwise.
3. Each page and each jar says "experimental, not yet tried in-game" until someone with the game
   has played on it (the lead's decision, [2026-11-29-xutilities-on-hytale.md](2026-11-29-xutilities-on-hytale.md)).

No ids, tokens or uploads are in this repository; the dry run was run on this branch by hand
(the Release workflow's pull-request trigger covers the release code, not the plugins' build files).
