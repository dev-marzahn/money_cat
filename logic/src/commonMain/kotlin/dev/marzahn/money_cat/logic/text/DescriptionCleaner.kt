package dev.marzahn.money_cat.logic.text

interface PatternRule {
  val pattern: String
}

object DescriptionCleaner {
  val PREFIXES = listOf("CARD PAYMENT TO", "DIRECT DEBIT", "FASTER PAYMENT", "STANDING ORDER", "BANK GIRO CREDIT")

  private const val MONTHS = "JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|OCT|NOV|DEC"

  private val NOISE = listOf(
    Regex("""(?:\*+|\bX+)\d{4,}"""),
    Regex("""\b(?:ON )?\d{2}/\d{2}(?:/\d{2,4})?\b"""),
    Regex("""\b(?:ON )?\d{2}(?:$MONTHS)\d{2}\b"""),
    Regex("""\b\d{2}:\d{2}\b"""),
    Regex("""\b\d{2}-\d{2}-\d{2}\b"""),
    Regex("""\b\d{8}\b"""),
  )

  private val TRAILING_STORE_NUMBER = Regex("""\s\d{3,}$""")
  private val SPACES = Regex("""\s+""")

  private val TOKEN = Regex("""(?<![^\s*/])[A-Z0-9-]{6,}(?![^\s*/])""")

  private fun isReference(token: String): Boolean {
    val digits = token.count { it.isDigit() }
    return (token.length >= 14 && digits >= 1) || digits >= 2
  }

  fun clean(counterparty: String): String {
    var text = counterparty.uppercase().replace(SPACES, " ").trim()
    PREFIXES.firstOrNull { text.startsWith("$it ") }?.let { text = text.removePrefix(it) }
    NOISE.forEach { text = it.replace(text, " ") }
    text = TOKEN.replace(text) { if (isReference(it.value)) " " else it.value }
    text = text.replace(SPACES, " ").trim().trimEnd('*', '/', ' ')
    text = TRAILING_STORE_NUMBER.replace(text, "")
    return text.replace(SPACES, " ").trim()
  }

  fun matches(pattern: String, cleanedText: String) = cleanedText.contains(pattern.trim(), ignoreCase = true)

  fun <R : PatternRule> bestRule(rules: List<R>, cleanedText: String): R? =
    rules.filter { it.pattern.isNotBlank() && matches(it.pattern, cleanedText) }.maxByOrNull { it.pattern.trim().length }
}
