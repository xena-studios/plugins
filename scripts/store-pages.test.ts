// node --test scripts/*.test.ts
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { test } from "node:test";
import { DRAFT, NEXT, PAGE, storePageSwitch } from "./store-pages.ts";

const files = (...names: string[]) => (file: string) => names.includes(file);

test("a released plugin's next page moves over its page", () => {
  assert.deepEqual(storePageSwitch("xbans", files(`xbans/${PAGE}`, `xbans/${NEXT}`)), { move: [`xbans/${NEXT}`, `xbans/${PAGE}`], problems: [] });
});

test("a new plugin's draft becomes its page", () => {
  assert.deepEqual(storePageSwitch("xvanish", files(`xvanish/${DRAFT}`)), { move: [`xvanish/${DRAFT}`, `xvanish/${PAGE}`], problems: [] });
});

test("a released plugin without a next page isn't released with its last major's words", () => {
  const { move, problems } = storePageSwitch("xbans", files(`xbans/${PAGE}`));
  assert.equal(move, undefined);
  assert.equal(problems.length, 1);
  assert.match(problems[0]!, /modrinth\.next\.md/);
});

test("mixed files are refused", () => {
  assert.equal(storePageSwitch("x", files(`x/${DRAFT}`, `x/${NEXT}`)).problems.length, 1);
  assert.equal(storePageSwitch("x", files(`x/${DRAFT}`, `x/${PAGE}`)).problems.length, 1);
  assert.equal(storePageSwitch("x", files(`x/${NEXT}`)).problems.length, 1);
});

test("a plugin with no store page has nothing to move", () => {
  assert.deepEqual(storePageSwitch("xsample", files()), { problems: [] });
});

// The repository as it is: every unreleased plugin's release would find its page.
test("every unreleased plugin in versions.json has a page to release", () => {
  const root = path.resolve(import.meta.dirname, "..");
  const versions: { plugins: { id: string; hidden?: boolean; unreleased?: object }[] } =
    JSON.parse(fs.readFileSync(path.join(root, "docs/src/data/versions.json"), "utf8"));
  const exists = (file: string) => fs.existsSync(path.join(root, file));
  for (const { id } of versions.plugins.filter((p) => p.unreleased && !p.hidden)) {
    const { move, problems } = storePageSwitch(id, exists);
    assert.deepEqual(problems, [], id);
    assert.ok(move, `${id} has no ${NEXT} or ${DRAFT}`);
  }
});
