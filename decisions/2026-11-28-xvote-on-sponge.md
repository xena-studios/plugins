# xVote on Sponge: its own receiver, rewards through Minecraft's commands (2026-11-28)

xVote's Sponge adapter (`xvote/sponge`, M16, #134), on platform-sponge ([2026-11-28-platform-sponge.md](2026-11-28-platform-sponge.md)). In 2.0.0, the unreleased version ([2026-11-28-neoforge-and-forge.md](2026-11-28-neoforge-and-forge.md)).

- **As on Fabric:** xVote's own Votifier v1 and v2 receiver; rewards through Minecraft's `/give` (what doesn't fit drops at the player's feet) and `/playsound`, run through Sponge's command manager; money through xMoney's API by reflection once the server has started; behind a proxy, votes arrive through the database's change feed (the proxy layer has no Sponge end). Imports read Bukkit plugins' folders under `plugins/`, where a server moved from Bukkit keeps them.
- **The jar is 1,053 KiB** (budget 1,180), over the 500 KiB target for the stdlib and the YAML parser inside.
- Booted with its console checks (test votes signed and sent through the receiver's socket, end to end) on SpongeVanilla 1.16.5 (API 8, Java 17) and 26.3 (API 21, Java 25) in CI. By hand on 1.16.5, a test vote for an online mineflayer player paid its diamond and sound at once and `/vote` showed the streak.
