// pnpm api: Dokka's HTML for every rewritten plugin's API (src/apiDocs.ts), written by Gradle
// (each release project's releaseApiDocs, from the relocated sources the javadoc jars use) and
// copied into docs/dokka/<plugin>/, where `pnpm build` picks it up. Needs a JDK, as the root's
// Gradle build does. The Docs workflow runs it only when what the reference is made from
// changed (.github/workflows/docs.yml, the api job).
import { execFileSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import { DOKKA, REPO, apiDocsPlugins } from "../src/apiDocs.ts";

const plugins = apiDocsPlugins();
const gradlew = path.join(REPO, process.platform === "win32" ? "gradlew.bat" : "gradlew");
console.log(`api: ${plugins.length} plugins: ${plugins.map((p) => p.id).join(", ")}`);
execFileSync(gradlew, ["--quiet", ...plugins.map((p) => p.task)], { cwd: REPO, stdio: ["ignore", "ignore", "inherit"] });

fs.rmSync(DOKKA, { recursive: true, force: true });
let files = 0;
let bytes = 0;
for (const p of plugins) {
  if (!fs.existsSync(path.join(p.output, "index.html"))) throw new Error(`api: ${p.task} wrote no ${path.relative(REPO, p.output)}/index.html`);
  const to = path.join(DOKKA, p.id);
  fs.cpSync(p.output, to, { recursive: true });
  for (const f of fs.readdirSync(to, { recursive: true, encoding: "utf8" })) {
    const stat = fs.statSync(path.join(to, f));
    if (stat.isFile()) (files++, (bytes += stat.size));
  }
}
console.log(`api: ${files} files, ${(bytes / 1024 / 1024).toFixed(1)} MB in docs/dokka/`);
