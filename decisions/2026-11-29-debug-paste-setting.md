# A family setting to turn off debug report uploads (2026-11-29)

#162 (Core and site): `/<plugin> debug` uploaded its report to mclo.gs unless the server ran
with `-Dxena.debug.paste=false`, which an owner can't always set (shared hosts).

- **`debug.paste: true` in the family's config** (`plugins/Xena/config.yml`,
  `config/xena/config.yml` on the mod loaders), so one line turns uploads off for every Xena
  plugin. Not a per-plugin setting: an owner who doesn't want reports leaving the server wants it
  for all of them.
- **Read as each report is published**, from the family's config as that plugin last loaded it
  (`Family.debugPaste`, set by every `Family.load`), so it applies on the next reload with no
  wiring through each plugin's adapter. Kept on `Family`'s companion: every plugin's core copy
  loads the same file, and a static avoids a new class at startup (only the config section,
  `FamilyConfig.DebugReports`, is new).
- **The JVM property still works** and wins: the adapters pass no paste service with it, as
  before; tests and boot scripts rely on it.
- **With uploads off** the report goes to `debug/` in the plugin's folder, as before, and a new
  message, `core.debug.share`, says how to share it (mclo.gs by hand, or the file). English plus
  the seven machine-drafted languages in every plugin's `lang/`.
- Documented on the Privacy page (`/start/privacy/#debug-reports`).
