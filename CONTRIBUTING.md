# Contributing

Read the [contributor rules](AGENTS.md) before you change code. For a change to a screen, read the
[design system](docs/design-system.md) too.

## Setting up

1. Set up the [prerequisites](README.md#prerequisites).
2. Start an emulator or connect a phone.
3. From the repository root, build and install the debug app:

   ```sh
   ./gradlew :androidApp:installDebug
   ```

4. Open Money Cat, tap **Settings** at the top of the Forecast, scroll to **Developer** and tap **Load demo data**.

The demo data is 14 months of made-up history, and you need no keys for it. You can load it only while no bank account is
connected, and only in a debug build.

## Modules

| Module | Holds |
| --- | --- |
| `logic` | The forecast, contract detection, matching and working days |
| `data` | The Room database, the GoCardless and Jev clients, the sync and the repositories |
| `androidApp` | The screens, the background work and the notifications |
| `cli` | [Commands](README.md#the-cli) that run `logic` and `data` on a computer |

`logic` and `data` are Kotlin Multiplatform modules for Android and the JVM.

## Before a pull request

Run this from the repository root:

```sh
./gradlew affectedCheck
```

It compiles every module, runs the tests your change can reach and runs detekt on the Kotlin files you changed. It
compares your branch with the default branch of the remote `origin`.
[Some changes](https://github.com/dev-marzahn/conventions/blob/main/docs/quality.md#what-it-cant-see) can break a test
it doesn't run. To run what the pull request's check runs:

```sh
./gradlew fastCheck
```

Use made-up names, amounts and references in code, tests, docs, screenshots and pull requests. Never copy anything from a
real bank account.

## What a pull request is checked for

| Check | Fails on |
| --- | --- |
| `check / Run fastCheck` | A compiler error or warning, a failed test your change can reach ([any failed test](https://github.com/dev-marzahn/conventions/blob/main/docs/workflows.md#flaky-tests) in a pull request from a fork), a detekt finding or [copied code](https://github.com/dev-marzahn/conventions/blob/main/docs/quality.md#copy-paste-check) |
| `pr-size / Count changed lines` | More than 1,500 changed lines |
| `release / Build the release variant` | An error in the shrunk release build, an Android Lint warning or error, or a detekt finding in code that only the release and `phone` builds compile |

The size check adds up added and deleted lines. It leaves out tests, generated files and lockfiles. Split a larger change
into several pull requests. Only a mechanical change, such as a rename, can go over the limit: give it the `oversize`
label and say why in the description.

The checks are [shared workflows](https://github.com/dev-marzahn/conventions/blob/main/docs/workflows.md), called from
`.github/workflows/`.

## Commit messages and pull request titles

Write both as [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/), with the area of the app as the
scope:

```text
feat(forecast): show planned payments in the chart
fix(contracts): keep an edited amount after a sync
```

Use `feat` for something the user gets and `fix` for a bug. For other changes, use a type such as `build`, `ci`, `docs`,
`refactor` or `test`, with a scope only if the change is in one area.

GitHub squashes a pull request into one commit on `main`. The title becomes the commit's subject and the description its
body, so write the description for someone who reads the history: what changes, and why.

## Versions

- **Shared versions**, such as those of Kotlin, Ktor and Compose, come from the
  [conventions](https://github.com/dev-marzahn/conventions/blob/main/docs/catalog.md) catalog, `conventions` in the build
  scripts. The conventions' own version is in `settings.gradle.kts` and in each file in `.github/workflows/`, and is the
  same everywhere.
- **A library the catalog lacks that must follow a shared version**, such as another Ktor artifact, goes in the
  `conventions` block in `settings.gradle.kts`, with `versionRef`. The conventions
  [show how](https://github.com/dev-marzahn/conventions/blob/main/docs/catalog.md#adding-the-apps-own-entries).
- **Any other library or plugin the catalog lacks** goes in the app's own catalog, `gradle/libs.versions.toml`, `libs` in
  the build scripts.
- **The plugin that downloads JDKs** has its version in the `plugins` block in `settings.gradle.kts`.
- **The app's version** is `conventionsVersion` in `gradle.properties`. `versionName` and `versionCode`
  [follow from it](https://github.com/dev-marzahn/conventions/blob/main/docs/plugins.md#the-apps-version).

Renovate opens the pull requests that update both catalogs' versions, the workflows and the Gradle wrapper. A nightly
check fails once a newer conventions release has been out for
[more than 7 days](https://github.com/dev-marzahn/conventions/blob/main/docs/keeping-up.md#the-drift-check).
