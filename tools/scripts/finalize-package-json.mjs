/**
 * Post-build fixup for @nx/js:tsc output.
 *
 * `@nx/js:tsc` derives the generated package.json `main` / `types` from the
 * location of the source entry file relative to the project root (always
 * `./src/...`), even when `rootDir` flattens the actual emit to the package
 * root. It also leaves any pre-existing `types` field untouched. This script
 * rewrites those fields to match the real (flat) build output and adds a
 * conditional `exports` map.
 *
 * Usage: node tools/scripts/finalize-package-json.mjs <outputPath> [entry]
 *   <outputPath>  built package dir, e.g. dist/packages/client/react
 *   [entry]       entry basename without extension (default: "index")
 */
import { readFileSync, writeFileSync, existsSync } from 'node:fs';
import { join } from 'node:path';

const [outputPath, entry = 'index'] = process.argv.slice(2);

if (!outputPath) {
  console.error('finalize-package-json: missing <outputPath> argument');
  process.exit(1);
}

const pkgPath = join(outputPath, 'package.json');
if (!existsSync(pkgPath)) {
  console.error(`finalize-package-json: no package.json at ${pkgPath}`);
  process.exit(1);
}

const pkg = JSON.parse(readFileSync(pkgPath, 'utf8'));

const main = `./${entry}.js`;
const types = `./${entry}.d.ts`;
const hasTypes = existsSync(join(outputPath, `${entry}.d.ts`));

pkg.main = main;
if (hasTypes) pkg.types = types;
if (pkg['react-native'] !== undefined) pkg['react-native'] = main;

// The package is published from this built directory, so ship everything in it.
// A source `files` allowlist (e.g. ["dist/**/*"]) would exclude the actual output.
delete pkg.files;

pkg.exports = {
  './package.json': './package.json',
  '.': {
    ...(hasTypes ? { types } : {}),
    default: main,
  },
};

writeFileSync(pkgPath, JSON.stringify(pkg, null, 2) + '\n');
console.log(
  `finalize-package-json: ${pkg.name} -> main=${main}${hasTypes ? `, types=${types}` : ''}`
);
