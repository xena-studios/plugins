![xLimbo by Xena Studios. A purple pixel cube icon and the xLimbo name over a stepped horizon in purple, with the headline "Never drop a player again."](https://cdn.jsdelivr.net/gh/xena-studios/brand@1/plugins/xlimbo/banner.png)

## Never drop a player again.

Your main server crashes. Restarts. Goes down for an update. Without a fallback, every player on it gets kicked, and some of them don't come back. **With xLimbo, your proxy sends them to a limbo server instead, where they wait until your server is back, and then go back with `/join`, or on their own the moment it's up.** New in 3.0: a Velocity companion that catches every player a server drops and sends each back to their own server.

**[Read the docs](https://plugins.xenastudios.co/xlimbo/)** · **[Report a bug](https://github.com/xena-studios/plugins/issues/new/choose)**

---

## Why server owners pick it

- **Every feature free.** No premium version, no early-access builds, nothing behind a Patreon.
- **It stays up when everything else is down.** That's its whole job. Each feature is turned on separately, so one that fails is logged and stays off without taking the server down, and a bad config value falls back to its default.
- **Built for everyone arriving at once.** Players are placed before they're in the world, on land that's already loaded, so a whole network landing at once never waits on world generation. The world is one floor layer and nothing else, a world border caps how far it can grow, and by default nothing is saved to disk.
- **You won't feel it running.** Players can't see each other, which takes away the biggest load a limbo has, a protection that's off costs nothing, and while limbo is empty nothing runs at all.
- **In your players' languages.** Every message in each player's client's language: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish or Simplified Chinese.
- **Every change applies on reload**, even the world's name and floor. No restarts.
- **Paper and Purpur, by design.** It's a real Paper server, so your other plugins, permissions and proxy setup all still work. Not for Folia, which can't create worlds, or Spigot.

---

## What it does

- **Catches players when the main server goes down.** Put it after your main server in Velocity's or BungeeCord's fallback list, and players land in xLimbo instead of being kicked.
- **Or let the Velocity companion catch them.** `xLimbo-Velocity.jar` on the proxy sends every player a server drops (a crash, a stop, a restart, a timeout), or who can't reach theirs as they join, to limbo instead of the menu, told why in their language. A ban or a `/kick` goes on as before. It remembers where each player came from and sends each back to their own server as soon as it answers.
- **Sends everyone back, without a stampede.** xLimbo sends players back as soon as their server is up, five per second by default, showing each player their place in line.
- **Or a limbo world on your own server.** With `send-back.via: teleport`, the limbo is a world on a server players play on: `/xlimbo send` puts a player there, and `/join` takes them back through [xTeleport](https://plugins.xenastudios.co/xteleport/), to where they were, its spawn or a warp.
- **Nobody can break it.** The floor can't be broken, players who fall are caught, and portals, liquids, fire, explosions, redstone, mobs and dropped items are all blocked. Turn off any protection you don't want.
- **Quiet.** No join, quit or death messages when your whole server lands here at once, and vanished staff ([xVanish](https://plugins.xenastudios.co/xvanish/)) aren't counted or listed.

---

## What players see

- A message telling them what happened, and a reminder in the action bar.
- An empty void with a purple glass floor, in creative with flight, so there's something to do while they wait.
- `/join` (or `/server`, `/lobby`) to go back the moment your server is up. With server-check or the companion, they're sent back on their own, with their place in line on screen.

Every message is yours to rewrite, with full MiniMessage colours and formatting. Staff get `/xlimbo list`, `/xlimbo send` and `/xlimbo back <player|all>`.

---

## Up and running in a minute

1. Run a small separate Paper server with xLimbo on it.
2. Add it to your proxy after your main server. With Velocity:

        [servers]
        main = "127.0.0.1:25566"
        limbo = "127.0.0.1:25567"
        try = ["main", "limbo"]

3. Set `main-server` in `plugins/xLimbo/config.yml` to your main server's name in the proxy, and turn on `server-check` so players go back on their own. On Velocity, put `xLimbo-Velocity.jar` in the proxy's `plugins/` and set its `limbo-server` instead: it signs its messages with Velocity's modern forwarding secret, with nothing else to set.
4. Stop your main server with someone online, and watch them land in xLimbo instead of being kicked.

**Coming from xLimbo 2.x?** Replace the jar and restart. Your config is carried forward, your edited messages move to `lang/en.yml`, the old file is kept as `config.yml.bak-v2`, and the world is kept as it is. See [Upgrading from 2.x](https://plugins.xenastudios.co/xlimbo/upgrade/).

Velocity, BungeeCord, and keeping `/join` secure: **[plugins.xenastudios.co/xlimbo](https://plugins.xenastudios.co/xlimbo/)**

**Requires** Paper 1.21.11 or newer (or Purpur), Java 21 or newer, and a proxy (Velocity or BungeeCord). The companion needs Velocity 3.4 or newer; there's none for BungeeCord. Not for Folia or Spigot. xTeleport is optional, for a limbo world on your own server.

---

## Also on

xLimbo also runs on Velocity, from its [download page](https://plugins.xenastudios.co/xlimbo/download/).

---

## More from Xena Studios

- **[xBans](https://plugins.xenastudios.co/xbans/)**: Bans, mutes and warnings. Nothing slips through. Install it on the limbo server too and it enforces the network's bans there, with nothing else to set up.
- **[xUtilities](https://plugins.xenastudios.co/xutilities/)**: Every command you need. None you don't. The everyday commands for the main server, in the same look.

Every plugin in the family: **[plugins.xenastudios.co](https://plugins.xenastudios.co/)**

Made by **[Xena Studios](https://xenastudios.co)** · Open source under GPL-3.0-only · [Source](https://github.com/xena-studios/plugins/tree/main/xlimbo)
