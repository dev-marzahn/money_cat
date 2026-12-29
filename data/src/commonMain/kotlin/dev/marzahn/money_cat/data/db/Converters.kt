package dev.marzahn.money_cat.data.db

import androidx.room.TypeConverter
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.number

object Converters {
  @TypeConverter
  fun localDateToString(date: LocalDate?): String? = date?.toString()

  @TypeConverter
  fun stringToLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

  @TypeConverter
  fun instantToMillis(instant: Instant?): Long? = instant?.toEpochMilliseconds()

  @TypeConverter
  fun millisToInstant(value: Long?): Instant? = value?.let(Instant::fromEpochMilliseconds)

  @TypeConverter
  fun monthsToBits(months: Set<Month>): Int = months.fold(0) { bits, month -> bits or (1 shl (month.number - 1)) }

  @TypeConverter
  fun bitsToMonths(bits: Int): Set<Month> = Month.entries.filter { bits and (1 shl (it.number - 1)) != 0 }.toSet()
}
