![xTeleport by Xena Studios. A fuchsia map pin over the ring it lands in, and the xTeleport name over a stepped horizon, with the headline "Every teleport your server needs."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xteleport/banner.png)

## Every teleport your server needs.

Players expect homes, TPA, warps, spawn and `/rtp`. Usually that means a big all-in-one plugin, or four small ones that each look and work differently. **xTeleport does every teleport in one small plugin, with one config, one look, and any command you don't use switched off**, on Paper, Folia and Spigot.

**[Read the docs](https://plugins.xenastudios.co/xteleport/)** · **[Switching from EssentialsX](https://plugins.xenastudios.co/xteleport/switching/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **Every feature free.** No premium version, no early-access builds, nothing behind a Patreon.
- **One plugin, not four.** Homes, TPA, warps, spawn and RTP, with one config, one look and one set of messages.
- **Switch off what you don't use.** Every command can be turned off, renamed with aliases or given its own permission. A command you turn off isn't registered, so another plugin can have it.
- **Nobody dies arriving.** A home, warp, spawn or TPA that would land a player in lava, inside blocks, over the void or high in the air is refused with a message, checked after its chunk loads in the background.
- **RTP that doesn't lag.** One candidate chunk at a time, loaded in the background and read in one short look, with a cap on searches at once (3 by default) so a crowd typing `/rtp` can't touch your TPS. Pre-generated with Chunky? Tell it to stick to chunks that already exist.
- **You won't feel it running.** Nothing repeats: a warmup is a short check on the waiting player's own thread that ends with it, and requests run out when they're next read, never on a timer. The damage listener exists only while someone is warming up. Homes are read in the background as players join, and saved in the background as they change.
- **In your players' languages.** Every message reaches each player in their client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Every change applies on reload**, even turning commands on or off. Only a change of storage waits for a restart.
- **Every Bukkit-family server.** One jar for Paper, Purpur, Folia, Spigot and CraftBukkit from 1.8.8 to the newest (Folia from 1.20.6), on Java 8 or newer.
- **Easy to switch to.** The same command names as EssentialsX, so players keep typing what they know, and its homes, warps and spawn imported with a dry run first.

---

## What players get

- **`/sethome`, `/home`, `/homes`:** a clickable list, and `/home bed` for their bed or anchor.
- **`/tpa` and `/tpahere`** with Accept and Deny to click. Several requests can wait at once, and `/tptoggle` turns them off. Vanished staff can't be sent requests.
- **`/warp`, `/warps` and `/spawn`.**
- **`/rtp`** to a safe random spot: no lava, water, leaves or oceans, under the roof in the Nether and off the main island in the End.
- **Warmups** that count down on the action bar and cancel if they move or get hurt.

---

## What your staff get

- **Limits by permission or group:** `xteleport.homes.<n>`, or a LuckPerms group such as `vip` under `homes.limits` in the config.
- **Cooldowns and costs** per command, through [xMoney](https://plugins.xenastudios.co/xmoney/) everywhere or any Vault economy on Bukkit, taken after the warmup and refunded if a teleport fails, with bypass permissions.
- **Anyone's homes, online or not:** `/home Steve:base`, `/homes Steve`.
- **Per-warp permissions**, spawn on first join, every join or respawn, and per-world RTP radii and permissions.
- **`/xteleport rtpcheck`** to try a world's RTP settings without teleporting anyone.
- **Works with `/back`:** [xUtilities](https://plugins.xenastudios.co/xutilities/)' `/back` returns from every xTeleport teleport.
- **PlaceholderAPI:** `%xteleport_homes%`, `%xteleport_homes_limit%`, `%xteleport_requests%`, `%xteleport_cooldown_rtp%` and more.
- **A developer API**, so your other plugins' teleports get the same warmup, cooldown, cost and safety check.

---

## Where it runs

| | |
| --- | --- |
| **Paper, Purpur, Folia** | Paper 1.8.8 and newer, Folia 1.20.6 and newer, one jar. Chunks load and players move without blocking the server; on Folia each spot is read on the thread that owns its region. |
| **Spigot, CraftBukkit** | 1.8.8 to the newest, the same jar. They can't load a chunk in the background, so xTeleport loads at most one new chunk a tick on the server thread. The countdown needs Spigot 1.9's action bar. |

---

## Up and running in a minute

1. Put the jar in `plugins/` and start the server. Homes are kept in SQLite with nothing to set up, or MySQL/MariaDB.
2. Stand where you want them and run `/setspawn` and `/setwarp shop`.
3. Set warmups, cooldowns, home limits and RTP's worlds in xTeleport's `config.yml` (`plugins/xTeleport/`), then `/xteleport reload`.

**Coming from EssentialsX?** Install xTeleport next to it and run `/xteleport import essentials` to see what it finds, then `/xteleport import essentials confirm`. Everyone's homes, the warps and the spawn come across. Then remove EssentialsX, or turn off its teleport commands.

**Coming from xTeleport 1.x?** Replace the jar and restart. Your homes, warps, spawn and TPA settings are read as they are; your config is carried forward, your edited messages move to `lang/en.yml` (so players keep seeing your words), and the old file is kept as `config.yml.bak-v1`. Going back to 1.0.1 is a jar swap and a rename: see [Upgrading from 1.x](https://plugins.xenastudios.co/xteleport/upgrade/). Plugins built on 1.x's developer API need updating to 2.0's.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xteleport](https://plugins.xenastudios.co/xteleport/)**

**Requires**

- **Paper, Purpur, Spigot or CraftBukkit** 1.8.8 or newer, on Java 8 or newer; **Folia** 1.20.6 or newer, on Java 21. Vault (for another economy) and PlaceholderAPI are optional.
- SQLite out of the box, or MySQL/MariaDB.

---

## Also on

xTeleport also runs on Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xTeleport for Fabric & NeoForge); Hytale (experimental), on its CurseForge Hytale project; and Sponge and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xteleport/download/).

---

## More from Xena Studios

- **[xUtilities](https://plugins.xenastudios.co/xutilities/)**: Every command you need. None you don't. `/back` and `/top`: `/back` takes players back from every xTeleport teleport.
- **[xMoney](https://plugins.xenastudios.co/xmoney/)**: The economy and Vault, in one plugin. Teleport costs through Vault, with no Vault.jar installed.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xteleport)
