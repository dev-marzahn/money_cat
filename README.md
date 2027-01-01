# Money Cat

A personal Android budgeting app for one Lloyds current account. Its main screen is a day-by-day balance forecast up
to a year ahead, built from contracts (recurring payments detected from real transactions) and monthly budgets.

This is a personal project, made for one user. Its canaries and nightlies are public: anyone may download them and use
them with their own [keys](#keys). It is not affiliated with or endorsed by Lloyds or GoCardless. Its forecasts are
estimates and can be wrong, and nothing in it is financial advice.

## Downloading a build

You need a phone with Android 12 or later. The [releases page](https://github.com/dev-marzahn/money_cat/releases) has:

* **[Canary](https://github.com/dev-marzahn/money_cat/releases/tag/canary):** `money-cat-canary.apk`, built after a merge
  to `main`.
* **[Nightly](https://github.com/dev-marzahn/money_cat/releases/tag/nightly):** `money-cat-nightly.apk`, built at night
  after [more checks](CONTRIBUTING.md#canaries-nightlies-and-releases).

Both have the application ID `dev.marzahn.money_cat`, so one replaces the other. A `phone` or debug build
that you [make yourself](#installing-your-own-build) has the ID `dev.marzahn.money_cat.debug`: a canary or nightly
installs next to it as a separate app with the same name and icon, and starts empty. Before you connect both apps to one
bank account, read [Bank call limits](#bank-call-limits).

## Prerequisites

To build Money Cat yourself, you need:

* The Android SDK, in Android Studio's default folder or with its path in the environment variable `ANDROID_HOME`.
* A phone or emulator with Android 12 or later.

`./kotlin` in the repository root builds everything. It downloads
[a fork of the Kotlin Toolchain](https://github.com/dev-marzahn/kotlin-toolchain) and the JDK it needs. On Windows, use
`kotlin.bat`. Run every command below from the repository root.

## Installing your own build

Find the serial number of your phone with `adb devices` and put it in place of `SERIAL`:

```sh
CONVENTIONS_VERSION=100.0.0 ./kotlin run -m androidApp -v phone -d SERIAL
```

This installs and opens the `phone` build: the optimised release code, signed with your debug key. It has the same
application ID as the debug build, so each replaces the other and keeps its data.

`CONVENTIONS_VERSION` is [the app's version](CONTRIBUTING.md#versions). Android refuses an update with a lower version
than the installed app. Don't uninstall the app to get past that: it deletes the data.

`run-as` works only on the debug build: to copy a database to or from the phone, install
[the debug build](CONTRIBUTING.md#setting-up) first.

To try the app with made-up data and no keys, [install the debug build](CONTRIBUTING.md#setting-up).

## Keys

* **GoCardless Bank Account Data:** a secret ID and secret key, created under "User secrets" at
  [bankaccountdata.gocardless.com](https://bankaccountdata.gocardless.com). You need an existing account:
  [GoCardless has closed signups](https://bankaccountdata.gocardless.com/new-signups-disabled).
* **Jev (TypeSafe AI):** an API key from [typesafe.ai](https://typesafe.ai). Optional: without it only rules categorise.

In the app, paste them in Settings. For the `cli`, copy `.env.example` to `.env.local` in the repository root and fill
it in (environment variables of the same names win).

## The `cli`

```sh
./kotlin run -m cli -- connect --sandbox   # GoCardless sandbox; without --sandbox: Lloyds
./kotlin run -m cli -- sync
./kotlin run -m cli -- raw                 # one balances and one transactions call
./kotlin run -m cli -- detect              # print contract suggestions
./kotlin run -m cli -- accept-all          # accept every suggestion
./kotlin run -m cli -- categorise
./kotlin run -m cli -- forecast --days 60
```

Every command that opens the database starts with a Java warning about `System::loadLibrary`, which you can ignore.

`connect` prints a link; after signing in, the browser lands on an error page at `http://localhost/money_cat/callback?ref=…`.
Paste that address back into the terminal. The `cli` keeps its own database at `cli/out/money_cat.db`.

`connect`, `sync` and `raw` save the bank's responses to `cli/out/raw/`, for example as
`<date>-<time>-transactions.json`. They mask account numbers and the owner's name in the account details, but not
amounts, dates, references or the names of payees and payers, which can include your own. Git ignores `cli/out/`.

To check whether pending transactions keep their IDs once they are booked, compare two saved transaction files, the
older one first:

```sh
./kotlin run -m cli -- pending-check cli/out/raw/A-transactions.json cli/out/raw/B-transactions.json
```

## Bank call limits

Lloyds allows 4 reads per endpoint in any 24 hours, each counted from the time of the call. The app and the `cli`
count calls over the last 24 hours from their own `sync_run` rows and stop at 4; the background sync uses at most 3,
leaving one for the refresh button (which asks first).

Everything connected to one bank account shares the bank's limit, but each counts only its own calls:

* **Two installs**, such as a canary and a `phone` build, can together try more reads than the bank allows. Connect only
  one of them to the account.
* **The `cli` and an install:** run the `cli` only when the app is not syncing.

## Contributing

[CONTRIBUTING.md](CONTRIBUTING.md) says how to run the app with demo data, check a change, write a pull request and
release a build. Shared library and plugin versions come from the
[conventions](https://github.com/dev-marzahn/conventions) catalog, and those only Money Cat needs from the app's own.
Renovate keeps both current: see [Versions](CONTRIBUTING.md#versions).

## License

Money Cat is free software under version 3 of the GNU General Public License only, and comes with no warranty. See
[LICENSE](LICENSE).
