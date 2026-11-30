![xBans by Xena Studios. A crimson pixel gavel icon and the xBans name over a stepped horizon in crimson, with the headline "Bans, mutes and warnings. Nothing slips through."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xbans/banner.png)

## Bans, mutes and warnings. Nothing slips through.

A banned player gets back in while the database is slow. A muted one carries on through `/emsg`, a sign or a book. Staff stop trusting the ban plugin. **xBans checks every ban and mute in force from memory, at every join and every chat message, so nothing gets round it.** Bans, temporary and IP bans, mutes, warnings and kicks, with history, alts, templates and staff limits, on Paper, Folia and Spigot.

**[Read the docs](https://plugins.xenastudios.co/xbans/)** · **[Switching from LiteBans](https://plugins.xenastudios.co/xbans/switching/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **Every feature free.** No premium version, no early-access builds, nothing behind a Patreon.
- **Bans that hold.** Every ban and mute in force is kept in memory and loaded before anyone can join, so the join check never waits on the database and keeps working if MySQL drops for a moment. A ban made while someone is connecting still catches them.
- **Mutes with no way round.** On Bukkit: chat, `/msg`, `/r`, `/me` and any command you list, by every alias and namespace (`/essentials:msg`, `/emsg`), plus signs, books and anvil renames, and chat plugins on the older chat events too.
- **Bans for the whole network.** With xBans on Velocity or BungeeCord too, a banned player is turned away at the proxy and never reaches a server, and a ban made on any server takes them off the network at once.
- **Nothing is ever deleted.** An unban is recorded beside the ban, with who, when and why. Only `/prunehistory` deletes, when you tell it to.
- **You won't feel it running.** The join and chat checks are lookups in memory. Writes go through one background thread. History pages are read by key range, so the 300th page is as quick as the first. Nothing repeats on a single server.
- **In your players' languages.** Ban screens, mute notices and every reply reach each player in their client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Every change applies on reload**, even switching to another database. No restarts.
- **Easy to switch to.** LiteBans' command syntax (`/ban Steve -s 7d server:survival Hacking`, `/tempmute Alex 1d2h`, `/unban #123`, `-s`, `-S`, `-p`), so your staff's habits carry over, and your LiteBans, AdvancedBan, vanilla and EssentialsX history comes with you.

---

## What it does

- **Bans, mutes, warnings and kicks**, permanent or timed, by account or by IP. A player who has never joined can be banned before they arrive.
- **Templates and escalation:** `/ban Steve hacking` gives 7 days, then 30, then permanent. Three warnings can mute for an hour.
- **Alt alerts** when a player joins who shares an IP with a banned account.
- **A ban screen** with the reason, time left and your appeal link.
- **Replaces vanilla** `/ban`, `/pardon`, `/ban-ip`, `/pardon-ip`, `/kick` and `/banlist`.
- **Networks, with or without a proxy plugin.** Point every server at the same MySQL database and turn on network mode: a ban on one server kicks the player from the others, and every server's ban list has it within a few seconds. Scope a ban to one server with `server:`. Add xBans on the proxy to turn banned players away before they reach any server.
- **IP privacy.** IP addresses are personal data. With `ips.hash: true` xBans stores a salted hash of each one instead: IP bans and alts still work, but there's no list of addresses to leak. Or turn IP recording off altogether.
- **Works with the family:** [zChat](https://plugins.xenastudios.co/zchat/) reads xBans' mutes, so a muted player can't chat or `/msg` through it on any server.

---

## What your staff get

- **Punishing:** `/ban`, `/tempban`, `/ipban`, `/mute`, `/tempmute`, `/ipmute`, `/warn`, `/kick`, and `/unban`, `/unmute`, `/unwarn` by name, IP or `#id`.
- **Lookups:** `/history`, `/staffhistory`, `/checkban`, `/checkmute`, `/warnings`, `/banlist`, `/mutelist`, `/alts` (`/dupeip`) and `/iphistory`, clickable and paged.
- **Staff limits:** weights so helpers can't punish moderators, exempt players, and the longest ban and mute per group.

Each command has its own permission, all op-only until you give them out (except `/warnings`, where everyone may see their own).

---

## Where it runs

| | |
| --- | --- |
| **Paper, Purpur, Folia** | Paper 1.8.8 and newer, Folia 1.20.6 and newer, one jar. Bans are checked before the connection is accepted; chat in Paper's own chat event. |
| **Spigot, CraftBukkit** | 1.8.8 to the newest, the same jar and the same checks. Anvils say what's typed from 1.11, so a mute blocks renames from then on. |

---

## Up and running in a minute

1. Put the jar in `plugins/` and start it. Punishments are kept in SQLite in its own folder, with nothing to set up.
2. Set up templates, staff limits and what mutes block in xBans' `config.yml` (`plugins/xBans/`), and apply them with `/xbans reload`.
3. Give your staff the permissions they need: `xbans.ban`, `xbans.mute`, `xbans.history` and the rest.

**Coming from LiteBans or AdvancedBan?** Run `/xbans import litebans` (or `advancedban`) to see what it finds, then add `confirm`: bans, IP bans, mutes, warnings and kicks come across, with who made and revoked each, and the login history for alts. It reads their MySQL or MariaDB databases, and their own H2 and HSQLDB files too, with the driver downloaded the first time. `vanilla` brings the server's ban lists and `essentials` EssentialsX's mutes. Importing twice adds nothing.

**Coming from xBans 1.x?** Replace the jar and restart. Your punishments, history and IP records are read as they are, hashed IPs included, with nothing converted; your config is carried forward, your edited messages move to `lang/en.yml` (so players keep seeing your words), and the old file is kept as `config.yml.bak-v1`. Going back to 1.0.1 is a jar swap and a rename: see [Upgrading from 1.x](https://plugins.xenastudios.co/xbans/upgrade/). Plugins built on 1.x's developer API need updating to 2.0's.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xbans](https://plugins.xenastudios.co/xbans/)**

**Requires**

- **Paper, Purpur, Spigot or CraftBukkit** 1.8.8 or newer, on Java 8 or newer; **Folia** 1.20.6 or newer, on Java 21.
- SQLite out of the box, or MySQL/MariaDB.

---

## Also on

xBans also runs on Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xBans for Fabric & NeoForge); Hytale (experimental), on its CurseForge Hytale project; and Sponge, Velocity, BungeeCord and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xbans/download/).

---

## More from Xena Studios

- **[xRewind](https://plugins.xenastudios.co/xrewind/)**: Every change, logged. Any of it, undone. See what a banned griefer broke or took, and roll it back.
- **[xLimbo](https://plugins.xenastudios.co/xlimbo/)**: Never drop a player again. A fallback server for when your main one goes down. With xBans installed there too, it enforces the same bans.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xbans)
