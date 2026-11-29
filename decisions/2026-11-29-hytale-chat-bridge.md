# The chat bridge on Hytale (2026-11-29)

M19 (#136), for zChat on Hytale: platform-hytale's `chat()`, `HytaleChat`, the core's chat bridge
(DECISIONS.md, "The chat bridge") through Hytale's `PlayerChatEvent`, which
[2026-11-28-platform-hytale.md](2026-11-28-platform-hytale.md) left for zChat.

- **Hytale's chat event** is asynchronous (`registerAsyncGlobal`, heard off every world's thread),
  cancellable, and carries the sender, the targets and the text. After its listeners, Hytale
  formats the line **once**, with the sender (`PlayerChatEvent.Formatter`), and sends that one
  line to every target and the console. Hytale's chat isn't signed.
- **So, as on Minestom:** nothing changed, Hytale sends it; stopped, the event is cancelled; any
  change (text, recipients, a rendering) cancels it and the bridge sends the line itself, drawn
  once per group of viewers, to each recipient and the console. A formatter can't do that: it
  draws one line for everyone. Without a rendering the bridge's line is Hytale's own default
  format.
- **Priority:** Hytale's event priorities run lowest first, from FIRST (-21844) to LAST (21844):
  LOWEST is FIRST, NORMAL 0, MONITOR LAST, as Bukkit's.
- **Tested** in `HytaleChatTest` with Hytale's own event and player objects (built without a
  connection), through a sink in place of the connection. Not tried in-game: nothing joins a
  Hytale server in CI. zChat's Hytale build is experimental until someone with the game has.
