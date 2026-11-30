# Commands on Paper's Brigadier, from Paper 1.20.6 (2026-11-29)

#162 (Core and site): on Paper a plugin's commands were Bukkit commands, which Paper shows a
client as one `<args>`, so players got no argument names to fill in; Fabric, NeoForge and
Velocity already registered the core's tree as Brigadier nodes (`BrigadierTree`).

- **Paper with the commands lifecycle event (1.20.6 on)** puts each root on Paper's Brigadier
  (`PaperCommands`, in platform-bukkit's `modern` source set): one node per name, alias and
  `<plugin>:<name>`, built by `BrigadierTree`, so the client gets the tree, each argument's name
  and our suggestions, as on Fabric. Running one still hands the line to the core's dispatcher.
- **Picked once, at startup** (`BukkitCommands.create`): the event's classes are looked up by
  name, and `-Dxena.commands.brigadier=false` keeps Paper on the command map. Spigot,
  CraftBukkit and Paper before 1.20.6 keep today's path, unchanged, as does a plugin that starts
  after its enable (xLimbo, on the first world load), which Paper no longer takes handlers from; `PaperCommands` loads only on
  the new one. `platform.commands` stays a `BukkitCommands`, so no plugin changes.
- **One way in, as on Fabric:** Paper's event (at startup, and on `/minecraft:reload` with a
  fresh dispatcher) and a plugin's own reload both take this plugin's nodes off the dispatcher
  Paper last gave and put the wanted ones on, then send players their commands
  (`Player.updateCommands`). A label leaves it through the command map's view, which on Paper
  forwards to the dispatcher in use. Paper's registrar isn't used: it can't change commands
  after the event, so a second way in would only be more code. The server's own command of a name
  (vanilla `/gamemode`, `/clear`) gives way to ours and comes back when ours is turned off, as on
  the command map; another plugin's keeps its name and ours is `/<plugin>:<name>`.
- **Selectors:** Brigadier's word reads letters, digits and `_-.+` only, so `/msg @a hi` stopped
  in Brigadier. Paper's path gives every argument but a command's last a `CustomArgumentType`
  that the client sees as a word and the server reads as any word, so `@a` reaches the core's
  parser as it did. (Fabric and NeoForge keep Brigadier's word: no selector support there yet.)
- **`BrigadierTree` finds a command's start from each node's depth** (the words between it and
  its root), not from the context's first node: Paper 1.20.6, after `/minecraft:reload`, runs a
  command with a context that lacks the root's literal, which handed the core "Nobody" for
  `/clear Nobody`. The same on every platform that uses it. Its callbacks are
  `java.util.function` interfaces now, so one object can be several of them.
- **Metaspace** (the heaviest plugins sit at about 1.47 to 1.49 of 1.5 MB on CI): the first
  version loaded seven classes and six lambdas (+40 KB on xBans locally, +32 to 36 KB on CI). Now
  each path loads only its own: `BukkitCommands` is a thin front, the command map's code is
  `CommandMapCommands` (Spigot, CraftBukkit, old Paper), and Paper's path is one class,
  `PaperCommands`, that is every callback Paper and the tree call (made through `paperCommands`,
  since main can't see Paper's types), plus `BrigadierTree`, which is its own node class.
  `BukkitCommands$Root` is out of every startup list. On xStats, locally, the Paper path now
  costs about 9 KB and two classes over main's; CI's budgets job has the final numbers.
- **Checked:** the real client on Paper 1.21.11 and Fabric 1.21.11 (xSample, xUtilities, xBackup, whose
  check of a player without the permission now expects Brigadier's "Incorrect argument" where the
  tree is the core's, as on Fabric) (xSample's `client-checks.txt`
  now also checks the tree the client gets names `/pay`'s argument, `player`, not `args`; with
  `-Dxena.commands.brigadier=false` it fails, as it should), xUtilities' boots on Paper 1.20.6,
  1.21.11 and Folia 1.21.11 (with `/minecraft:reload`), zChat's and xLimbo's on Paper 26.3 (`/msg @a`; xLimbo keeps Bukkit's commands), and by
  hand on Paper and Folia commands turned off and on again by `/xu reload`, vanilla `/gamemode`
  coming back meanwhile, and after `/minecraft:reload`.
- Every plugin's `api-floor.txt` lists the lifecycle API, `CustomArgumentType` and
  `Player.updateCommands` (behind the class check).
