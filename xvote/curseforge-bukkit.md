![xVote by Xena Studios. A cobalt pixel icon of a ticked ballot over its box and the xVote name over a stepped horizon in cobalt, with the headline "Votes in. Rewards out."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xvote/banner.png)

## Votes in. Rewards out.

Vote rewards usually take two plugins: one to receive votes from server lists, and another to reward them. Then a network pays a vote twice, or an offline player's vote is lost. **xVote receives and rewards votes in one jar, and pays every vote exactly once, even across a network**, on Paper, Folia and Spigot.

**[Read the docs](https://plugins.xenastudios.co/xvote/)** · **[Switching from NuVotifier, VotingPlugin or SuperbVote](https://plugins.xenastudios.co/xvote/switching/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **Every feature free.** No premium version, no early-access builds, nothing behind a Patreon.
- **A Votifier built in.** Votifier v1 and v2, byte for byte as NuVotifier speaks them, so every server list that sends Votifier votes works with xVote. It runs on its own threads, with limits per address, a deadline per connection and a cap on how many at once, so a flood or a slow connection can't touch your server.
- **Every vote paid once.** Every vote is a row in a ledger, and a server takes a vote in the database before paying it. Offline players are paid when they join. A name that has never joined waits until it does, Bedrock prefix or not.
- **Votes for the whole network.** Share one MySQL database and a vote for a player on another server is paid there, within seconds. With xVote on Velocity or BungeeCord, the proxy is the network's one receiver: one port for every list. Never paid twice, even when two servers try at once.
- **You won't feel it running.** Totals and leaderboards live in memory, the database is written on its own thread, and on a single server nothing repeats unless you turn on timed reminders.
- **In your players' languages.** Every reply in each player's client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Every change applies on reload**, sites and rewards included. Only storage and network settings wait for a restart.
- **Every Bukkit-family server.** One jar for Paper, Purpur, Folia, Spigot and CraftBukkit from 1.8.8 to the newest (Folia from 1.20.6), on Java 8 or newer.
- **Easy to switch to.** It takes over NuVotifier's keys and tokens on its first start, so every list keeps working without you touching it, and imports every player's total from VotingPlugin or SuperbVote.

---

## Rewards your way

- **Money** through [xMoney](https://plugins.xenastudios.co/xmoney/) (in its ledger as a vote reward), or Vault's economy on Bukkit; **items** written like `/give`; **console commands**, messages, broadcasts and sounds, each with a chance.
- On **every vote**, for **one site**, the **first vote of the day**, **every Nth vote**, **streak milestones** and **vote totals**.
- A **vote party**: every so many votes, a reward for everyone online, or everyone online who voted since the last one.
- Other plugins can add their own reward types, such as crate keys.

---

## What players get

- **`/vote`:** every site with a link to click, and when each opens again: *"✓ Planet Minecraft, again in 3h"*.
- **`/vote top`:** today's, this week's, this month's and all-time leaderboards, a page at a time.
- **Reminders** when they join, if there's a site they can vote on.
- **PlaceholderAPI:** totals, streaks, sites open, the party's progress and the top voters.

---

## Where it runs

| | |
| --- | --- |
| **Paper, Purpur, Folia** | Paper 1.8.8 and newer, Folia 1.20.6 and newer, one jar. Reward items take `/give`'s item text, components included, and what doesn't fit waits for `/vote claim`. |
| **Spigot, CraftBukkit** | 1.8.8 to the newest, the same jar, with items by name before 1.20.5. |

---

## Up and running in a minute

1. Put the jar in `plugins/` and start the server. Votes are kept in SQLite in its own folder, with nothing to set up.
2. Open port 8192, or the port your host gives you, and give your lists the key from `/xvote key` or the token from `/xvote token`.
3. Put your sites and rewards in xVote's `config.yml` (`plugins/xVote/`), then `/xvote reload`. `/vote test <player>` sends a vote end to end.

**Coming from NuVotifier?** Remove its jar, keep its `plugins/Votifier/` folder, and start the server with xVote: its keys, tokens and port come across, so no list needs changing. NuVotifier on the proxy forwarding to xVote works too. **From VotingPlugin or SuperbVote?** `/xvote import votingplugin` or `/xvote import superbvote` brings every player's total across.

**Coming from xVote 1.x?** Replace the jar and restart. Your votes, totals, keys and tokens are read as they are; your config is carried forward, your edited messages move to `lang/en.yml` (so players keep seeing your words), and the old file is kept as `config.yml.bak-v1`. Going back to 1.0.1 is a jar swap and a rename: see [Upgrading from 1.x](https://plugins.xenastudios.co/xvote/upgrade/). Plugins built on 1.x's developer API need updating to 2.0's.

Full setup, every setting and every permission: **[plugins.xenastudios.co/xvote](https://plugins.xenastudios.co/xvote/)**

**Requires**

- A second port for the receiver.
- **Paper, Purpur, Spigot or CraftBukkit** 1.8.8 or newer, on Java 8 or newer; **Folia** 1.20.6 or newer, on Java 21. For money rewards, xMoney or Vault with an economy plugin; PlaceholderAPI is optional.
- SQLite out of the box, or MySQL/MariaDB.

---

## Also on

xVote also runs on Fabric, NeoForge and Forge 1.20.1, on its CurseForge mods project (xVote for Fabric & NeoForge); and Sponge, Velocity, BungeeCord and Minestom (as a library on Maven Central), from its [download page](https://plugins.xenastudios.co/xvote/download/).

---

## More from Xena Studios

- **[xMoney](https://plugins.xenastudios.co/xmoney/)**: The economy and Vault, in one plugin. Money rewards through Vault, with no Vault.jar installed.
- **[xStats](https://plugins.xenastudios.co/xstats/)**: Every player's stats, on your own website. Turn xVote's placeholders into daily, weekly and monthly leaderboards, and onto your stats website.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xvote)
