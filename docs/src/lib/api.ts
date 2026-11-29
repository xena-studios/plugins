// The API reference pages (/api/ and /api/<plugin>/), on the server. A released rewritten
// plugin's /api/<plugin>/ is replaced at build by Dokka's HTML for its latest API (src/apiDocs.ts;
// an unreleased one's is built hidden at /api/<plugin>/next/), so these pages say where each API is
// documented meanwhile: the guide, and the last release's javadoc.
import fs from "node:fs";
import path from "node:path";
import catalog from "../data/plugins.json" with { type: "json" };
import { guideOf, isUnreleased } from "../plugins.ts";
import { routeData } from "../routeData.ts";
import { manifestOf } from "./data.ts";

// The repository, above docs/, where the build runs.
const ROOT = path.resolve(process.cwd(), "..");

export function apiInfo(id?: string) {
  const plugins = catalog.plugins
    .filter((p) => p.api)
    .map((p) => {
      const manifest = manifestOf(p.id);
      // A rewritten plugin's API is Kotlin, in <plugin>/api/src/commonMain.
      const kotlin = fs.existsSync(path.join(ROOT, p.id, "api/src/commonMain"));
      return {
        id: p.id,
        name: p.name,
        maven: p.maven ?? null,
        version: p.version,
        released: p.released,
        guide: guideOf(p.id, p.docs),
        rewritten: kotlin,
        unreleasedRewrite: kotlin && isUnreleased(p.id),
        newVersion: manifest?.plugin.version ?? null,
        events: manifest?.events.length ?? 0,
      };
    });
  const url = id ? `/api/${id}/` : "/api/";
  const route = routeData(url, []);
  return { url, tree: route.tree, plugins, plugin: id ? (plugins.find((p) => p.id === id) ?? null) : null };
}
export type ApiInfo = ReturnType<typeof apiInfo>;
