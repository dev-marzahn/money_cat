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
).let {
  if (isDark) {
    it.copy(error = Color(0xFFFFB2BC), onError = Color(0xFF5E0B1C), errorContainer = Color(0xFF8C1A2D), onErrorContainer = Color(0xFFFFDADF))
  } else {
    it.copy(error = Color(0xFFB3263A), onError = Color.White, errorContainer = Color(0xFFFFDADF), onErrorContainer = Color(0xFF40000F))
  }
}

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
      income = Color(0xFF0E7A68),
      incomeContainer = Color(0xFFCCEEE6),
      onIncomeContainer = Color(0xFF00382F),
      warning = Color(0xFF8A6100),
      warningContainer = Color(0xFFFDE9B5),
      onWarningContainer = Color(0xFF332400),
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
      income = Color(0xFF6FD9C2),
      incomeContainer = Color(0xFF00513F),
      onIncomeContainer = Color(0xFFC5F2E7),
      warning = Color(0xFFF5C451),
      warningContainer = Color(0xFF5A4300),
      onWarningContainer = Color(0xFFFFE7A6),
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
private val HeroNegative = Color(0xFFFFD0D7)
private val HeroWarning = Color(0xFFFFD978)
private val HeroIncome = Color(0xFFA8EEDD)

internal val LocalMoneyCatColors = staticCompositionLocalOf { MoneyCatColors.Light }
