package dev.marzahn.money_cat

import dev.marzahn.money_cat.data.db.AccountEntity

fun interface AppStart {
  suspend fun run(account: AccountEntity?)
}
