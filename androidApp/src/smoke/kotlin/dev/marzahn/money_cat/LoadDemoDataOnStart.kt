package dev.marzahn.money_cat

import dev.marzahn.money_cat.data.db.AccountEntity
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.repo.ContractRepository
import dev.marzahn.money_cat.data.repo.SuggestionStore
import dev.marzahn.money_cat.demo.DemoData

class LoadDemoDataOnStart(
  private val db: MoneyCatDatabase,
  private val demoData: DemoData,
  private val suggestions: SuggestionStore,
  private val contracts: ContractRepository,
) : AppStart {
  override suspend fun run(account: AccountEntity?) {
    if (account != null) return
    db.write {
      demoData.load()
      for (suggestion in suggestions.all()) contracts.acceptSuggestion(suggestion.id)
    }
  }
}
