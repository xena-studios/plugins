# xLimbo changelog

## 3.0.0 (unreleased)

Not released yet: 3.0 ships with the other plugins' rewrites, once they've all run on our own servers (ROADMAP.md, Release). Until then 2.1.0 is the release, and 2.x gets its fixes.

A rewrite on the new core. Replace the jar and restart: your 2.x config is carried forward, the old file is kept as `config.yml.bak-v2`, and the world is kept as it is. Still Paper 1.21.11 or newer (or Purpur) and Java 21. See [Upgrading from 2.x](https://plugins.xenastudios.co/xlimbo/upgrade/).

### New

- **A companion for Velocity**, `xLimbo-Velocity.jar` beside the Paper jar. A player a server drops (it crashed, stopped, restarted or timed out, as `catch.reasons` says), or who can't reach theirs as they join the network (down or full), goes to the limbo server instead of the menu, told why in their language; a ban or a `/kick` goes on as Velocity has it. The companion remembers where each player in limbo came from, asks those servers whether they're up every `check-every` seconds, and tells the limbo server, whose queue sends each one back to their own server as soon as it answers (`/join` too). While it speaks, server-check isn't needed. `/xlimboproxy status`, `reload` and `debug` on the proxy. Nothing to set beyond `limbo-server`: the two sides sign their messages with Velocity's modern forwarding secret. See [Network setup](https://plugins.xenastudios.co/xlimbo/network-setup/#the-velocity-companion). There's no BungeeCord companion.
- **A limbo world on your own server.** `send-back.via: teleport` makes the limbo a world on a server players play on: `/xlimbo send <player>` (or the API, or xTeleport's `xlimbo` destination) puts a player there, and `/join` takes them back with a teleport to `send-back.destination`: where they were (`previous`), xTeleport's spawn, one of its warps, or another plugin's destination. Players sent in this way are in adventure mode rather than creative, so nothing made there comes back with them, and get their game mode back as they leave. `send-back.via: proxy`, a network's fallback, stays the default.
- **With xTeleport**, every teleport back goes through its API, with its safety check, and xLimbo gives it an `xlimbo` destination.
- **With xVanish**, vanished players aren't counted or listed for players who can't see them: in `/xlimbo`, `/xlimbo list` and the queue's place and total.
- **Every message in each player's language**: English, German, Spanish, French, Brazilian Portuguese, Russian, Polish and Simplified Chinese (the seven besides English are drafts, awaiting native speakers). Messages are in `lang/` now; the ones you changed in 2.x's `config.yml` are copied into `lang/en.yml`.
- `/xlimbo list` (who's in limbo and their place in line), `/xlimbo send <player>`, `/xlimbo back <player|all>`, and the admin subcommands every Xena plugin has: `/xlimbo reload`, `debug` (a report to share when asking for help) and `forget`.
- The welcome is sent a second after a player joins, once their client has said which language it's in.
- **No work while limbo is empty.** The action bar, the return queue and the entity sweep run only while someone is in limbo, and start again with the next arrival.
- **A lighter start.** xLimbo is enabled before the worlds load, as before, so a world in `bukkit.yml` can use its generator, but starts as the first of them loads: by then its classes have loaded on a thread of their own, so the server's thread spends about a third of the time on it (about 45 ms instead of 130 on two cores).
- [bStats](https://plugins.xenastudios.co/start/privacy/#bstats) anonymous usage statistics on the Velocity companion too, under its own service; turn them off in the proxy's `plugins/bStats/config.txt`.
- **`&` colour codes** in `config.yml` and `lang/` files, as other plugins take them: `&c`, `&l`, `&#B48CFF` and `&x&B&4&8&C&F&F`, mixed freely with the tags. What players type is never read that way. See [Formatting text](https://plugins.xenastudios.co/start/formatting/#colour-codes).
- **`/xena reload`** reloads every Xena plugin on the server at once, each as its own reload does, and says how each went (`xena.reload`, operators by default; `/xenaproxy reload` on a proxy). See [Installing](https://plugins.xenastudios.co/start/installing/#reload-every-plugin-at-once).

### Changed

- The theme and the language are the family's (`plugins/Xena/config.yml`) unless set in xLimbo's `messages`. A colour you'd changed in 2.x stays xLimbo's own.
- The update checker is `updates` (`update-checker.enabled` became `updates.check`).
- `/xlimbo info`'s permission: the info is everyone's; `xlimbo.admin` grants reload, debug and forget, and `xlimbo.list`, `xlimbo.send` and `xlimbo.back` are new, operators' by default.

### For developers

The API is new: `XLimbo.api()` by `PlayerRef`, with `sendToLimbo`, holds and priorities, and five events (`PreEnterLimboEvent` and `PreReturnEvent` cancellable, `EnteredLimboEvent`, `ReturnedEvent`, `MainServerStatusEvent`) on xLimbo's bus and as Bukkit events in `co.xenastudios.xlimbo.api.bukkit`. 2.1.0's `XLimboApi.get()` and its Bukkit events are gone: see [Developer API](https://plugins.xenastudios.co/xlimbo/developer-api/#from-2x).

## 2.1.0

Replace the jar and restart. Your config is kept as it is.

### Added

- A developer API, so other plugins can work with xLimbo: they can see whether the main server is up and who's waiting to go back, send players back (through the queue, so the main server isn't flooded), and hear when players arrive, are about to be sent back, or the main server goes up or down. See [Developer API](https://plugins.xenastudios.co/xlimbo/developer-api/). It costs nothing unless a plugin uses it.

### Fixed

- `/xlimbo reload` works on an empty server. Paper pauses a server that's been empty for a minute, and the reload waited for the next player to join.

## 2.0.3

Replace the jar and restart. Your config is kept as it is.

### Fixed

- Turning on `player.set-creative` or `player.enable-flight` and running `/xlimbo reload` now applies to players already in limbo. Before, it applied only to players arriving after.

### Changed

- With only the queue's action bar on, xLimbo no longer checks every player each time it repeats while nobody is waiting.

## 2.0.2

Replace the jar and restart. Your config is kept as it is.

### Fixed

- Changing `server-check` or `auto-join` and running `/xlimbo reload` no longer resets the limit of three automatic tries in five minutes, so a player the main server keeps refusing isn't sent back again because of a reload. Players also keep how long they've been waiting.
- Reloading xLimbo in place (`/reload confirm` or a plugin manager, which Paper doesn't support) now lets go of the limbo world it made and makes it again, bringing players back in. Before, the world kept the old copy of xLimbo's generator, so xLimbo warned it had no void floor and the old copy stayed in memory. Restarts and `/xlimbo reload` were never affected.

## 2.0.1

Replace the jar and restart. Your config is kept as it is.

### Changed

- The action bar is easier to read on the purple floor: the default hint and queue line are white with a bold highlight, instead of gray. New configs get it; to update yours, change `action-bar.message` and `queue.action-bar` as in the [default config](https://plugins.xenastudios.co/xlimbo/configuration/).
- Lighter when parts are off: with `server-check` off, nothing checks the main server every second any more, and the void rescue's movement listener only runs while `void.enabled` is on (cancelling void damage alone no longer needs it). `server-check.interval-seconds` changes now apply on reload.

### Fixed

- A temporary limbo world whose folder is a link (to a RAM disk, say) is emptied and remade where the link points, keeping your link. Before, the link itself was deleted.
- If the limbo world can't be unloaded to apply a new floor, it's kept as it is and the console says to restart. Before, xLimbo could record a floor the world didn't have, so later startups never rebuilt it.
- Changing the world or spawn radius soon after startup no longer leaves the old spawn area loaded.
- Upgrading from 1.x when the server asks for xLimbo's generator early no longer skips taking over the 1.x world.
- A config file that can't be saved back (a read-only folder, or a mounted volume that can't replace files in one step) no longer loses your settings: they're used as written, with a warning, and backups don't pile up on every start.
- Clicking the link in the update notice now opens the new version's Modrinth page. Before, it opened nothing.

## 2.0.0

A rewrite. Replace the jar and restart: your 1.x config is carried forward, and the old file is kept as `config.yml.bak-v1`. xLimbo 2 takes over the world 1.x made, builds and all if you kept it saved.

**Needs Paper 1.21.11 or newer** (or Purpur) and Java 21. 1.x ran on 1.18.2 and newer. Still not for Folia, which can't create worlds.

### New

- **Send everyone back when the main server is up.** With `server-check` on, xLimbo asks your main server for its status every few seconds, and sends players back the moment it's fully started.
- **A paced return.** Automatic returns go out a few players a second (`queue.per-second`), so the main server isn't flattened the moment it's back, and each player sees their place in line on the action bar.
- A player the main server keeps refusing, such as one banned there, is sent back automatically at most three times in five minutes, so they aren't bounced forever.
- The console says when the world is ready, and how long its spawn area took to load.
- A `theme` at the top of the config: a prefix and four colours xLimbo's messages use. If you never changed a 1.x message, it gets the new look; any you changed are kept.
- An update checker, and [bStats](https://bstats.org/plugin/bukkit/xLimbo/34867) anonymous usage statistics. See [Privacy](https://plugins.xenastudios.co/start/privacy/) for exactly what each sends, and how to turn them off.

### Faster arrivals

- Players can't see each other by default (`player.hide-others`). With hundreds arriving in one spot, everyone tracking everyone else is a limbo's biggest load.
- Players are placed before they're in the world, rather than teleported straight after joining, so each arrival loads one spot, once.
- The land where players arrive is kept loaded, so a whole network landing at once never waits for world generation.
- Arrivals spread up to 64 blocks from the centre by default, rather than 4000. 1.x's spread gave nearly every player fresh land to generate and send. A 1.x config still on 4000 gets 64; one you changed is kept.
- No weather, and no advancement messages.

### Everything applies on reload

- `/xlimbo reload` now applies every setting, `/join`'s aliases included.
- Changing the world's `name`, `floor-block` or `floor-y` rebuilds the world on reload: players are moved out for a moment and put back.
- A config file that isn't valid YAML no longer loses your settings: xLimbo says where the error is and keeps running with the settings it had (or the defaults, at startup) until it's fixed.

### Changed

- The floor is purple stained glass by default, easier to see against the void. A 1.x config still on plain glass gets purple; any other block you chose is kept.
- `floor-block` takes a block as Minecraft names it, such as `white_stained_glass`; 1.x's `GLASS` still works.
- With `auto-save: false`, the world is deleted and made fresh on every startup, so nothing is ever kept on disk.
- With server-check on, players go back as soon as the main server is up, and `auto-join` isn't used.
- xLimbo marks the worlds it makes, and only ever deletes or rebuilds one it marked. A world of the same name it didn't make is left alone.
- The floor must be a solid block that doesn't fall. It can't be blown up, even with explosions allowed, and it doesn't melt or decay.
- The stray-entity sweep leaves armour stands, item frames, paintings, display, marker and interaction entities, and anything tagged `xlimbo.keep`.
- `/join` can be turned off.
- Protections that are off no longer listen for events at all.
