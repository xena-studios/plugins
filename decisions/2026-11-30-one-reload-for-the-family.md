# One reload for the whole family: `/xena reload` (2026-11-30)

#393, from running Season 7: a server with six Xena plugins typed six reload commands after
changing the family's settings or theme.

- **One command, `/xena reload`** (`/xenaproxy reload` on a proxy, so a player's `/xena` still
  reaches the server behind it). It reloads every Xena plugin on the server, one after the other
  on the global thread (on the next tick, outside the command, as each plugin's own reload runs),
  each through its own `Reloader`, exactly as `/<plugin> reload`. It answers with the lines each
  plugin's own reload would have given (`core.reload.*`, in the sender's language), so no new
  message needed translating.
- **Who owns it: the first plugin to build its command tree,** the same rule as elsewhere in the
  family: the board's `xena.reload-owner.v1` map, set with `putIfAbsent`. The core
  adds the root to that plugin's tree (`CommandTreeBuilder`, for a tree with `mount(admin)`),
  never over a root of the plugin's own. Nothing changes in the plugins' code.
- **How plugins reach each other: the board.** As its tree is built, each plugin puts
  `[name, handle]` under its name in `xena.reload.v1`. Only JDK types may cross the board (`FamilyBoard`'s
  rule), so a handle is the plugin's own `JvmFamilyBoard`, which is a `java.util.function.Function`:
  asked `[name, argument]`, it runs the call the plugin offered under that name
  (`FamilyBoard.handle` and `FamilyBoard.call`). The call itself is the admin commands' reload
  handler, a class already loaded for the tree. Offering it therefore **loads no new class at
  startup** (decisions/2026-11-25-a-lighter-core.md), and everything `/xena reload` runs is in
  `AdminRuns`, which loads on first use. A reload answers `[on, problems, modules, reasons]`
  (a boxed count and three `String[]`), or `[null]` if it threw.
- **`xena.reload`, operators by default,** isn't declared by any plugin: it belongs to all of them,
  and Bukkit warns when two plugins declare one node. An undeclared node is operators' on Bukkit,
  and the core's checks use the permission's own `OP` default elsewhere.
- **Limits, documented:** a plugin built on a core without this isn't reloaded by it. If the
  owning plugin is removed while the server runs (PlugMan-style tools, which the family doesn't
  support), `/xena` is gone until the next restart. A plugin disabled for good while the server
  runs keeps its entry, and its reload is reported as failed if it throws.
- **Its size:** 1.5 to 2.5 KiB in each shrunk jar (the owner's command, the board's call, and
  the replies, which `reload` and `/xena reload` share). The jars already within that of their
  lines had them raised: xLimbo on Bukkit (620 to 628 KiB), xTwin (345 to 349), zChat on
  BungeeCord (420 to 445, beside #407/#408's growth), and on Fabric xUtilities 1.20.1 (476 to
  480), xVanish 26.3 (551 to 554) and xSample 1.20.1 and 1.21.11 (485 to 492) and 26.3 (500 to 506), and xSample on NeoForge and Forge (490 to 497).
- **Metaspace:** no new class is loaded at startup, and R8 still folds `FamilyBoard` into the
  platform's one board class. It stops doing so if a lambda captures a value typed `FamilyBoard`,
  so `/xena reload`'s task asks the platform for the board instead. To make room in the plugins
  at the 1.5 MB line, the `&`-code reader from #394 also moved out of `Markup`'s companion into
  `LegacyCodes`, which loads only when a message or setting has an `&` or `§`.
- **Boot checks:** a reload re-arms xBackup's first scheduled backup a minute later. xBackup's boot
  checks now wait for `/backup now`'s reply rather than any "Backed up" line, so a scheduled backup
  running at the same moment can't satisfy them early.
