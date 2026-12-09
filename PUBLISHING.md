# Publishing checklist: non-JS SDKs

One SDK at a time, in this order. **You** = Vitor (accounts, secrets, DNS). **Claude** = workflow PRs and checks.
Every first release is **0.1.0**, to match the JS SDKs.

Legend: `[x]` done, `[ ]` to do.

## 1. Python → PyPI (`flagpole-sdk`)

- [x] You: PyPI account (use flagpole.cloud@gmail.com, like npm), 2FA on
- [x] You: pending trusted publisher on PyPI (no token needed)
- [x] You: GitHub environment `pypi` in flagpole-sdks
- [x] Claude: `release-python.yml` workflow + version 0.1.0 (PR #20)
- [x] Claude: dry run (build only), then publish (tag `python@0.1.0`)
- [x] Verified: 0.1.0 on pypi.org (wheel + sdist), 2026-12-08

## 2. .NET → NuGet (`Flagpole`, `Flagpole.AspNetCore`)

- [x] You: nuget.org account (sign in with a Microsoft account), 2FA on
- [x] You: trusted publishing policy on nuget.org + GitHub environment `nuget` + secret `NUGET_USER` (or, without trusted publishing: API key as secret `NUGET_API_KEY`)
- [x] Claude: `release-dotnet.yml` workflow + version 0.1.0 (PR #21)
- [x] Claude: dry run (pack only), then publish (tag `dotnet@0.1.0`; dry run caught missing package metadata, fixed in #22)
- [x] Verified: both packages on nuget.org at 0.1.0, 2026-12-08

## 3. Java → Maven Central (`dev.useflagpole:flagpole-java`)

- [x] You: Sonatype Central Portal account
- [x] You: verify namespace `dev.useflagpole` (DNS TXT record on useflagpole.dev)
- [x] You: GPG signing key (5F05069F8025B81AAA0BBC3DB44E0DC1B3B4849B, expires 2029-12-07)
- [x] You: public key on keyserver.ubuntu.com
- [x] You: Central Portal user token + GPG key as secrets `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD`, `SIGNING_KEY` (no passphrase, so no `SIGNING_PASSWORD`) in a GitHub environment `maven-central`
- [x] Claude: Gradle publishing/signing config + `release-java.yml` + version 0.1.0 (PR #23)
- [x] Claude: dry run (signs + stages locally), then publish (tag `java@0.1.0`)
- [x] Verified: `dev.useflagpole:flagpole-java:0.1.0` on Maven Central, 2026-12-09

## 4. Kotlin → Maven Central (`dev.useflagpole:flagpole`)

- [x] Reuses the Java account, namespace, key and secrets (nothing new for you)
- [x] Claude: Gradle publishing/signing config + `release-kotlin.yml` + version 0.1.0 (PR #24)
- [x] Claude: dry run, then publish (tag `kotlin@0.1.0`)
- [x] Verified: `dev.useflagpole:flagpole:0.1.0` on Maven Central, 2026-12-09

## 5. Flutter → pub.dev (`flagpole`)

- [x] You: pub.dev sign-in (Google account)
- [ ] Optional, later: verified publisher for useflagpole.dev (DNS), then move the package under it
- [x] You: Flutter installed locally (for the first publish)
- [x] You: first publish by hand (`flutter pub publish` in packages/client/flutter, on main): pub.dev only allows automated publishing for an existing package
- [x] You: enable automated publishing on the package admin page (repo `flagpole-corp/flagpole-sdks`, tag pattern `flutter-v{{version}}`, environment `pub.dev`) + GitHub environment `pub.dev`
- [x] Claude: `release-flutter.yml` (tag-triggered, as pub.dev requires) + version 0.1.0 + CI publish dry run (PR #25)
- [x] Claude: tag `flutter-v0.1.0` after the first publish (release run passed, upload skipped as expected)
- [x] Verified: `flagpole 0.1.0` on pub.dev, 2026-12-09

## Shared blocker for PHP, Go and Swift: a public repository

All three install straight from a git repository, and flagpole-sdks was private.

- [x] Decide: make flagpole-sdks public (no extra repos). Audited first: no secrets in files or history; licenses unified to MIT (PR #26)
- [x] Claude: root `composer.json` + root `Package.swift` + `.gitattributes` export-ignore, CI checks, `release-php-swift.yml`
- [ ] You: make flagpole-sdks public (Settings → General → Change visibility)
- [ ] You: Settings → Actions → General → require approval for fork PR workflows from all outside collaborators

PHP and Swift share one plain tag (`v0.1.0`), so they always release together with the same version.

## 6. PHP → Packagist (`flagpole/sdk`)

- [ ] You: Packagist account (flagpole.cloud@gmail.com, like npm/PyPI), GitHub connected so the update hook is automatic
- [ ] You: submit https://github.com/flagpole-corp/flagpole-sdks
- [ ] Claude: run `release-php-swift.yml` (dry run, then real) to push tag `v0.1.0`
- [ ] Verified: `composer require flagpole/sdk:^0.1` works

## 7. Go → proxy.golang.org

- [ ] Nothing to create: Go installs from the public repo
- [ ] Claude: tag `packages/server/go/v0.1.0` (or `v0.1.0` in a mirror) and warm the proxy
- [ ] Verified: `go get github.com/flagpole-corp/…@v0.1.0` works

## 8. Swift → Swift Package Manager

- [ ] Nothing to create: SPM installs from the public repo through the root `Package.swift`
- [ ] Claude: same `v0.1.0` tag as PHP (`release-php-swift.yml`); optional Swift Package Index listing
- [ ] Verified: a sample app resolves `from: "0.1.0"`
