package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

private val LightColorScheme =
  lightColorScheme(
    primary = CocoaGanache,
    onPrimary = WarmCream,
    primaryContainer = CaramelTint,
    onPrimaryContainer = EspressoDark,
    secondary = BakeryGold,
    onSecondary = WarmCream,
    secondaryContainer = BiscuitBeige,
    onSecondaryContainer = RoastedChestnut,
    tertiary = SaltedButterscotch,
    onTertiary = WarmCream,
    tertiaryContainer = ButterscotchCream,
    onTertiaryContainer = MochaInk,
    background = CreamCanvas,
    onBackground = MochaInk,
    surface = WhippedVanilla,
    onSurface = MochaInk,
    surfaceVariant = ToastedOat,
    onSurfaceVariant = CocoaMute,
    surfaceContainerLowest = WhippedVanilla,
    surfaceContainerLow = CreamCanvas,
    surfaceContainer = ToastedOat,
    surfaceContainerHigh = WarmSand,
    outline = CocoaMute,
    outlineVariant = BiscuitBorder,
    error = StatusDanger,
    onError = WarmCream,
    errorContainer = StatusDangerContainer,
    onErrorContainer = StatusDanger,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = DarkCaramelPrimary,
    onPrimary = EspressoDark,
    primaryContainer = DarkToastedContainer,
    onPrimaryContainer = DarkCreamText,
    secondary = DarkGoldSecondary,
    onSecondary = EspressoDark,
    secondaryContainer = ColorTokens.DarkSecondaryContainer,
    onSecondaryContainer = DarkCreamText,
    tertiary = SaltedButterscotch,
    onTertiary = WarmCream,
    background = DarkCocoaSurface,
    onBackground = DarkCreamText,
    surface = DarkGanacheCard,
    onSurface = DarkCreamText,
    surfaceVariant = DarkToastedContainer,
    onSurfaceVariant = DarkBeigeText,
    surfaceContainerLowest = DarkCocoaSurface,
    surfaceContainerLow = DarkGanacheCard,
    surfaceContainer = DarkToastedContainer,
    outline = DarkBeigeText,
    outlineVariant = DarkBorder,
    error = DarkStatusDanger,
    onError = EspressoDark,
    errorContainer = DarkStatusDangerContainer,
    onErrorContainer = DarkStatusDanger,
  )

private object ColorTokens {
  val DarkSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF4B3720)
}

val LocalBakeryColors = staticCompositionLocalOf { LightBakeryExtendedColors }

object KekBatikThemeTokens {
  val extended: BakeryExtendedColors
    @Composable get() = LocalBakeryColors.current
}

@Composable
fun KekBatikTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val extendedColors = if (darkTheme) DarkBakeryExtendedColors else LightBakeryExtendedColors

  CompositionLocalProvider(LocalBakeryColors provides extendedColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = KekBatikTypography,
      shapes = KekBatikShapes,
      content = content,
    )
  }
}
