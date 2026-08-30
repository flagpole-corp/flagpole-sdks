# Flagpole SDKs

Feature-flag SDKs for the [Flagpole](https://useflagpole.dev) platform, developed
together in one Nx-managed monorepo.

## Packages

| Package | Description |
| --- | --- |
| [`@flagpole/node`](packages/server/node) | Node.js — client, in-memory cache, Express middleware, decorators |
| [`flagpole-sdk`](packages/server/python) (Python) | Python — sync client, background-thread realtime, Flask / FastAPI / Django helpers |
| [`flagpole`](packages/server/go) (Go) | Go — polling client (no WebSocket), `net/http` middleware, zero-dependency core |
| [`dev.useflagpole:flagpole-java`](packages/server/java) (Java) | Java — polling client (no WebSocket), Servlet filter + Spring Boot `@RequireFeatureFlag`; JDK `HttpClient` core |
| [`Flagpole` / `Flagpole.AspNetCore`](packages/server/dotnet) (.NET) | .NET — polling client (no WebSocket), zero-dependency core + ASP.NET Core DI / `[RequireFeatureFlag]` |
| [`flagpole/sdk`](packages/server/php) (PHP) | PHP — cache-backed client (no WebSocket), zero-dependency core + Laravel facade / `@feature` / `feature:` middleware |
| [`@flagpole/react`](packages/client/react) | React — `useFeatureFlag` / `useFeatureFlags` hooks, context, `withFeatureFlag` HOC |
| [`@flagpole/react-native`](packages/client/react-native) | React Native — the React API plus app-state-aware WebSocket handling |
| [`@flagpole/vue`](packages/client/vue) | Vue 3 — composables, `v-feature-flag` directive, plugin |
| [`@flagpole/angular`](packages/client/angular) | Angular — service, structural directive, pipe, route guard |
| [`flagpole`](packages/client/flutter) (Dart) | Flutter — `FlagpoleScope`, `FeatureFlagBuilder` / `FeatureGate` widgets, `context.isFeatureEnabled` |
| [`Flagpole`](packages/client/swift) (Swift) | Swift — polling client (no WebSocket), `ObservableObject` for SwiftUI, `FeatureGate` view; iOS / macOS / tvOS / watchOS / visionOS |
| [`dev.useflagpole:flagpole`](packages/client/kotlin) (Kotlin) | Kotlin — polling client (no WebSocket), coroutines + `StateFlow`, `featureFlagFlow` for Compose; JVM & Android |

**Full usage documentation:** <https://docs.useflagpole.dev>

> `packages/client/{flutter,swift,kotlin}` and
> `packages/server/{python,go,java,dotnet,php}` are not JavaScript. They live here
> for discoverability but have their own toolchains and publish to
> pub.dev / SwiftPM / Maven Central / NuGet / Packagist / PyPI / a Go module
> path — Nx, npm, and `nx release` do not manage them. Each has a dedicated CI job.

Each package's own README covers install + a quick start; the docs site has the
long-form guides.

---

## Contributing

### Prerequisites

- Node.js >= 20
- npm >= 8

### Setup

```bash
npm install
npx nx run-many -t build
```

### Everyday commands

| Command | What it does |
| --- | --- |
| `npx nx run-many -t build lint test --exclude=flutter,python,go,swift,kotlin,java,dotnet,php` | build, lint and test every JS package |
| `npx nx run <project>:build` | one package — `node`, `react`, `react-native`, `vue`, `angular` |
| `npx nx affected -t lint test build` | only the projects touched since `main` |
| `npx nx graph` | interactive project graph |

The `flutter`, `swift`, `kotlin`, `java`, `dotnet`, `php`, `python` and `go`
packages need their own toolchains:

```bash
cd packages/client/flutter && flutter pub get && flutter analyze && flutter test
cd packages/client/swift   && swift build && swift test
cd packages/client/kotlin  && gradle assemble && gradle test && gradle ktlintCheck
cd packages/server/java    && gradle assemble && gradle test && gradle spotlessCheck
cd packages/server/dotnet  && dotnet build && dotnet test && dotnet format --verify-no-changes
cd packages/server/php     && composer install && vendor/bin/phpunit && vendor/bin/phpstan analyse
cd packages/server/python  && pip install -e ".[dev]" && ruff check . && mypy && pytest
cd packages/server/go      && gofmt -l . && go vet ./... && go test ./...
```

There are `npm run` aliases for the common ones (`build`, `test`, `lint`,
`build:affected`, …) — see `package.json`.

### Build tooling

Nx orchestrates everything (caching, `affected`, `run-many`); each package keeps
the build that suits its framework:

| Package | `build` | Output |
| --- | --- | --- |
| `node`, `react`, `react-native` | `@nx/js:tsc` + `tools/scripts/finalize-package-json.mjs` | `dist/packages/<path>` |
| `vue` | Vite (library mode) | `packages/client/vue/dist` |
| `angular` | ng-packagr | `packages/client/angular/dist` |
| `flutter` | `flutter` / `dart` — thin `nx:run-commands` wrapper, own CI job | published to pub.dev |
| `swift` | `swift build` / `swift test` — thin `nx:run-commands` wrapper, own CI job (macOS) | consumed by SwiftPM (git tag) |
| `kotlin` | Gradle (`kotlin("jvm")`) / `ktlint` — thin `nx:run-commands` wrapper, own CI job | published to Maven Central as `dev.useflagpole:flagpole` |
| `java` | Gradle (`java-library`) / `spotless` — thin `nx:run-commands` wrapper, own CI job | published to Maven Central as `dev.useflagpole:flagpole-java` |
| `dotnet` | `dotnet` CLI / `dotnet format` — thin `nx:run-commands` wrapper, own CI job | published to NuGet as `Flagpole` + `Flagpole.AspNetCore` |
| `php` | Composer / `phpunit` / `phpstan` / `php-cs-fixer` — thin `nx:run-commands` wrapper, own CI job | published to Packagist as `flagpole/sdk` |
| `python` | `hatchling` / `ruff` / `mypy` / `pytest` — thin `nx:run-commands` wrapper, own CI job | published to PyPI as `flagpole-sdk` |
| `go` | `go` / `gofmt` / `go vet` — thin `nx:run-commands` wrapper, own CI job | consumed by `go get` (git tag) |

`finalize-package-json.mjs` rewrites `main` / `module` / `types` / `exports` in
the built `package.json` to match the actual (flattened) output — `@nx/js:tsc`
derives them from the source layout and gets them wrong.

### Adding a package

1. Create `packages/<scope>/<name>/src/` with the source.
2. Add `package.json`, `project.json`, `tsconfig*.json` and `.eslintrc.json`
   (copy the closest existing sibling and adjust paths).
3. Add the `@flagpole/<name>` entry to `paths` in `tsconfig.base.json`.
4. Add `<name>` to `release.projects` in `nx.json`.

---

## Releasing

Releases run through [`nx release`](https://nx.dev/features/manage-releases).
Packages are versioned **independently**; the current version is read from the
npm registry, and tags follow `{projectName}@{version}`.

```bash
npm run release:dry-run          # preview version bumps, changelogs, publish plan
npm run release                  # version + changelog + publish (interactive)
```

Or run the phases individually:

```bash
npx nx release version <patch | minor | major | x.y.z>
npx nx release changelog <version>
npx nx release publish           # requires npm auth / the NPM_TOKEN secret
```

`nx release version` runs `build`, `test` and `lint` for every package first,
writes the new version into each `packages/*/package.json`, and updates the lock
file.

### CI

- **`.github/workflows/ci.yml`** — `lint · build · test` on every PR and every
  push to `main`.
- **`.github/workflows/release.yml`** — manual (`workflow_dispatch`) release,
  dry-run by default. Needs an `NPM_TOKEN` repository secret to publish.

---

## License

See each package — `@flagpole/node`, `@flagpole/vue` and `@flagpole/angular` are
MIT; `@flagpole/react` and `@flagpole/react-native` are ISC.
