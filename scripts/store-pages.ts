// A plugin's store page at its release. <plugin>/modrinth.md is its Modrinth body and Hangar
// main page, and the Store pages workflow (.github/workflows/modrinth.yml) publishes it whenever
// it changes on main. So the page for a major that isn't out yet waits in a file nothing
// publishes, and the release pull request (scripts/release.ts --together) moves it over
// modrinth.md:
//
//   <plugin>/modrinth.next.md    a released plugin's page for its next major
//   <plugin>/modrinth.draft.md   a new plugin's first page; it has no modrinth.md yet
//
// Only node: built-ins, like release.ts. Tested by store-pages.test.ts (node --test scripts/*.test.ts).

export const PAGE = "modrinth.md";
export const NEXT = "modrinth.next.md";
export const DRAFT = "modrinth.draft.md";

/** What the release does with [id]'s store pages: the file to move over modrinth.md, or why it can't. */
export function storePageSwitch(id: string, exists: (file: string) => boolean): { move?: [string, string]; problems: string[] } {
  const has = (file: string) => exists(`${id}/${file}`);
  if (has(DRAFT) && has(NEXT)) return { problems: [`${id} has both ${DRAFT} and ${NEXT}; a new plugin's page is ${DRAFT} alone`] };
  if (has(DRAFT)) {
    if (has(PAGE)) return { problems: [`${id} has both ${DRAFT} and ${PAGE}; a released plugin's next page is ${NEXT}`] };
    return { move: [`${id}/${DRAFT}`, `${id}/${PAGE}`], problems: [] };
  }
  if (has(NEXT)) {
    if (!has(PAGE)) return { problems: [`${id} has ${NEXT} but no ${PAGE}; a new plugin's page is ${DRAFT}`] };
    return { move: [`${id}/${NEXT}`, `${id}/${PAGE}`], problems: [] };
  }
  // Releasing with only the last major's page would leave its words on the stores.
  if (has(PAGE)) return { problems: [`${id}/${PAGE} describes the last release: write the new major's page as ${id}/${NEXT}`] };
  return { problems: [] };
}
