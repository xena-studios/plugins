# Fabric 1.20.1 reads each player's client language through a mixin (2026-11-29)

#162 (Fabric): Minecraft 1.20.1 reads the client's options packet and keeps nothing of its
language (1.20.2 keeps it in `ClientInformation`), so on Fabric 1.20.1 every player read the
family's `default-language`, and `language: auto` did nothing there.

- **A players mixin, every Fabric mod's:** `ClientLanguageMixin` on `ServerPlayer.updateOptions`
  records the packet's language in `ClientLanguages` (weak by player), and the family's player
  cache listens, so the language is recorded before the client's next packet is handled. Each
  mod's `fabric.mod.json` lists `<id>-players.mixins.json` (renamed and relocated by
  `xena.fabric-mod`, as the world hooks' config is). The 5-second comparison stays as it was.
- **1.20.1 only:** newer lines leave the mixin's class out and ship the config with no mixins,
  so nothing changes there. A mod that doesn't list the config just reads `default-language` on
  1.20.1, as before.
- **The client arrives after the join:** on 1.20.1 the client sends its options just after it
  joins, so what a plugin sends in the join itself is in `default-language`.
- **Checked by real clients:** `boot-fabric.sh` no longer passes `--fixed-language` on 1.20.1,
  so every Fabric client step there expects Joiner's German and a change to English, as on
  1.21.11 (xUtilities' passed locally on 1.20.1).
- **A respawn** makes a new player object, which has no entry: the cache keeps the language it has
  (a missing one is "no change"), as xUtilities' client check after a death shows.
- Forge 1.20.1 already kept it (Forge's `ServerPlayer.getLanguage()`); not changed.
