package dev.marzahn.money_cat.data.repo

import dev.marzahn.money_cat.data.db.AmountChangeEntity
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.logic.model.AmountOrigin
import dev.marzahn.money_cat.logic.model.Pence
import kotlin.math.abs

internal suspend fun refreshAutoAmounts(db: MoneyCatDatabase, onlyParts: Set<Long>? = null) {
  val dao = db.contractDao()
  val parts = dao.parts().filter { it.amountAuto && (onlyParts == null || it.id in onlyParts) }
  if (parts.isEmpty()) return
  val linked = db.linkDao().linked().groupBy { it.partId }
  val changes = dao.amountChanges().groupBy { it.partId }
  for (part in parts) {
    val payments = linked[part.id].orEmpty().sortedBy { it.bookingDate }
    if (payments.isEmpty()) continue
    val amount = Pence(abs(payments.last().amountPence))
    val partChanges = changes[part.id].orEmpty()
    if (partChanges.maxByOrNull { it.effectiveFrom }?.amountPence == amount.value) continue
    val effectiveFrom = payments.last().bookingDate
    val existing = partChanges.firstOrNull { it.effectiveFrom == effectiveFrom }
    dao.upsertAmountChange(
      AmountChangeEntity(
        id = existing?.id ?: 0,
        partId = part.id,
        effectiveFrom = effectiveFrom,
        amountPence = amount.value,
        origin = AmountOrigin.DETECTED,
      ),
    )
  }
}
