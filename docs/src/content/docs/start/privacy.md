---
title: Privacy
description: What the plugins send, and to whom.
sidebar:
  order: 6
---

Every connection the plugins make, what's sent, and how to turn it off.

## The update checker

Every plugin asks [Modrinth](https://modrinth.com) for its newest version at startup and every 24 hours. It's on by default; turn it off with `update-checker.enabled: false` in its config, and it makes no connections at all.

The whole request, from xUtilities 2.0.0 on Paper 1.21.11:

```
GET https://api.modrinth.com/v2/project/xutilities/version?loaders=["paper"]&game_versions=["1.21.11"]&include_changelog=false
User-Agent: xena-studios/xutilities/2.0.0 (contact@xenastudios.co)
```

That's the plugin and its version, the platform (`paper`, or `folia` on Folia) and the Minecraft version. Like any web request, it comes from your server's IP address; Modrinth's [privacy policy](https://modrinth.com/legal/privacy) covers what Modrinth does with it. Nothing about your players is sent. The other plugins send the same, with their own name in place of `xutilities`.

While Modrinth is still reviewing a plugin, Modrinth answers that it doesn't know it, so the plugin asks GitHub for its releases instead (xRewind 1.1.1, xPlots 1.0.2, xTeleport, xVote, xBans, xMoney, xStats and xBackup 1.0.1, and later):

```
GET https://api.github.com/repos/xena-studios/plugins/releases?per_page=100
User-Agent: xena-studios/xbans/1.0.1 (contact@xenastudios.co)
```

That's only the plugin and its version. GitHub's [privacy statement](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement) covers what GitHub does with it.

## bStats

Xena plugins send **[bStats](https://bstats.org)**, anonymous usage statistics shared by thousands of plugins, on Bukkit (Paper, Spigot, Folia and their forks), Sponge, Velocity, BungeeCord and Hytale: a random server ID, player count, server software and version, Minecraft, Java and plugin versions, operating system, CPU cores, online mode, and country (worked out by bStats from the IP address, which bStats doesn't store). They send nothing on Fabric, NeoForge, Forge or Minestom, which bStats has no platform for. (zChat 1.x sent bStats too; zChat 2 and xLimbo 1 didn't.)

Turn it off for every plugin at once, wherever bStats keeps its switch:

| Platform | Switch | On unless you turn it off? |
| --- | --- | --- |
| Bukkit, BungeeCord | `plugins/bStats/config.yml`: `enabled: false` | Yes |
| Velocity | `plugins/bStats/config.txt`: `enabled=false` | Yes |
| Hytale | `bstats.txt` in the server's folder: `enabled=false` | Yes |
| Sponge | Sponge's own `config/sponge/metrics.conf` (`global-state`, or one plugin under `plugins`) | No: off until you allow it |

The numbers are public on bStats, one page per plugin and platform:

| Plugin | Bukkit | Sponge | Velocity | BungeeCord | Hytale |
| --- | --- | --- | --- | --- | --- |
| xUtilities | [34866](https://bstats.org/plugin/bukkit/XenaUtilities/34866) | [35757](https://bstats.org/plugin/sponge/xUtilities/35757) | | | [35774](https://bstats.org/plugin/hytale/xUtilities/35774) |
| zChat | [21533](https://bstats.org/plugin/bukkit/zChat/21533) | [35758](https://bstats.org/plugin/sponge/zChat/35758) | [35767](https://bstats.org/plugin/velocity/zChat/35767) | [35771](https://bstats.org/plugin/bungeecord/zChat/35771) | [35775](https://bstats.org/plugin/hytale/zChat/35775) |
| xMoney | [35421](https://bstats.org/plugin/bukkit/xMoney/35421) | [35759](https://bstats.org/plugin/sponge/xMoney/35759) | | | [35776](https://bstats.org/plugin/hytale/xMoney/35776) |
| xTeleport | [35423](https://bstats.org/plugin/bukkit/XenaTeleport/35423) | [35760](https://bstats.org/plugin/sponge/xTeleport/35760) | | | [35777](https://bstats.org/plugin/hytale/xTeleport/35777) |
| xBans | [35418](https://bstats.org/plugin/bukkit/xBans/35418) | [35761](https://bstats.org/plugin/sponge/xBans/35761) | [35768](https://bstats.org/plugin/velocity/xBans/35768) | [35772](https://bstats.org/plugin/bungeecord/xBans/35772) | [35778](https://bstats.org/plugin/hytale/xBans/35778) |
| xVanish | [35754](https://bstats.org/plugin/bukkit/xVanish/35754) | [35762](https://bstats.org/plugin/sponge/xVanish/35762) | | | [35779](https://bstats.org/plugin/hytale/xVanish/35779) |
| xVote | [35422](https://bstats.org/plugin/bukkit/xVote/35422) | [35763](https://bstats.org/plugin/sponge/xVote/35763) | [35769](https://bstats.org/plugin/velocity/xVote/35769) | [35773](https://bstats.org/plugin/bungeecord/xVote/35773) | |
| xMarket | [35755](https://bstats.org/plugin/bukkit/xMarket/35755) | [35764](https://bstats.org/plugin/sponge/xMarket/35764) | | | |
| xStats | [35436](https://bstats.org/plugin/bukkit/xStats/35436) | [35765](https://bstats.org/plugin/sponge/xStats/35765) | [35770](https://bstats.org/plugin/velocity/xStats/35770) | | [35780](https://bstats.org/plugin/hytale/xStats/35780) |
| xBackup | [35420](https://bstats.org/plugin/bukkit/xBackup/35420) | [35766](https://bstats.org/plugin/sponge/xBackup/35766) | | | |
| xLimits | [35756](https://bstats.org/plugin/bukkit/xLimits/35756) | | | | |
| xRewind | [35410](https://bstats.org/plugin/bukkit/xRewind/35410) | | | | |
| xPlots | [35419](https://bstats.org/plugin/bukkit/xPlots/35419) | | | | |
| xLimbo | [34867](https://bstats.org/plugin/bukkit/xLimbo/34867) | | [35784](https://bstats.org/plugin/velocity/xLimbo/35784) | | |

xRewind keeps what it logs (who changed which blocks, and when, where they joined and quit) in your own database, and nothing of it leaves your server. Chat and command logging are off unless you turn them on, and history older than 30 days is deleted unless you keep it longer (`purge.keep-days`).

xBans keeps punishments, players' names and the IP addresses they joined from in your own database, and nothing of it leaves your server. IPs can be stored as salted hashes, or not at all: see [xBans' privacy page](/xbans/privacy/).

## Debug reports

`/<plugin> debug` (such as `/xbans debug`) uploads a report to [mclo.gs](https://mclo.gs) only when an admin runs it, and gives its link to share when asking for help. The report has the plugin's and server's versions, its health checks, its recent warnings and errors, and its config with passwords and tokens removed; mclo.gs keeps it for 90 days. To never upload, set this in `plugins/Xena/config.yml` (`config/xena/config.yml` on Fabric, NeoForge, Forge, Sponge and Minestom) for every Xena plugin at once; it applies to each plugin from its next start or reload:

```yaml
debug:
  paste: false
```

Then `debug` writes the report to `debug/` in the plugin's folder instead, and says how to share it yourself. `-Dxena.debug.paste=false` on the server's command line does the same.

## xStats' website

xStats' website is off until you turn it on. Once it is, anyone who can reach its port sees what you chose to show: the stats with `website: true`, players' names, when they first joined and were last seen, and their places on leaderboards. Players who run `/stats private` are left off it entirely. xStats never stores an IP address: the rate limit counts each visitor's requests in memory for a minute, and nothing about visitors is written anywhere.

Players' heads on the site come from [mc-heads.net](https://mc-heads.net) (or the service you set in `web.avatars.url`), loaded by each visitor's browser, so that service sees the visitor's IP address and which player's head they're looking at. Set `web.avatars.proxy: true` and xStats fetches heads itself instead, from your server, and keeps them for a day; then visitors' browsers only ever talk to your server.

## xVote's receiver

xVote listens for votes from server lists, on port 8192 unless you change it, until you turn it off with `receiver.enabled: false`. Each vote carries the player's name, the list's name, the time and the voter's IP address as the list reports it. xVote keeps votes in your own database without the address, which it passes only to plugins listening for votes (1.0.0 kept it; 1.0.1 clears it).

## xBackup's remotes

xBackup sends your backups only to the remotes you add (S3, WebDAV, SFTP, FTP, Google Drive, OneDrive or Dropbox); with none, it sends them nowhere. `/backup link` signs in to Google Drive, OneDrive or Dropbox with the app you register there. The first time an SFTP or FTP remote is used, xBackup downloads the library it needs from Maven Central (Google's mirror of it first): see [Remotes](/xbackup/remotes/#libraries-for-sftp-and-ftp).

## Inside your network

xLimbo's `/join` and automatic returns ask your proxy to move a player, which never leaves your network. With [server-check](/xlimbo/network-setup/#send-everyone-back-when-its-up) on, xLimbo also asks your main server for its status, at the address you give it.
