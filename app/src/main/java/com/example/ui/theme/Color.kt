package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Light Warm Artisan Bakery Palette
val CocoaGanache = Color(0xFF4E2A1E)
val WarmCream = Color(0xFFFFF8F0)
val CaramelTint = Color(0xFFF2DFCE)
val EspressoDark = Color(0xFF33180F)

val BakeryGold = Color(0xFFC68B3C)
val BiscuitBeige = Color(0xFFEFE1CE)
val RoastedChestnut = Color(0xFF3B2314)

val SaltedButterscotch = Color(0xFF9C6644)
val ButterscotchCream = Color(0xFFF8E6D6)
val MochaInk = Color(0xFF2B1810)

val CreamCanvas = Color(0xFFFBF6F0)
val WhippedVanilla = Color(0xFFFFDFD9).copy(alpha = 0f).let { Color(0xFFFFFDF9) }
val ToastedOat = Color(0xFFF0E5D8)
val WarmSand = Color(0xFFE6D6C3)
val CocoaMute = Color(0xFF6B5347)
val BiscuitBorder = Color(0xFFDECBB8)

// Dark Cocoa Palette
val DarkCocoaSurface = Color(0xFF1D110C)
val DarkGanacheCard = Color(0xFF2B1A13)
val DarkToastedContainer = Color(0xFF3A251C)
val DarkCreamText = Color(0xFFF7EDE2)
val DarkCaramelPrimary = Color(0xFFE2B088)
val DarkGoldSecondary = Color(0xFFE5B567)
val DarkBeigeText = Color(0xFFD6C3B3)
val DarkBorder = Color(0xFF4F382D)

// Semantic Bakery Status Palette
val StatusSuccess = Color(0xFF2E7D32)
val StatusSuccessContainer = Color(0xFFE4F3E5)
val StatusWarning = Color(0xFFD97706)
val StatusWarningContainer = Color(0xFFFEF0D7)
val StatusDanger = Color(0xFFB91C1C)
val StatusDangerContainer = Color(0xFFFDE5E5)
val StatusInfo = Color(0xFF7C4A2D)
val StatusInfoContainer = Color(0xFFF3E4D7)

val DarkStatusSuccess = Color(0xFF81C784)
val DarkStatusSuccessContainer = Color(0xFF1B3A1E)
val DarkStatusWarning = Color(0xFFFFB74D)
val DarkStatusWarningContainer = Color(0xFF422C11)
val DarkStatusDanger = Color(0xFFEF9A9A)
val DarkStatusDangerContainer = Color(0xFF451919)

@Immutable
data class BakeryExtendedColors(
  val goldAccent: Color,
  val goldContainer: Color,
  val success: Color,
  val successContainer: Color,
  val warning: Color,
  val warningContainer: Color,
  val danger: Color,
  val dangerContainer: Color,
  val cardBorder: Color,
  val warmBannerOverlay: Color,
)

val LightBakeryExtendedColors =
  BakeryExtendedColors(
    goldAccent = BakeryGold,
    goldContainer = Color(0xFFF9EBD2),
    success = StatusSuccess,
    successContainer = StatusSuccessContainer,
    warning = StatusWarning,
    warningContainer = StatusWarningContainer,
    danger = StatusDanger,
    dangerContainer = StatusDangerContainer,
    cardBorder = BiscuitBorder,
    warmBannerOverlay = Color(0xFF2D150D),
  )

val DarkBakeryExtendedColors =
  BakeryExtendedColors(
    goldAccent = DarkGoldSecondary,
    goldContainer = Color(0xFF473317),
    success = DarkStatusSuccess,
    successContainer = DarkStatusSuccessContainer,
    warning = DarkStatusWarning,
    warningContainer = DarkStatusWarningContainer,
    danger = DarkStatusDanger,
    dangerContainer = DarkStatusDangerContainer,
    cardBorder = DarkBorder,
    warmBannerOverlay = Color(0xFF1A0D08),
  )
