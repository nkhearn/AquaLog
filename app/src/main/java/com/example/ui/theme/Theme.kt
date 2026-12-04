package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class StatusColors(
  val pass: Color,
  val passContainer: Color,
  val fail: Color,
  val failContainer: Color,
  val warn: Color,
  val warnContainer: Color,
)

val LocalStatusColors = staticCompositionLocalOf {
  StatusColors(
    pass = PassGreen,
    passContainer = PassGreenContainer,
    fail = FailRed,
    failContainer = FailRedContainer,
    warn = WarnAmber,
    warnContainer = WarnAmberContainer,
  )
}

private val LightColorScheme = lightColorScheme(
  primary = CobaltPrimary,
  onPrimary = Color.White,
  primaryContainer = CobaltContainer,
  onPrimaryContainer = OnCobaltContainer,
  secondary = TealSecondary,
  onSecondary = Color.White,
  secondaryContainer = TealContainer,
  onSecondaryContainer = Color(0xFF083344),
  tertiary = SlateTertiary,
  onTertiary = Color.White,
  background = LightBackground,
  onBackground = LightOnSurface,
  surface = LightSurface,
  onSurface = LightOnSurface,
  surfaceVariant = LightSurfaceVariant,
  onSurfaceVariant = LightOnSurfaceVariant,
  outline = LightOutline,
  error = FailRed,
  onError = Color.White,
  errorContainer = FailRedContainer,
  onErrorContainer = FailRed,
)

private val DarkColorScheme = darkColorScheme(
  primary = CobaltPrimaryDark,
  onPrimary = Color(0xFF0A2540),
  primaryContainer = CobaltContainerDark,
  onPrimaryContainer = OnCobaltContainerDark,
  secondary = TealSecondaryDark,
  onSecondary = Color(0xFF042F2E),
  secondaryContainer = TealContainerDark,
  onSecondaryContainer = Color(0xFFCCFBF1),
  tertiary = SlateTertiaryDark,
  onTertiary = Color(0xFF0F172A),
  background = DarkBackground,
  onBackground = DarkOnSurface,
  surface = DarkSurface,
  onSurface = DarkOnSurface,
  surfaceVariant = DarkSurfaceVariant,
  onSurfaceVariant = DarkOnSurfaceVariant,
  outline = DarkOutline,
  error = FailRedDark,
  onError = Color(0xFF450A0A),
  errorContainer = FailRedContainerDark,
  onErrorContainer = Color(0xFFFECACA),
)

val AquaLogShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun AquaLogTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val statusColors = if (darkTheme) {
    StatusColors(
      pass = PassGreenDark,
      passContainer = PassGreenContainerDark,
      fail = FailRedDark,
      failContainer = FailRedContainerDark,
      warn = WarnAmberDark,
      warnContainer = WarnAmberContainerDark,
    )
  } else {
    StatusColors(
      pass = PassGreen,
      passContainer = PassGreenContainer,
      fail = FailRed,
      failContainer = FailRedContainer,
      warn = WarnAmber,
      warnContainer = WarnAmberContainer,
    )
  }

  CompositionLocalProvider(LocalStatusColors provides statusColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AquaLogTypography,
      shapes = AquaLogShapes,
      content = content,
    )
  }
}
