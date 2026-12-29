# Money Cat: contributor rules

* `logic` has no Android, Room, Ktor or clock dependencies: everything there is a pure function of its inputs.
* Only `ui/theme` and `ui/components` in `androidApp` use the Material 3 Expressive API.
* Amounts are `Long` pence (`Pence` in `logic`). No floating point for money.
* Every schema change has a migration in `data/db/Migrations.kt` and a case in `MigrationTest`, from the first install
  on the phone on. Until then `data/schemas/…/1.json` is regenerated and `cli/out/money_cat.db` deleted.
* No `fallbackToDestructiveMigration*`.
* Never log keys, account numbers, amounts or descriptions. HTTP logging stays at `INFO` without headers or bodies.
