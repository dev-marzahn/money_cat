# Money Cat

A personal Android budgeting app for one Lloyds current account. Its main screen is a day-by-day balance forecast up
to a year ahead, built from contracts (recurring payments detected from real transactions) and monthly budgets.

This is a personal project. It is not affiliated with or endorsed by Lloyds or GoCardless. Its forecasts are estimates
and can be wrong, and nothing in it is financial advice.

## Prerequisites

* A JDK (Gradle downloads the daemon JDK it needs).
* The Android SDK, with its path in `local.properties`: `sdk.dir=/path/to/Android/sdk`.

## Keys

* **GoCardless Bank Account Data:** sign up at bankaccountdata.gocardless.com, then create a secret ID and secret key
  under "User secrets".
* **Jev (TypeSafe AI):** an API key from typesafe.ai. Optional: without it only rules categorise.

In the app, paste them in Settings. For the `cli`, copy `.env.example` to `.env.local` in the repository root and fill
it in (environment variables of the same names win).

## The `cli`

```sh
./gradlew :cli:run --args="connect --sandbox"   # GoCardless sandbox; without --sandbox: Lloyds
./gradlew :cli:run --args="sync"
./gradlew :cli:run --args="raw"                 # saves responses to cli/out/raw/, account holder fields masked
./gradlew :cli:run --args="pending-check cli/out/raw/A-transactions.json cli/out/raw/B-transactions.json"
./gradlew :cli:run --args="detect"
./gradlew :cli:run --args="accept-all"
./gradlew :cli:run --args="categorise"
./gradlew :cli:run --args="forecast --days 60"
```

`connect` prints a link; after signing in, the browser lands on an error page at `http://localhost/money_cat/callback?ref=…`.
Paste that address back into the terminal. The `cli` keeps its own database at `cli/out/money_cat.db`.

## Bank call limits

Lloyds allows 4 reads per endpoint in any 24 hours, each counted from the time of the call. The app and the `cli`
count calls over the last 24 hours from their own `sync_run` rows and stop at 4; the background sync uses at most 3,
leaving one for the refresh button (which asks first).
The `cli` and the phone share the bank's limit but not the counter, so run the `cli` only when the phone is not
syncing.

## Running the app

```sh
./gradlew :androidApp:installDebug
```

For daily use, install the `phone` build instead: release code (R8, not debuggable) under the debug package and key,
so it replaces the debug build and keeps its data. Compose in a debug build is several times slower: on the phone,
10 % of the Forecast's frames were janky in debug and 1.5 % in `phone`. `run-as` doesn't work on it, so copy a
database in with the debug build first.

```sh
./gradlew :androidApp:installPhone
```

## License

Money Cat is free software under version 3 of the GNU General Public License only, and comes with no warranty. See
[LICENSE](LICENSE).
