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
| `demo-data` | The made-up history, in the debug and smoke builds only |
| `smoke-test` | The walk through the smoke build, which is the shrunk app on the demo data |

`logic`, `data` and `demo-data` are Kotlin Multiplatform modules for Android and the JVM.

## Before a pull request

Run this from the repository root:

```sh
./gradlew affectedCheck
```

It compiles every module except `smoke-test`, runs the tests your change can reach and runs detekt on the Kotlin files you
changed. It compares your branch with the default branch of the remote `origin`.
[Some changes](https://github.com/dev-marzahn/conventions/blob/main/docs/quality.md#what-it-cant-see) can break a test
it doesn't run. To run what the pull request's check runs:

```sh
./gradlew fastCheck
```

Neither command compiles the walk or the smoke build's own code. After a change to `smoke-test` or
`androidApp/src/smoke`, run:

```sh
./gradlew :smoke-test:compileSmokeSources :androidApp:compileSmokeSources
```

Use made-up names, amounts and references in code, tests, docs, screenshots and pull requests. Never copy anything from a
real bank account.

## What a pull request is checked for

| Check | Fails on |
| --- | --- |
| `check / Run fastCheck` | A compiler error or warning, a failed test your change can reach ([any failed test](https://github.com/dev-marzahn/conventions/blob/main/docs/workflows.md#flaky-tests) in a pull request from a fork), a detekt finding or [copied code](https://github.com/dev-marzahn/conventions/blob/main/docs/quality.md#copy-paste-check) |
| `pr-size / Count changed lines` | More than 1,500 changed lines |
| `release / Build the release variant` | An error in the shrunk release build, an Android Lint warning or error, or a detekt finding in `smoke-test` or in code that the debug build leaves out |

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

Use `feat` for something the user gets, `fix` for a bug and `perf` for something that got faster. For other changes, use a
type such as `build`, `ci`, `docs`, `refactor` or `test`, with a scope only if the change is in one area.

GitHub squashes a pull request into one commit on `main`. The title becomes the commit's subject and the description its
body, so write the description for someone who reads the history: what changes, and why.

The release notes list the `feat`, `fix` and `perf` commits by their titles, except those with the scope `build`, `ci`,
`cli`, `demo-data`, `docs`, `smoke` or `test`. They list every breaking change, whatever its type and scope.

Mark a breaking change with `!` before the colon of the title. Say what the user has to do in a footer of the description,
below the text and a blank line:

```text
BREAKING CHANGE: connect the bank again in Settings
```

The release notes print everything from there to the description's next `##` heading or next footer. Any line that starts
with one word and a colon, such as `Co-authored-by:` or `Note:`, counts as a footer.

## Canaries, nightlies and releases

Each is the release build, signed with the same key and published on the
[releases page](https://github.com/dev-marzahn/money_cat/releases):

| Build | Made | Checked before it is published |
| --- | --- | --- |
| Canary | After a merge to `main`. Pull requests that merge while a canary is being made share the next one. | The walk |
| Nightly | Every night, unless a nightly already passed on the same commit | Every test, the copy-paste check, detekt and Android Lint in every module, and the walk followed by random events |
| Release | When the owner promotes a nightly | No test runs again: a nightly must have passed on the commit, and the owner reviews the release |

Building any of the three also runs Android Lint on the app. If Lint finds a warning or an error, or the build fails,
nothing is published. The conventions list
[what each channel checks](https://github.com/dev-marzahn/conventions/blob/main/docs/workflows.md#what-each-channel-checks).

**The walk** opens the smoke build on an emulator and uses it as a user would, on the demo data and without sending a
request. If a check fails, or the app crashes or stops responding, nothing is published and the last canary or nightly
stays. The conventions say
[what to do then](https://github.com/dev-marzahn/conventions/blob/main/docs/workflows.md#when-the-smoke-job-fails), and
[when a green run publishes nothing](https://github.com/dev-marzahn/conventions/blob/main/docs/workflows.md#canary-and-nightly).

**To promote a nightly**, the owner runs the workflow **Promote a nightly** with a version and the nightly's commit.
Without a commit it takes the current nightly, which may be newer than the one that was tried out. The workflow builds
the app again from the nightly's commit with the release's version, and waits for the owner's review before it tags the
commit and publishes the release. The conventions have
[the steps and the rules for the version](https://github.com/dev-marzahn/conventions/blob/main/docs/workflows.md#promoting-a-nightly).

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
- **The app's version** is the Gradle property `conventionsVersion`. `versionName` and `versionCode`
  [follow from it](https://github.com/dev-marzahn/conventions/blob/main/docs/plugins.md#the-apps-version).
  `gradle.properties` sets it for the builds you make yourself. A release gets the version it is promoted with, and a
  canary or nightly
  [one worked out from the last release](https://github.com/dev-marzahn/conventions/blob/main/docs/workflows.md#prerelease-version-and-publication).

Renovate opens the pull requests that update both catalogs' versions, the workflows and the Gradle wrapper. A nightly
check fails once a newer conventions release has been out for
[more than 7 days](https://github.com/dev-marzahn/conventions/blob/main/docs/keeping-up.md#the-drift-check).
