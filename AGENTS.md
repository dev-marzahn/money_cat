# Money Cat: contributor rules

* `logic` has no Android, Room, Ktor or clock dependencies: everything there is a pure function of its inputs.
* Only `ui/theme` and `ui/components` in `androidApp` use the Material 3 Expressive API.
* Amounts are `Long` pence (`Pence` in `logic`). No floating point for money.
* Every schema change raises the version in `MoneyCatDatabase.kt` and has a migration in `Migrations.kt` and a case in
  `MigrationTest`. The schema files already in `data/schemas/` never change.
* No `fallbackToDestructiveMigration*`.
* Never log keys, account numbers, amounts or descriptions. HTTP logging stays at `INFO` without headers or bodies.
