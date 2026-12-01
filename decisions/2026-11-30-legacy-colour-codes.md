# `&` colour codes in what owners write, never in what players type (2026-11-30)

#394, from running Season 7: owners coming from other plugins paste `&c`, `&l` and `&#RRGGBB`
into configs and `lang/` files, and our markup showed them as they were.

- **One place, at parse time.** `Markup.parse(input, tags, legacy = true)` reads the codes as
  their tags while it parses, mixed freely with tags: `&0`-`&f`, `&k` `&l` `&m` `&n` `&o`, `&r`
  (as `<reset>`), `&#RRGGBB` and Bukkit's `&x&R&R&G&G&B&B`, in either case, with `§` as well as
  `&`. `\&` is an `&` that starts no code. Nothing is rewritten in the files, so `/reload` and
  `/debug` show what the owner wrote.
- **Minecraft's rule for colours.** A colour code ends the `&` colour and styles before it
  (`&l&c` is red, not bold), as owners expect from other plugins. It only ends codes right on top
  of what's open: a tag written after a code (`&c<bold>x &ay</bold>`) stays open, since tags
  close only with their own `</...>`.
- **Off by default.** `Markup.parse(input, tags)` is unchanged, so everything players type and
  everything that concatenates player text into markup (zChat's styled chat, mute reasons from
  other plugins, xBans' API notifications) reads `&c` as `&c`, as before. It's on where text
  comes from the owner's files: the `MARKUP` config type, `lang/` messages (`Translations`), the
  theme's prefix and styles, zChat's formats, xUtilities' link commands, xVote's reward
  messages, xMarket's shop titles, names and lore, and xBans' silent-broadcast prefix.
  Placeholders are filled in after parsing, so a player's name or a ban reason with `&c` in it
  stays plain everywhere.
- **Telling support.** `/<plugin> debug` notes "uses & colour codes" under a file that has any,
  the first thing to check when a colour looks wrong. No startup line: it'd be noise for the
  owners who use codes on purpose.
- **The cost:** a word like `R&D` reads `&D` as light purple, as in every plugin that takes
  codes; write `R\&D`. No shipped message or default has such an `&` (checked when this landed).
