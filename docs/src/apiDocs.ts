// The API reference: Dokka's HTML for each rewritten plugin's latest API, and where the site
// serves it. `pnpm api` (scripts/api.ts) has Gradle write it into docs/dokka/<plugin>/, and the
// build (scripts/postbuild.ts) copies it into place.
//
// It follows the plugin's pages (src/plugins.ts): a released plugin's reference is /api/<id>/,
// replacing the page src/routes/api/$plugin.tsx renders there; an unreleased one's is built at
// /api/<id>/next/, hidden (noindex, out of the sitemap and search, linked only from its hidden
// /<id>/next/developer-api/ page), so deleting "unreleased" from versions.json switches it in too.
import fs from "node:fs";
import path from "node:path";
import { isUnreleased } from "./plugins.ts";
import versions from "./data/versions.json" with { type: "json" };

/** The repository, above docs/. */
export const REPO = path.resolve(import.meta.dirname, "../..");
/** Where `pnpm api` puts each plugin's Dokka HTML, and the build reads it: docs/dokka/<plugin>/. */
export const DOKKA = path.resolve(import.meta.dirname, "../dokka");

export interface ApiDocs {
  id: string;
  /** Where it's served: "/api/xbans/", or "/api/xbans/next/" until the plugin is released. */
  url: string;
  /** Unreleased: noindex, out of the sitemap, linked only from the plugin's hidden pages. */
  hidden: boolean;
  /** The Gradle task that writes it (xena.release-api), and the folder it writes. */
  task: string;
  output: string;
}

/**
 * Every plugin with a reference: each rewritten plugin on the site whose release project
 * applies xena.release-api (it has <id>/api/ and <id>/common/; build-logic's xena.release).
 */
export function apiDocsPlugins(): ApiDocs[] {
  return versions.plugins
    .filter((v) => !("hidden" in v && v.hidden))
    .map((v) => v.id)
    .filter((id) => ["api/build.gradle.kts", "common/build.gradle.kts", "bukkit/build.gradle.kts"].every((f) => fs.existsSync(path.join(REPO, id, f))))
    .map((id) => ({
      id,
      url: isUnreleased(id) ? `/api/${id}/next/` : `/api/${id}/`,
      hidden: isUnreleased(id),
      task: `:${id}:bukkit:releaseApiDocs`,
      output: path.join(REPO, id, "bukkit/build/dokka/api"),
    }));
}
