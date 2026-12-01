# xBans: reasons saved without colour codes, and mutes on subcommands (2026-11-30)

#397 and #396, from running Season 7, in xBans 2.0.0's unreleased version.

**Reasons are markup, cleaned where they come in.** A reason is cleaned once, in
`Punisher.punish` and `Punisher.revoke` (every command, the API, the warning actions, and the
`/punish` menus to come all pass through there), and in the import's `keyed` step:

- Without `xbans.reason.color`, legacy codes (`&c`, `§c`, `&#RRGGBB`, `&x&R&R&G&G&B&B`) and our
  tags are taken out, again and again until the text reads the same as markup as it does as
  text, so a `\<red>` typed to dodge the cleaning can't come back as a tag. `&` before a code
  letter is a code, as in every Minecraft plugin: `R&D` loses its `&D`.
- With it, the codes are saved as our tags (`&c` as `<red>`), so the stored reason is markup
  whatever #394 does to `Markup.parse` later.
- The `<reason>` placeholder renders the reason as markup. A cleaned one shows exactly as saved;
  a coloured one shows its colours (and could carry a click or hover: the node is trusted).
- **Who may colour:** a player sender needs the node; the console and command blocks always may
  (config's warning actions and templates are the owner's text). Through the API, a request with
  no staff member may (a plugin's own reason); one naming a staff member follows their
  permission while they're online, and is cleaned when they're offline, since it can't be read.
- **Imports are always cleaned:** LiteBans and others kept the codes their staff typed, and
  there's no sender to ask. Template reasons and `default-reason` are config text and kept.
- `xbans.reason.color` is nobody's by default, as the staff limits are: the issue's point is that
  staff (often operators) type codes by habit, so stripping is what an operator gets too.

**Subcommands.** A `mutes.blocked-commands` entry of more than one word is a command and the
first arguments it's blocked with, matched word for word and ignoring case; the command is
matched by any of its names as before. It's kept as a map from name to argument lists in the
plugin's existing cache field, so nothing new loads at enable (xBans' Bukkit metaspace is at its
limit). Where xBans sees commands before they run: Paper, Folia, Spigot and Minestom. Fabric,
NeoForge, Forge and Sponge block `/me` and `/say` by name only, and Hytale none, as before.
