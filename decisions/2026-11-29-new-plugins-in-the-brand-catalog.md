# xVanish, xMarket and xLimits in the brand catalog, kept off the lists until they ship (2026-11-29)

The ROADMAP's Brand section has a new plugin get its brand first: `pnpm new-plugin` in
xena-studios/brand, `released: false`. For xVanish, xMarket and xLimits that hadn't happened
([2026-11-27-xvanish-1.md](2026-11-27-xvanish-1.md) noted it). xena-studios/brand#34 adds them:
a ghost, a market stall and a gauge, accents `#FFBBFF`, `#AA8800` and `#0099BB`, and each one's
headline, summary and blurb. `pnpm brand:sync` and `pnpm catalog` bring them here.

They're the first `released: false` plugins in the catalog. `pnpm catalog` listed every catalog
plugin, linking `/<id>/`, but a new plugin has nothing at `/<id>/` before its first release: its
pages are built hidden at `/<id>/next/` (src/plugins.ts). So the site's build failed on the dead
links, and the plugins would have shown before their release.

- **Off the lists:** `pnpm catalog` writes a plugin that isn't out yet under `hidden` in
  src/data/plugins.json, not `plugins`. So the site's sidebar, header, footer, home page and horizon
  leave it out, as before. The README's table and its "All N need Paper" line, the issue forms and
  their labels do too, and so does a badge row: the brand's badges reach jsDelivr only with a brand
  release, and the plugin's README gets its row at its own release.
- **Its own pages wear it:** src/lib/page.ts reads `hidden` too, so `/<id>/next/` has the
  plugin's icon, name, tagline and accent (public/accents/<id>.css is written for every catalog
  plugin).
- **Still written for it:** the pull-request label (.github/labeler.yml) and the docs changelog
  from its CHANGELOG.md.
- **At the release**, the brand marks it released, a brand release puts its badges on jsDelivr,
  and `pnpm brand:sync` and `pnpm catalog` move it into the lists. Its README then needs
  `badges:start` and `badges:end` markers.
