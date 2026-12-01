# xVote changelog

## 2.0.0 (unreleased)

Not released yet: 2.0 ships with the other plugins' rewrites, once they've all run on our own servers (ROADMAP.md, Release). Until then 1.0.1 is the release, and 1.x gets its fixes.

The rewrite: the same commands, permissions, settings, votes, keys and tokens as 1.0.1, now on **Paper, Folia, Spigot and CraftBukkit from 1.8.8 to 26.3**, **Fabric 1.20.1, 1.21.11 and 26.3**, **NeoForge 1.21.1, 1.21.11 and 26.3**, **Forge 1.20.1**, **Sponge from API 8 (1.16.5) to API 21 (26.3)** (server-side: players install nothing), **Minestom** (its 1.21.11 builds to 26.2) as a library on Maven Central, `co.xenastudios.xvote:xvote-minestom`, that a server's program starts in one line, and **Velocity and BungeeCord**, with xVote's messages in eight languages. Keep the 1.0.1 jar to go back to.

### New

- **Sponge**, API 8 (SpongeVanilla 1.16.5) on, one jar for every API line, with its own Votifier receiver: rewards through Minecraft's `/give` and `/playsound`, money through xMoney. Behind a proxy, votes reach a Sponge server through the database's change feed, as on Fabric.
- **Minestom**, as a library (`XVoteMinestom.start()`), with its own Votifier receiver: items straight into the player's inventory (what doesn't fit waits for `/vote claim`), sounds by key, money through xMoney's library, reward commands through the program's own commands (Minestom has no `/give` or `/playsound`). Behind a proxy, votes reach it through the database's change feed, as on Fabric and Sponge.
- **One receiver for the whole network, on the proxy.** With xVote on Velocity or BungeeCord sharing the servers' MySQL database, every list sends to the proxy; each vote is paid at once on the server the player is on, or on the first server they join. Never twice, however the servers race. See [Networks](https://plugins.xenastudios.co/xvote/networks/).
- **NuVotifier on the proxy works too**: its `proxy` forwarding as it is, and its plugin-message forwarding with `receiver.nuvotifier-channel`.
- **Money through xMoney**, recorded in `/eco history` as xVote's vote reward; Vault's economy as before when xMoney isn't there.
- **Messages in your players' languages**: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese, in `lang/`.
- **Rewards for the month's top voters**, by place (`top-voters` in `config.yml`; weeks too): at midnight on the 1st the winners are decided, broadcast and kept for **`/vote winners`**, those online are paid at once and the rest when they next join. On a network one server decides and each winner is paid once. Ties go to whoever got there first, or share the place (`ties: share`). See [Top voters](https://plugins.xenastudios.co/xvote/top-voters/). For developers, `XVoteApi.winners(Period)`, `TopVotersEvent` and `TopVoterRewardEvent` (cancellable). (#406)
- **`/xvote forget <player>`** deletes a player's votes, totals, held items and top-voter places, for an erasure request, and **`/xvote debug`** writes a report to share when asking for help.
- [bStats](https://plugins.xenastudios.co/start/privacy/#bstats) anonymous usage statistics on Sponge, Velocity and BungeeCord too, each under its own service; turn them off as that page says for each platform. None on Fabric, NeoForge, Forge or Minestom, which bStats has no platform for.
- **`&` colour codes** in `config.yml` and `lang/` files, as other plugins take them: `&c`, `&l`, `&#B48CFF` and `&x&B&4&8&C&F&F`, mixed freely with the tags. What players type is never read that way. See [Formatting text](https://plugins.xenastudios.co/start/formatting/#colour-codes).
- **`/xena reload`** reloads every Xena plugin on the server at once, each as its own reload does, and says how each went (`xena.reload`, operators by default; `/xenaproxy reload` on a proxy). See [Installing](https://plugins.xenastudios.co/start/installing/#reload-every-plugin-at-once).

### Upgrading from 1.x

Replace the jar and restart. Your `config.yml` is carried forward and the old one is kept beside it as `config.yml.bak-v1`; your votes stay where they are (`votes.db`, or your MySQL tables), untouched, and so do `rsa/` and `tokens.yml`. See [Upgrading from 1.x](https://plugins.xenastudios.co/xvote/upgrade/).

- **Messages are in `lang/` now**, one file per language, no longer in `config.yml`; `party.started`, `party.progress` and `reminders.message` too. Every message you changed in 1.x is copied into `lang/en.yml` on the first start, and then xVote sends English to everyone (`messages.language: en`), as 1.x did. A reward's own message and broadcast stay in `config.yml`.
- **`theme` moved into `messages.theme`**, shared with the other Xena plugins in `plugins/Xena/config.yml` unless you set it here.
- `update-checker` is `updates` now: `update-checker.enabled` is carried to `updates.check`.
- **Going back to 1.0.1:** stop the server, put the 1.0.1 jar back, and rename `config.yml.bak-v1` to `config.yml`. Your votes need nothing: 1.0.1 reads the database as 2.0 left it.

### For developers: the API's breaking changes

- `XVoteApi.get()` is `XVote.api()`, on every platform; players are `PlayerRef`s; `registerRewardType` takes your plugin's name, and a `RewardType` gets a `PlayerRef`.
- The events are xVote's own (`co.xenastudios.xvote.api.event`), with Bukkit events beside them in `co.xenastudios.xvote.api.bukkit`; `VoteCountedEvent` and `VoteRewardedEvent` are new.

## 1.0.1

### Fixed

- xVote no longer keeps voters' IP addresses. Lists send one with each vote; xVote never used it, so it's left out of the database, and the ones 1.0.0 kept are cleared on the first start. Plugins listening for `VoteReceivedEvent` still get it.
- `/xvote token` showed its usage as `[site]`; it takes the service name the list sends, as its reply and the docs say.
- A wrong public key, an unknown service or a bad signature on the `default` token is logged once in all, and the message now says so, rather than "further errors from this list are quiet".
- While Modrinth is still reviewing xVote, the update checker asks GitHub for its releases instead, so you hear about new versions either way. It sends GitHub only xVote's version, as it does Modrinth.

## 1.0.0

The first release. Drop the jar in and start the server: votes are kept in SQLite in its own folder, with nothing to set up. Remove NuVotifier first; xVote takes over its keys, tokens and port.

### Receiving votes

- A Votifier receiver on its own port (8192 by default), speaking Votifier v1 and v2 exactly as NuVotifier does.
- Keys in `rsa/` and tokens in `tokens.yml`, in NuVotifier's own formats. NuVotifier's are taken over on the first start, or with `/xvote import nuvotifier`.
- Limits on connections at once (256), connections open from one address (4), connections per address per minute, and time to send a vote. IPv6 addresses count by their /64. Behind a tunnel such as playit.gg or TCPShield, the limits per address can be raised or turned off.
- A list's wrong token or key is logged once per list, not on every vote; anything else that isn't a vote is logged once per kind, so port scanners can't fill the console or hide a list's mistake. Text from the network loses its control characters before it's logged or stored.
- A failed accept never stops the receiver: it waits a moment and tries again, and `/xvote status` says if it has stopped.
- The private key, `tokens.yml` and their backups are readable by the server's own user only.
- `/vote test <player> [site]` sends a signed vote through the receiver's own port, end to end.
- `/xvote status` shows the receiver, votes waiting, and the service name each list sends; `/xvote key` and `/xvote token` show what lists ask for.

### Counting

- Every vote is kept. Totals per day, week and month in your time zone, all-time totals, streaks and leaderboards.
- Offline players are paid when they join. Votes for a name that has never joined wait until it does, and Bedrock players who leave off Floodgate's prefix are still matched.
- A vote from the same site within its cooldown, or a replayed one, is dropped. Sites that aren't listed have a cooldown too, `counting.unlisted-cooldown-hours` (24 by default).
- Votes taken to pay when the server stops, before the player got them, are paid the next time instead.

### Rewards

- Money through Vault, items (held for `/vote claim` when they don't fit), console commands, messages, broadcasts and sounds, each with a chance. In commands, `<site>` is a listed site's key, and that of a site that isn't listed keeps only letters, digits, `.`, `_` and `-`.
- Given on every vote, per site, on the first vote of the day, every Nth vote, at streak milestones and at vote totals.
- A vote party every so many votes, for everyone online or everyone who voted.
- Reminders on join, and every so many minutes if you want them.

### Players

- `/vote` lists every site with its link and when it opens again; `/vote top` the leaderboards; `/vote claim` held items.
- PlaceholderAPI placeholders for totals, streaks, sites open, the party and the top voters.

### Networks

- Servers sharing one MySQL or MariaDB database pay a player on whichever server they're on, and never pay a vote twice. The vote party starts everywhere at once.
- A server that couldn't reach the database for a while reads the leaderboards and the party again when it can, and pays the players on it whatever arrived meanwhile.

### Switching

- `/xvote import votingplugin` and `/xvote import superbvote` add every player's all-time total and when they last voted, read from VotingPlugin's SQLite `Users` table and SuperbVote's JSON file or MySQL table.

### For developers

- `xvote-api`: totals and leaderboards from memory, reward types for the config, `submitVote` for votes from elsewhere, and `VoteReceivedEvent`, `VoteRewardEvent` and `VotePartyEvent`.
