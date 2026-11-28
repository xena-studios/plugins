# xBans on Sponge: the door at Sponge's login, mutes by event (2026-11-28)

xBans' Sponge adapter (`xbans/sponge`, M16, #134), on platform-sponge ([2026-11-28-platform-sponge.md](2026-11-28-platform-sponge.md)). In 2.0.0, the unreleased version ([2026-11-28-neoforge-and-forge.md](2026-11-28-neoforge-and-forge.md)).

- **A banned player is refused at Sponge's `ServerSideConnectionEvent.Login`,** before they're in the world, with the ban screen, and again at join. Sponge fires the login on the server thread, so a login in the seconds after a start, before the bans are read, isn't waited for there (Fabric's waits up to 10 seconds off the thread): it's turned away with the starting screen, as when the database can't be reached.
- **Mutes:** chat is stopped on the event the chat bridge listens to (`PlayerChatEvent` on API 8, `Submit` from 17), `/me` and `/say` on `ExecuteCommandEvent.Pre`, and zChat's `/msg` through zChat's mute seam, as on Fabric. Sponge 17 still tells the client a stopped `/me` is an "unknown or incomplete command" beside xBans' muted line, whatever result the event is given; nothing is sent.
- **A player's address** is read through `ServerPlayer.connection()`, whose return type changed after API 8 (`ServerPlayerConnection`, then `ServerSideConnection`): asked for by name once and read as the `RemoteConnection` both are.
- **Imports:** the server's own ban lists (`vanilla`); the others read Bukkit plugins' files. Commands xBans runs (`dispatch`) go through Sponge's command manager.
- **The jar is 1,103 KiB** (budget 1,210), over the 500 KiB target for the stdlib and the YAML parser inside.
- Booted with its console checks (a ban's life, mutes, warnings, IP bans, lookups, the vanilla import's dry run, a reload) on SpongeVanilla 1.16.5 (API 8, Java 17) and 26.3 (API 21, Java 25) in CI. By hand, on 1.16.5 and 1.21.10: a banned mineflayer client was refused at the login with the ban screen, and a muted one's chat, `/me` and `/say` reached no one.
