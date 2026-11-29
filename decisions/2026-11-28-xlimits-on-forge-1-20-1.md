# xLimits on Forge 1.20.1 (2026-11-28)

xLimits needs the core's world hooks, which Forge 1.20.1 now has (decisions/2026-11-28-world-hooks-on-forge-1-20-1.md), so its `neoforge/` build makes a Forge 1.20.1 jar too, `xlimits-forge-1.0.0+1.20.1.jar`, from the same source with no change to its code: in 1.0.0, the unreleased version, which its changelog already named. It's 533 KiB before the SRG remap (budget 580, as the NeoForge lines). Its `mods.toml` is the NeoForge descriptor in Forge's terms, without the `[[mixins]]` table (the mixin config goes in the manifest).

A real client now checks xLimits on the NeoForge tree's client cells (NeoForge 1.21.1 and Forge 1.20.1; `xlimits/neoforge/client-checks.txt`, seeded with the Bukkit boot's caps): a second hopper refused and gone, a spawn egg past the cap of 3 cows refused with the player told why, both through the hooks' mixins. Passed on both locally.
