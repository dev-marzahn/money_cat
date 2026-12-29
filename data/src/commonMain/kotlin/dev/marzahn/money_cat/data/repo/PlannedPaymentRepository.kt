package dev.marzahn.money_cat.data.repo

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.db.PlannedPaymentEntity
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.PlannedId
import dev.marzahn.money_cat.logic.model.PlannedPayment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

class PlannedPaymentRepository(private val db: MoneyCatDatabase) {
  fun observe(): Flow<List<PlannedPayment>> = db.plannedPaymentDao().observe().map { rows -> rows.map { it.toPlanned() } }

  suspend fun save(name: String, date: LocalDate, amount: Pence, id: PlannedId? = null): PlannedId = db.write {
    val rowId = db.plannedPaymentDao().upsert(PlannedPaymentEntity(id?.value ?: 0, name.trim(), date, amount.value))
    id ?: PlannedId(rowId)
  }

  suspend fun delete(id: PlannedId) = db.write { db.plannedPaymentDao().delete(id.value) }
}

fun PlannedPaymentEntity.toPlanned() = PlannedPayment(PlannedId(id), name, date, Pence(amountPence))

class ForecastSettings(private val prefs: DataStore<Preferences>) {
  val lowBalanceThreshold: Flow<Pence> =
    prefs.data.map { Pence(it[LOW_BALANCE_THRESHOLD] ?: 0L) }.distinctUntilChanged()

  suspend fun setLowBalanceThreshold(threshold: Pence) {
    prefs.edit { it[LOW_BALANCE_THRESHOLD] = threshold.value }
  }

  private companion object {
    val LOW_BALANCE_THRESHOLD = longPreferencesKey("low_balance_threshold_pence")
  }
}
