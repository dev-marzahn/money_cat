package dev.marzahn.money_cat.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme

object Brand {
  val Frost = Color(0xFFA8D4FF)
  val Ice = Color(0xFFDCEEFF)
  val Snow = Color(0xFFFFFFFF)

  val Night = Color(0xFF12324F)
  val DeepFrost = Color(0xFF2A5F92)

  internal val PrimaryKey = Color(0xFF3A7BC8)
}

fun moneyCatColorScheme(isDark: Boolean): ColorScheme = dynamicColorScheme(
  seedColor = Brand.Frost,
  isDark = isDark,
  primary = Brand.PrimaryKey,
  style = PaletteStyle.TonalSpot,
)

@Immutable
data class MoneyCatColors(
  val income: Color,
  val incomeContainer: Color,
  val onIncomeContainer: Color,
  val warning: Color,
  val warningContainer: Color,
  val onWarningContainer: Color,
  val heroStart: Color,
  val heroEnd: Color,
  val onHero: Color,
  val onHeroVariant: Color,
  val onHeroNegative: Color,
  val onHeroWarning: Color,
  val onHeroIncome: Color,
  val isDark: Boolean,
) {
  companion object {
    val Light = MoneyCatColors(
      income = Color(0xFF1B7A4B),
      incomeContainer = Color(0xFFC6EFD5),
      onIncomeContainer = Color(0xFF00391E),
      warning = Color(0xFF8A5300),
      warningContainer = Color(0xFFFFDDB3),
      onWarningContainer = Color(0xFF2C1700),
      heroStart = Brand.Night,
      heroEnd = Brand.DeepFrost,
      onHero = Color(0xFFE3F1FF),
      onHeroVariant = HeroVariant,
      onHeroNegative = HeroNegative,
      onHeroWarning = HeroWarning,
      onHeroIncome = HeroIncome,
      isDark = false,
    )

    val Dark = MoneyCatColors(
      income = Color(0xFF7FD9A5),
      incomeContainer = Color(0xFF0B5131),
      onIncomeContainer = Color(0xFFC6EFD5),
      warning = Color(0xFFFFB95C),
      warningContainer = Color(0xFF633F00),
      onWarningContainer = Color(0xFFFFDDB3),
      heroStart = Color(0xFF12324F),
      heroEnd = Color(0xFF1B4469),
      onHero = Color(0xFFE3F1FF),
      onHeroVariant = HeroVariant,
      onHeroNegative = HeroNegative,
      onHeroWarning = HeroWarning,
      onHeroIncome = HeroIncome,
      isDark = true,
    )
  }
}

private val HeroVariant = Color(0xFFCFE2F5)
private val HeroNegative = Color(0xFFFFD0CA)
private val HeroWarning = Color(0xFFFFD59C)
private val HeroIncome = Color(0xFFB5F0CC)

internal val LocalMoneyCatColors = staticCompositionLocalOf { MoneyCatColors.Light }
