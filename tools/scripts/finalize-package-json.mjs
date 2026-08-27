/**
 * Post-build fixup for the generated/published package.json of a built SDK.
 *
 * Two build pipelines feed this:
 *  - `@nx/js:tsc` writes a package.json but derives `main` / `types` from the
 *    source layout (always `./src/...`) even when `rootDir` flattens the emit,
 *    and never overwrites a pre-existing `types`.
 *  - `vite build` (library mode) emits no package.json at all.
 *
 * This script normalises `main`, `module`, `types`, `exports`, strips the
 * `files` allowlist and any lifecycle `scripts` (a stray `prepublishOnly`
 * would re-run a bare `tsc` from inside `dist/`), against whatever actually
 * landed in <outputPath>. When the source package.json is not already in
 * <outputPath> (the vite case) pass --copy-from to seed it first.
 *
 * Usage:
 *   node tools/scripts/finalize-package-json.mjs <outputPath> [entry] [--copy-from <dir>]
 *     <outputPath>        built package dir, e.g. dist/packages/client/vue
 *     [entry]             entry basename without extension (default: "index")
 *     --copy-from <dir>   copy <dir>/package.json into <outputPath> first
 */
import { readFileSync, writeFileSync, existsSync, copyFileSync } from 'node:fs';
import { join } from 'node:path';

const argv = process.argv.slice(2);
const copyIdx = argv.indexOf('--copy-from');
const copyFrom = copyIdx !== -1 ? argv[copyIdx + 1] : null;
const positional =
  copyIdx === -1
    ? argv
    : argv.filter((_, i) => i !== copyIdx && i !== copyIdx + 1);
const [outputPath, entry = 'index'] = positional;

if (!outputPath) {
  console.error('finalize-package-json: missing <outputPath> argument');
  process.exit(1);
}

const pkgPath = join(outputPath, 'package.json');

if (copyFrom) {
  copyFileSync(join(copyFrom, 'package.json'), pkgPath);
}

if (!existsSync(pkgPath)) {
  console.error(`finalize-package-json: no package.json at ${pkgPath}`);
  process.exit(1);
}

const pkg = JSON.parse(readFileSync(pkgPath, 'utf8'));
const has = (f) => existsSync(join(outputPath, f));

const cjs = has(`${entry}.js`) ? `./${entry}.js` : null;
const esm = has(`${entry}.mjs`) ? `./${entry}.mjs` : null;
const types = has(`${entry}.d.ts`) ? `./${entry}.d.ts` : null;

if (!cjs && !esm) {
  console.error(
    `finalize-package-json: no ${entry}.js or ${entry}.mjs in ${outputPath}`
  );
  process.exit(1);
}

pkg.main = cjs ?? esm;
if (esm) pkg.module = esm;
else delete pkg.module;
if (types) pkg.types = types;
if (pkg['react-native'] !== undefined) pkg['react-native'] = pkg.main;

// Published from the built directory itself, so ship everything in it.
delete pkg.files;

// Lifecycle scripts must not travel with the published package — a copied-in
// `prepublishOnly` / `prepare` would re-run the source build from inside dist/.
delete pkg.scripts;
delete pkg.devDependencies;

const dot = {};
if (types) dot.types = types;
if (esm) dot.import = esm;
if (cjs) dot.require = cjs;
dot.default = cjs ?? esm;
pkg.exports = { './package.json': './package.json', '.': dot };

writeFileSync(pkgPath, JSON.stringify(pkg, null, 2) + '\n');
console.log(
  `finalize-package-json: ${pkg.name} -> main=${pkg.main}` +
    `${esm ? `, module=${esm}` : ''}${types ? `, types=${types}` : ''}`
);
