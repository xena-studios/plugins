# CurseForge projects for every plugin, made ahead of the release (2026-11-29)

The release uploads each plugin's jars to up to three CurseForge projects (ROADMAP.md, the store
table): Bukkit plugins, mods, and Hytale. None existed, so the release skipped CurseForge. The owner
signed in and asked for them to be made now, so CurseForge's review is behind us by release day.

- **One account, the owner's.** The upload token (`xena-release`) is `CURSEFORGE_TOKEN` in the
  `release` environment.
- **Made with CurseForge's author console**, not by hand, with the same inputs for each:
  - the brand repo's `plugins/<id>/icon.png` as the logo;
  - a one-line summary that names the class's platforms;
  - GPLv3;
  - third-party distribution allowed;
  - comments off.
- **Descriptions:**
  - The Bukkit projects take today's Modrinth page (`<plugin>/modrinth.md`) without its badge row.
  - The mod and Hytale projects take a short page: banner, tagline, summary and what the platform needs, with links to the docs, issues and source.
  - CurseForge's upload API can't edit descriptions, so the release PR's store-page switch doesn't reach them. At the release, update each description by hand, or in the author console, to the new major.
- **Names:** a CurseForge name must be unique within a game.
  - **Bukkit:** the plugin's name, or "<name> by Xena Studios" where another project already has it: xUtilities, zChat, xVote and xVanish.
  - **Mods:** "<name> for Fabric & NeoForge"; the jars include Forge 1.20.1 too, as the summary says.
  - **Hytale:** the plugin's name.
  - Names and slugs can be changed in the console before the first file.
- **Not public yet.** A CurseForge project goes live only once its first file is approved. The first files are the release's, so nothing shows until then.
- **xVanish, xMarket and xLimits** were made once their brand entries existed (brand#34). Their banners are linked from the brand repo's main branch until the next brand release puts them on `brand@1`. xLimbo has a Bukkit project only: it is Paper-only by design.

| Plugin | Bukkit | Mods | Hytale |
|---|---|---|---|
| xUtilities | 1841078 | 1841093 | 1841103 |
| zChat | 1841082 | 1841094 | 1841104 |
| xMoney | 1841083 | 1841095 | 1841105 |
| xTeleport | 1841084 | 1841096 | 1841106 |
| xBans | 1841085 | 1841097 | 1841107 |
| xStats | 1841086 | 1841098 | 1841108 |
| xBackup | 1841087 | 1841099 | |
| xRewind | 1841088 | 1841100 | |
| xPlots | 1841089 | 1841101 | |
| xLimbo | 1841090 | | |
| xVote | 1841092 | 1841102 | |
| xVanish | 1841159 | 1841162 | 1841165 |
| xMarket | 1841160 | 1841163 | |
| xLimits | 1841161 | 1841164 | |
