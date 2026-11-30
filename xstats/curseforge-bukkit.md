![xStats by Xena Studios. A green pixel podium icon and the xStats name over a stepped horizon in green, with the headline "Every player's stats, on your own website."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xstats/banner.png)

## Every player's stats, on your own website.

Players want to see their stats and where they rank. Owners want leaderboards on the scoreboard and a stats page to share. Usually that's three plugins and a web host. **xStats is one plugin: player stats, leaderboards, placeholders and a stats website your server hosts itself, with nothing to sign in to**, on Paper, Folia and Spigot.

**[Read the docs](https://plugins.xenastudios.co/xstats/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **Every feature free.** No premium version, no early-access builds, nothing behind a Patreon.
- **History from day one.** On first start it reads every player's stats from your world's own files, so leaderboards aren't empty on launch day.
- **Playtime that leaves out AFK time.** Minecraft counts time spent away from the keyboard. xStats doesn't.
- **A website, built in.** No web host, no account. Or copy the same site to GitHub Pages or your own domain.
- **You won't feel it running.** One save every five minutes is its only repeating task. It reads each player on their own thread, a few a tick, from the counters the server already keeps: no listeners for kills, blocks or movement. Leaderboards are worked out during the save and answered from memory.
- **The family's stats, with nothing to set up.** With xVote, xMoney, xBans, xTeleport, xRewind, xMarket or zChat installed, their numbers (votes, money earned, teleports...) are stats like any other.
- **Private when players want.** `/stats private` takes a player off the website. No IP addresses are stored, and the site shows only the stats you choose.
- **In your players' languages.** Every reply reaches each player in their client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Every change applies on reload**, except `storage`, `server-name` and `network`, which wait for a restart.

---

## What it tracks

- **Any stat:** all of Minecraft's (`player_kills`, `mined:diamond_ore`, `killed:*`), added up however you like, and any placeholder value, such as a balance or a jobs level. 14 stats are counted out of the box.
- **Leaderboards by day, week, month and all time,** in `/leaderboard`, in placeholders and as boards in your world, with banned and vanished players and anyone you choose left out.
- **Placeholders:** `%xstats_kills%`, `%xstats_kills_monthly%`, `%xstats_rank_kills_monthly%`, `%xstats_top_kills_monthly_1_name%`, for scoreboards, TAB and holograms, through PlaceholderAPI.
- **Boards in the world:** `/xstats board add kills monthly`, as Minecraft's text displays (1.19.4 and newer), no hologram plugin needed.
- **A stats website:** leaderboards with a podium for the top three, a page for every player with their best places and a chart of their last 30 days, server totals and search, in your server's name, logo and colours, dark or light, and made for phones. It's read-only, with nothing to log in to, a limit per visitor, and tested setups behind a reverse proxy or a Cloudflare Tunnel.
- **Build your own:** a documented, versioned JSON API, and documented database tables.
- **Networks:** several servers sharing MySQL add their stats up, with network-wide leaderboards and one website; xStats on Velocity answers `/networkstats` and `/networkleaderboard` wherever a player is.
- **A developer API** for other plugins to add their own stats and profile sections, the same on every platform.

---

## What players get

- **`/stats [player]`:** anyone's stats and where they rank, online or not, with a link to their page on the website.
- **`/lb kills monthly`:** any leaderboard, a page at a time.
- **A page of their own** on your stats website, to share with friends.

Staff get `/xstats` (status, boards, website test and export, reload) with `xstats.admin`, which operators have.

---

## Where it runs

| | |
| --- | --- |
| **Paper, Purpur, Folia, Spigot, CraftBukkit** | 1.13 to the newest (Folia from 1.20.6), one jar: everything. Boards in the world need 1.19.4. |

---

## Up and running in a minute

1. Put the jar in `plugins/` and start the server. Stats are kept in SQLite, with nothing to set up, and everyone's history is imported.
2. Try `/stats` and `/lb playtime`.
3. For the website, set `web.enabled: true` in xStats' `config.yml` (`plugins/xStats/`) and run `/xstats reload`.

**Coming from xStats 1.x?** Replace the jar and restart. Your stats, boards and settings are read as they are, with nothing converted and no second import; your config is carried forward, your edited messages move to `lang/en.yml` (so players keep seeing your words), and the old file is kept as `config.yml.bak-v1`. Going back to 1.0.1 is a jar swap and a rename: see [Upgrading from 1.x](https://plugins.xenastudios.co/xstats/upgrade/). Plugins built on 1.x's developer API need updating to 2.0's.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xstats](https://plugins.xenastudios.co/xstats/)**

**Requires**

- **Paper, Purpur, Spigot or CraftBukkit** 1.13 or newer, on Java 8 or newer; **Folia** 1.20.6 or newer, on Java 21. PlaceholderAPI is optional.
- SQLite out of the box, or MySQL/MariaDB.

---

## Also on

xStats also runs on Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xStats for Fabric & NeoForge); Hytale (experimental), on its CurseForge Hytale project; and Sponge, Velocity and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xstats/download/).

---

## More from Xena Studios

- **[xVote](https://plugins.xenastudios.co/xvote/)**: Votes in. Rewards out. Vote totals and streaks as placeholders, for xStats to rank by day, week and month.
- **[xMoney](https://plugins.xenastudios.co/xmoney/)**: The economy and Vault, in one plugin. Balances as placeholders, for a money leaderboard and a page on your stats website.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xstats)
