package dev.marzahn.money_cat.data.ai

data class JevOption(val id: String, val label: String)

data class JevChoice(val id: String, val confidence: Double)

interface JevClient {
  suspend fun choose(question: String, options: List<JevOption>, context: String): JevChoice?

  suspend fun yesNo(question: String, context: String): Double?
}
