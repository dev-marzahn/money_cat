package dev.marzahn.money_cat.data

import dev.marzahn.money_cat.data.ai.JevChoice
import dev.marzahn.money_cat.data.ai.JevClient
import dev.marzahn.money_cat.data.ai.JevOption

class FakeJev(
  var choose: (List<JevOption>, String) -> JevChoice? = { _, _ -> null },
  var yesNo: (String) -> Double? = { null },
) : JevClient {
  var chooseCalls = 0
  var yesNoCalls = 0

  override suspend fun choose(question: String, options: List<JevOption>, context: String): JevChoice? {
    chooseCalls++
    return choose(options, context)
  }

  override suspend fun yesNo(question: String, context: String): Double? {
    yesNoCalls++
    return yesNo(context)
  }
}
