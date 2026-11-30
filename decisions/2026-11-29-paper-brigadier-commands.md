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
- **Metaspace** (xBans and xMoney sit at about 1.48 of 1.5 MB on CI): the first version loaded
  seven classes and six lambdas (+40 KB locally on xBans); now `PaperCommands`, one inner object
  for every Paper callback, `BrigadierTree` with one class for its nodes' callbacks, and
  `BukkitCommands$Host`, with `BukkitCommands$Root` out of every startup list (Paper doesn't
  use it). CI's budgets job has the numbers.
- **Checked:** the real client on Paper 1.21.11 and Fabric 1.21.11 (xSample's `client-checks.txt`
  now also checks the tree the client gets names `/pay`'s argument, `player`, not `args`; with
  `-Dxena.commands.brigadier=false` it fails, as it should), xUtilities' boots on Paper 1.20.6,
  1.21.11 and Folia 1.21.11 (with `/minecraft:reload`), zChat's on Paper 26.3 (`/msg @a`), and by
  hand on Paper and Folia commands turned off and on again by `/xu reload`, vanilla `/gamemode`
  coming back meanwhile, and after `/minecraft:reload`.
- Every plugin's `api-floor.txt` lists the lifecycle API, `CustomArgumentType` and
  `Player.updateCommands` (behind the class check).
