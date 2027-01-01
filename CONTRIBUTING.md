# Contributing

Read the [contributor rules](AGENTS.md) before you change code. For a change to a screen, read the
[design system](docs/design-system.md) too.

## Setting up

1. Set up the [prerequisites](README.md#prerequisites).
2. Start an emulator or connect a phone, and find its serial number with `adb devices`.
3. From the repository root, build, install and open the debug app, with that number in place of `SERIAL`:

   ```sh
   CONVENTIONS_VERSION=100.0.0 ./kotlin run -m androidApp -d SERIAL
   ```

   [The version](#versions) has to be at least that of the `phone` or debug build on the device, or Android refuses the
   update.

4. In Money Cat, tap **Settings** at the top of the Forecast, scroll to **Developer** and tap **Load demo data**.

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

`logic`, `data` and `demo-data` are Kotlin Multiplatform modules for Android and the JVM. Their shared code is in `src` and
its tests in `test`. Code for one platform is in `src@android` or `src@jvm`, and its tests in `test@android` or
`test@jvm`. In `androidApp`, the code of one variant is in `src@debug`, `src@phone`, `src@release` or `src@smoke`.

## Variants of the app

| Variant | Application ID | Signed with | What it is |
| --- | --- | --- | --- |
| `debug` | `dev.marzahn.money_cat.debug` | Your debug key | The app with the demo data, not optimised |
| `phone` | `dev.marzahn.money_cat.debug` | Your debug key | The release code, which Perfetto and simpleperf can profile |
| `release` | `dev.marzahn.money_cat` | [The release key](#building-and-checking) | What canaries, nightlies and releases contain |
| `smoke` | `dev.marzahn.money_cat` | Your debug key | The release code on the demo data, for [the walk](#canaries-nightlies-and-releases) |

Android installs a build over another only if both have the same application ID and key. To install a `smoke` build on a
device with a canary or nightly, you would have to uninstall that first, which deletes its data.

## Building and checking

**Build:** `./kotlin build` builds every module, with the app's debug variant. Build the other variants with a command
each:

```sh
./kotlin build -v phone
./kotlin build -v release
./kotlin build -v smoke
```

Don't pass several variants to one command. It compiles `data` for debug and release at the same time, and both write
Room's schema to the same file in `build/`, so the build can fail with a `JsonDecodingException`.

The APKs are `build/tasks/_androidApp_buildAndroidDebug/androidApp-debug.apk` and the same for `Phone`,
`Release` and `Smoke`.

**Test:** `./kotlin test` runs every test except the walk. To run one class, name its module and platform, `jvm` or
`android`:

```sh
./kotlin test -m logic --platform jvm --include-classes '*WorkingDaysTest'
```

The app's unit tests have no generated `R` class. If a test fails with `NoSuchFieldError`, add the icon to
[`R.java`](androidApp/test/dev/marzahn/money_cat/R.java).

**Check:**

| Command | What it does |
| --- | --- |
| `./kotlin do affected-check` | Compiles every module, with the app's debug variant, and runs the tests your change can reach and detekt on the Kotlin files you changed |
| `./kotlin do fast-check` | Compiles the same and runs every test, detekt and the copy-paste check |
| `./kotlin check --skip tests` | Runs detekt, the copy-paste check and Android Lint |

detekt reads every variant of the app with the libraries of `debug`. A library that only `smoke` uses therefore has to be
under `debug` too in `androidApp/module.yaml`, or detekt reports the code that uses it as `UnresolvedCode`.

The conventions say more about
[detekt](https://github.com/dev-marzahn/conventions/blob/main/docs/toolchain/detekt.md), the
[copy-paste check](https://github.com/dev-marzahn/conventions/blob/main/docs/toolchain/copy-paste.md) and
[which tests run](https://github.com/dev-marzahn/conventions/blob/main/docs/toolchain/test-tiers.md).

**Signing:** the release APK is signed with the key in
[four environment variables](https://github.com/dev-marzahn/conventions/blob/main/docs/toolchain/app-version.md#signing-the-release),
and is unsigned if none of them is set.

## Before a pull request

Run what the pull request's check runs, from the repository root:

```sh
./kotlin do fast-check
```

While you work, `./kotlin do affected-check` is faster. It compares your branch with the default branch of the remote
`origin`. [Some changes](https://github.com/dev-marzahn/conventions/blob/main/docs/quality.md#what-it-cant-see) can break
a test it doesn't run.

No check on a pull request compiles the code of the other variants or runs Android Lint. An error in the release or smoke
build fails the next canary, and a finding from Lint fails the next nightly. No workflow builds `phone`. To see these
errors before you merge, run:

```sh
./kotlin build -v release
./kotlin build -v smoke
./kotlin build -v phone
./kotlin check lint
```

Lint reads the debug variant. To check the release variant, which no workflow does, run
`./kotlin check lint -m androidApp -v release`.

Use made-up names, amounts and references in code, tests, docs, screenshots and pull requests. Never copy anything from a
real bank account.

## What a pull request is checked for

| Check | Fails on |
| --- | --- |
| `check / Run fastCheck` | A compiler error or warning, a failed test your change can reach ([any failed test](https://github.com/dev-marzahn/conventions/blob/main/docs/workflows.md#flaky-tests) in a pull request from a fork), a detekt finding or [copied code](https://github.com/dev-marzahn/conventions/blob/main/docs/quality.md#copy-paste-check) |
| `pr-size / Count changed lines` | More than 1,500 changed lines |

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

If the build or a check fails, nothing is published. The conventions list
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
  [conventions](https://github.com/dev-marzahn/conventions/blob/main/docs/catalog.md) catalog, `$conventions` in
  the module files. The conventions' own version is in each file in `.github/workflows/`, in `project.yaml` and in
  `common.module-template.yaml`, and is the same everywhere.
- **A library the catalog lacks that must follow a shared version**, such as another Ktor artifact, comes from the Kotlin
  Toolchain's own lists, `$ktor` and `$compose`, which `common.module-template.yaml` sets to the shared versions.
- **Any other library the catalog lacks** goes in the app's own catalog, `libs.versions.toml`, `$libs` in the module files.
- **KSP**, which runs Room's compiler, has its version in `data/module.yaml`.
- **The Kotlin Toolchain** has its version in `kotlin` and `kotlin.bat`. The conventions' plugins work only with
  [the version that built them](https://github.com/dev-marzahn/conventions/blob/main/docs/toolchain/plugins.md#the-version-of-the-fork).
- **The app's version** is the environment variable `CONVENTIONS_VERSION`. `versionName` and `versionCode`
  [follow from it](https://github.com/dev-marzahn/conventions/blob/main/docs/plugins.md#the-apps-version). Without it, the
  version is `0.0.0`, which Android refuses as an update. Set it for every build you install, as in
  [Setting up](#setting-up). A release gets the version it is promoted with, and a canary or nightly
  [one worked out from the last release](https://github.com/dev-marzahn/conventions/blob/main/docs/workflows.md#prerelease-version-and-publication).

`./kotlin` checks the signature of every file it downloads from the conventions against the key in `trusted-keys/`. If
[a build refuses a file](https://github.com/dev-marzahn/conventions/blob/main/docs/catalog.md#when-a-build-refuses-a-file),
don't change the key to get past it.

Renovate opens the pull requests that update versions. Their checks don't build the release variant, so before you merge
one, also run `./kotlin build -v release` on its branch:

| Pull request | When it can merge |
| --- | --- |
| The conventions' version | When the checks and the release build pass. They fail if its plugins were built with another Kotlin Toolchain version than the one in `kotlin`: then change both in one pull request. |
| The Kotlin Toolchain's version in `kotlin` and `kotlin.bat` | When the conventions' version in `project.yaml` has plugins built with that version, and the checks and the release build pass. Until then, leave it open. |
| A library in `libs.versions.toml`, or KSP in `data/module.yaml` | When the checks and the release build pass. It waits for no conventions version. |

The conventions list
[which Kotlin Toolchain version each release needs](https://github.com/dev-marzahn/conventions/blob/main/docs/toolchain/plugins.md#the-version-of-the-fork).

A nightly check fails once a newer conventions release has been out for
[more than 7 days](https://github.com/dev-marzahn/conventions/blob/main/docs/keeping-up.md#the-drift-check).
