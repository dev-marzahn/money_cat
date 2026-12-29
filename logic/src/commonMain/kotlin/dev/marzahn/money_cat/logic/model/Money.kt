package dev.marzahn.money_cat.logic.model

import kotlin.jvm.JvmInline

@JvmInline
value class Pence(val value: Long) : Comparable<Pence> {
  operator fun plus(other: Pence) = Pence(value + other.value)

  operator fun minus(other: Pence) = Pence(value - other.value)

  operator fun unaryMinus() = Pence(-value)

  override fun compareTo(other: Pence) = value.compareTo(other.value)

  companion object {
    val ZERO = Pence(0)
  }
}

fun Pence.toDecimalString(): String {
  val abs = if (value < 0) -value else value
  return "${if (value < 0) "-" else ""}${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
}

private val DECIMAL = Regex("""([+-])?(\d+)(?:\.(\d{1,2}))?""")

fun parsePence(text: String): Pence? {
  val match = DECIMAL.matchEntire(text.trim()) ?: return null
  val (sign, whole, fraction) = match.destructured
  val pence = whole.toLong() * 100 + fraction.padEnd(2, '0').toLong()
  return Pence(if (sign == "-") -pence else pence)
}
