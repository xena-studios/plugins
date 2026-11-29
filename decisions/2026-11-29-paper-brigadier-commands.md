# Commands on Paper's Brigadier, from Paper 1.20.6 (2026-11-29)

#162 (Core and site): on Paper a plugin's commands were Bukkit commands, which Paper shows a
client as one `<args>`, so players got no argument names to fill in; Fabric, NeoForge and
Velocity already registered the core's tree as Brigadier nodes (`BrigadierTree`).

- **Paper with the commands lifecycle event (1.20.6 on)** registers each root through it
  (`PaperCommands`, in platform-bukkit's `modern` source set): one node per name and alias, built
  by `BrigadierTree`, so the client gets the tree, each argument's name and our suggestions, as
  on Fabric. Running one still hands the line to the core's dispatcher.
- **Picked once, at startup** (`BukkitCommands.create`): the event's classes are looked up by
  name, and `-Dxena.commands.brigadier=false` keeps Paper on the command map. Spigot,
  CraftBukkit and Paper before 1.20.6 keep today's path; `PaperCommands` loads only on the new
  one. `platform.commands` stays a `BukkitCommands`, so no plugin changes.
- **Reloads:** Paper calls the event at startup and on `/minecraft:reload`, with a fresh
  dispatcher; a plugin's own reload changes commands later, which the registrar no longer
  takes, so `sync` changes the dispatcher Paper gave in place (as on Fabric) and sends players
  their commands (`Player.updateCommands`). A label leaves it through the command map's view,
  which on Paper forwards to the same dispatcher. The server's own command of a name (vanilla
  `/gamemode`, `/clear`) gives way to ours and comes back when ours is turned off, as on the
  command map; another plugin's keeps its name and ours is `/<plugin>:<name>`.
- **`BrigadierTree` finds a command's start from each node's depth** (the words between it and
  its root), not from the context's first node: Paper 1.20.6, after `/minecraft:reload`, runs a
  command with a context that lacks the root's literal, which handed the core "Nobody" for
  `/clear Nobody`. The same on every platform that uses it.
- **Checked:** the real client on Paper 1.21.11 (xSample's `client-checks.txt` now also checks
  that the tree the client gets names `/pay`'s argument, `player`, not `args`; with
  `-Dxena.commands.brigadier=false` it fails, as it should), xUtilities' boots on Paper 1.20.6,
  1.21.11 and Folia 1.21.11 (with `/minecraft:reload`), and by hand on Paper and Folia a command
  turned off and on again by `/xu reload`, with vanilla `/gamemode` coming back meanwhile.
- **Cost:** the new path loads `PaperCommands`, its handler and `BrigadierTree`'s classes as a
  plugin starts on Paper, and no longer `BukkitCommands$Root`; every plugin's `api-floor.txt`
  lists the lifecycle API and `Player.updateCommands` (guarded by the class check).
