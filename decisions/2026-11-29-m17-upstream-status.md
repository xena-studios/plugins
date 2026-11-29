# M17 waits on upstream: where Pumpkin, pumpkin-api-kt, YAML and Vine stand (2026-11-29)

M17 (Pumpkin and Vine, ROADMAP.md) starts once Pumpkin's plugin ABI is stable. Checked again on 2026-11-29, before the release, nothing it waits on has moved far enough, so M17 stays after the release and every platform wave before it (M16, M18, M19) went into the unreleased majors without it.

- **Pumpkin's plugin ABI.** v0.1 is frozen. v0.2, the one worth building on, is still behind a feature flag that's off by default, and still changing: Pumpkin-MC/Pumpkin#4609 (merged 2026-11-26) redesigned `event` as a resource instead of a variant. A platform written now would be rewritten with it.
- **pumpkin-api-kt**, Pumpkin's Kotlin/Wasm SDK: v0.1.2 is the newest, and Pumpkin-MC/pumpkin-api-kt#7 (WASI calls from Kotlin fail inside plugin callbacks) is open with no reply. A plugin that can't read its files or the clock inside an event can't run our `common` code there.
- **YAML on `wasmWasi`.** kaml is archived and unmaintained (its last release 0.104.0, 2025-11), so a `wasmWasi` kaml will never come from upstream. The core's parser on the JVM, snakeyaml-engine-kmp, has no `wasmWasi` build either (krzema12/snakeyaml-engine-kmp#523, open). So for Pumpkin we'd own one: a `wasmWasi` build of our own (M0's `sandbox/m0/wasm/scripts/kaml-wasi.sh` proved one builds), or a small YAML reader of our own in the core. Which one is M17's first call.
- **Vine** exists (github.com/Pumpkin-MC/Vine), Pumpkin's proxy, with a WIT plugin ABI of its own, `vine:plugin@0.1.0`, separate from Pumpkin's, and only a Rust SDK. `platform-vine` needs a Kotlin binding we'd write, or an SDK from upstream.

Nothing is written for M17 yet: no `core/platform-pumpkin`, `core/platform-vine`, or a plugin's `pumpkin/` or `vine/`. The plugins' manifests list Pumpkin as `planned`, which the site's platform tables show. Check again when Pumpkin turns v0.2 on by default.
