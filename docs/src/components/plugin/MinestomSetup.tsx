// <MinestomSetup plugin /> never renders: src/mdx/starlight.ts replaces it, as the page compiles,
// with the code blocks a Minestom server's build and program need for the plugin's library
// (src/lib/component-data.ts, minestomSetup). This is here so the page's import resolves.
export default function MinestomSetup({ plugin }: { plugin: string }) {
  throw new Error(`MinestomSetup: ${plugin}'s element should have been replaced as the page compiled (src/mdx/starlight.ts)`);
}
