#!/usr/bin/env bash
# Checks what Packagist will serve for flagpole/sdk:
#  1. the root composer.json still matches packages/server/php/composer.json
#     (same metadata and dependencies, autoload path prefixed), and
#  2. the zip of HEAD that Composer downloads (built by `git archive`, so
#     .gitattributes export-ignore applies) installs and autoloads.
# Run from the repository root. Needs php, composer and git.
set -euo pipefail

php -r '
$pkg  = json_decode(file_get_contents("packages/server/php/composer.json"), true, flags: JSON_THROW_ON_ERROR);
$root = json_decode(file_get_contents("composer.json"), true, flags: JSON_THROW_ON_ERROR);
$prefix = "packages/server/php/";
$fail = false;
foreach (["name", "description", "type", "keywords", "license", "homepage", "support", "require", "suggest", "extra"] as $k) {
    if (($pkg[$k] ?? null) !== ($root[$k] ?? null)) { fwrite(STDERR, "::error::root composer.json \"$k\" differs from packages/server/php/composer.json\n"); $fail = true; }
}
$want = array_map(fn ($p) => $prefix . $p, $pkg["autoload"]["psr-4"]);
if ($want !== ($root["autoload"]["psr-4"] ?? null)) { fwrite(STDERR, "::error::root composer.json autoload should be " . json_encode($want) . "\n"); $fail = true; }
exit($fail ? 1 : 0);
'
composer validate --strict composer.json

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
git archive --format=zip -o "$work/dist.zip" HEAD
mkdir "$work/pkg" "$work/app"
(cd "$work/pkg" && unzip -q ../dist.zip)
echo "Files in the Composer zip:"
(cd "$work/pkg" && find . -type f | sort)
for unwanted in packages/client packages/server/node packages/server/php/tests .github; do
  if [ -e "$work/pkg/$unwanted" ]; then echo "::error::$unwanted is in the Composer zip"; exit 1; fi
done

cd "$work/app"
cat > composer.json <<JSON
{
    "repositories": [{ "type": "path", "url": "../pkg", "options": { "symlink": false, "versions": { "flagpole/sdk": "0.0.0-ci" } } }],
    "require": { "flagpole/sdk": "0.0.0-ci" }
}
JSON
composer install --no-interaction --no-progress
php -r '
require "vendor/autoload.php";
foreach ([Flagpole\FlagpoleClient::class, Flagpole\FlagpoleConfig::class] as $c) {
    if (!class_exists($c)) { fwrite(STDERR, "::error::$c does not autoload from the Composer zip\n"); exit(1); }
}
// The Laravel provider loads its config relative to src/; it needs illuminate, so only check the file ships.
if (!is_file("vendor/flagpole/sdk/packages/server/php/config/flagpole.php")) {
    fwrite(STDERR, "::error::config/flagpole.php is missing from the Composer zip\n"); exit(1);
}
echo "flagpole/sdk installs and autoloads from the Composer zip\n";
'
