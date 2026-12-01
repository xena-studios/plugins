# xPlots changelog

## 2.0.0 (unreleased)

Not released yet: 2.0 ships with the other plugins' rewrites, once they've all run on our own servers (ROADMAP.md, Release). Until then 1.0.2 is the release, and 1.x gets its fixes.

Replace the jar and restart. Your fields, plots, rents, members, signs and saved blocks are read as they are (the database is 1.x's, and 1.0.2 put back reads it again), your config is carried forward with the old one kept as `config.yml.bak-v1`, and any message, sign line or menu text you changed moves to `lang/en.yml`. See [Upgrading from 1.x](https://plugins.xenastudios.co/xplots/upgrade/).

### Added

- **Spigot, CraftBukkit and Folia, from 1.13.** One jar from Spigot 1.13 to the newest Paper and Folia; 1.x ran on Paper 1.21.11 and newer only. On Folia each sign and each plot's reset runs on its own region's thread.
- **Fabric**, as a server-side mod for 1.20.1, 1.21.11 and 26.3: the same fields, plots, rent, signs, menus, commands and resets, with xMoney, xTeleport, xRewind and xVanish beside it. Fields are xPlots' own regions there, with no WorldGuard: what players, explosions, fire, fluids, pistons and mobs do in them is stopped through the core's world hooks. See [Install](https://plugins.xenastudios.co/xplots/install/#protection) for what Fabric can't stop.
- **NeoForge 1.21.1, 1.21.11 and 26.3** and **Forge 1.20.1**, a jar per line, with Kotlin for Forge: xPlots works there as on Fabric, and the loaders' own events keep mobs that take blocks away and explosions' item frames and paintings out of fields too.
- **Field flags.** What the world may do in a field, `explosions`, `fire`, `fluids`, `pistons` and `mob-griefing`, is `protection` in the config (each `deny`, 1.x's protection) or one field's own with `/xplots field set <field> <flag> allow|deny`, on every platform. Plot signs are always kept.
- **Rent that renews itself.** `plots.auto-renew` (or one field's `auto-renew`) renews a plot from its owner's balance an hour before it runs out, online or not; the owner can turn it off in the plot's menu. Each renewal is charged once at most, even across a crash: it's written down before the money is taken, and a start that finds one unsettled checks xMoney's ledger. An owner who was away is told when they next join, even after a restart.
- **xMoney.** Rent is paid through xMoney's API when it's installed, each payment in its ledger with the plot ("xPlots: rent for box-12"); any economy through Vault otherwise. `currency.type: economy` is the new name for 1.x's `vault`, which still works.
- **Plot homes in xTeleport.** With xTeleport 2.0, each plot a player rents is in `/homes` and `/home box-12`.
- **Rolling back griefing in a plot.** With xRewind 2.0, `/plots rollback <player> [time]` undoes what a player did in your plot, and only there; staff have `/xplots plot rollback <plot> <time> <player>`. New permission `xplots.rollback`, everyone's.
- **xVanish.** Vanished players aren't offered in the member picker or completed in `/plots add`.
- **WorldEdit's selection.** `/xplots select` with no corners takes it.
- **`&` colour codes** in `config.yml` and `lang/` files, as other plugins take them: `&c`, `&l`, `&#B48CFF` and `&x&B&4&8&C&F&F`, mixed freely with the tags. What players type is never read that way. See [Formatting text](https://plugins.xenastudios.co/start/formatting/#colour-codes).
- **`/xena reload`** reloads every Xena plugin on the server at once, each as its own reload does, and says how each went (`xena.reload`, operators by default; `/xenaproxy reload` on a proxy). See [Installing](https://plugins.xenastudios.co/start/installing/#reload-every-plugin-at-once).
- **In every player's language.** Every message, sign line and menu text is in `lang/`, in English, German, Spanish, French, Brazilian Portuguese, Russian, Polish and Simplified Chinese (the seven drafted by machine translation, to be read by native speakers), and staff replies are translatable too.
- **A developer API, xPlots' first.** `XPlots.api()`: every field and plot from memory, renting, members and rent changes behind cancellable events (also Bukkit events), price modifiers, access rules and region backends for other region systems. See [Developer API](https://plugins.xenastudios.co/xplots/developer-api/).
- `/xplots debug` and `/xplots forget <player>`, the admin subcommands every Xena plugin has.

### Changed

- The database is read off the server thread as xPlots starts. Until it has been, a moment, nobody can change a block anywhere (xPlots can't tell yet where its fields are), so plots are still never unprotected.
- Messages, sign lines and menu texts left `config.yml` for `lang/`; the theme is in `messages.theme`, shared with the other Xena plugins unless set; `update-checker` is `updates`.
- With no field yet, xPlots runs no timer at all.

## 1.0.2

### Fixed

- `/xplots reload` from the console of an empty server now runs while Paper has paused it, instead of waiting for a player to join.
- After `/xplots plot create`, the reply said the plot's sign is in the middle of its south edge. It's placed as the field's signs are, which is the left corner by default; the reply says so now.
- While Modrinth is still reviewing xPlots, the update checker asks GitHub for its releases instead, so you hear about new versions either way. It sends GitHub only xPlots' version, as it does Modrinth.

## 1.0.1

Replace the jar and restart. Your config gains two sign settings; everything else is kept.

### Added

- **Corner signs.** `signs.position` puts each plot's sign at its `left-corner` (the new default), `right-corner` or `middle`, as seen from the walkway, and `signs.rotation` turns corner signs `diagonal`, out from their corner, so they read from both walkways where they cross. A field can have its own with `/xplots field set <field> sign-position` and `sign-rotation`, which move its signs at once. Fields made with 1.0.0 keep their signs where they are until you run `/xplots field signs <field>`.
- Sneak and right click a plot's sign with the wand to turn it 45°. Moving a sign with the wand faces it toward you to the nearest 22.5°, not just the four sides.

### Fixed

- The plot menu's pay buttons showed the plot's rent and time left instead of what paying 1, 2 or 3 periods costs and adds, and "Buy a member slot" showed the rent instead of the slot price. What players were charged was right; the "Paid" message showed the same wrong amount.
- The field preview's outline was the same green as grass, so it was hard to see on a grass field. It's white now, and twice as dense.

## 1.0.0

The first release. Drop the jar in and start the server: plots are kept in SQLite in its own folder, with nothing to set up. Run `/xplots wand`, select the plot area, and `/xplots field create box size:5 path:2`.

### Setting up

- A whole field of plots from one selection: any plot size (`size:5`, `size:5x7`) and path width, centred in the selection and previewed in particles before `/xplots confirm`.
- Every plot's sign is placed for you, on the path facing its plot. Move one with the wand.
- `/xplots plot create` for a single plot that doesn't fit the grid.
- Fields share settings: price, rent period, prepaid limit, member slots, slot price, reset and abandon refund. Each can be changed per field with `/xplots field set`.

### Renting

- Click a free plot's sign to rent it, after a menu that shows what it costs.
- `/plots` and the plot menu: pay up to three periods ahead (to a week by default), add and remove members, buy member slots, teleport home, abandon.
- Rent through Vault, or with an item matched by material, name and custom model data.
- Warnings a day and an hour before rent runs out, or when the owner next joins.
- `xplots.limit.<n>` lets a player rent more than one plot.

### Protection and reset

- Only a plot's owner and members build, open containers and use doors there. Paths, signs and free plots are staff's alone; `xplots.bypass` builds anywhere.
- Pistons, liquids, fire, explosions, mobs and growing trees can't cross into or between plots.
- When rent runs out or a plot is abandoned, it's put back as it was made, a few milliseconds per tick.
- With WorldGuard installed, one region per field allows building, so a world-wide `build deny` doesn't block plots.

### Also

- PlaceholderAPI: `%xplots_owned%`, `%xplots_time_left%`, `%xplots_plot%`, `%xplots_plot_owner%`.
- Every message, sign line and menu button is in the config.
