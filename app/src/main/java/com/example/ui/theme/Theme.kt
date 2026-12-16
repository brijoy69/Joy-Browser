package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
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
data class JoyExtraColors(
  val bentoCardAlt: Color,
  val bentoCardHighlight: Color,
  val isDark: Boolean,
  val isPrivateMode: Boolean,
  val shieldActive: Color,
  val shieldWarning: Color,
)

val LocalJoyExtraColors =
  staticCompositionLocalOf {
    JoyExtraColors(
      bentoCardAlt = Color(0xFFECE6FA),
      bentoCardHighlight = Color(0xFFE2D8FA),
      isDark = false,
      isPrivateMode = false,
      shieldActive = Color(0xFF1E8E5A),
      shieldWarning = Color(0xFFD97706),
    )
  }

val JoyShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

private fun buildLightPalette(themeId: JoyThemeId): Pair<ColorScheme, JoyExtraColors> {
  return when (themeId) {
    JoyThemeId.LAVENDER ->
      lightColorScheme(
        primary = Color(0xFF6D4AFF),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE7DFFF),
        onPrimaryContainer = Color(0xFF210F66),
        secondary = Color(0xFF7B6B99),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFEEE8FA),
        onSecondaryContainer = Color(0xFF291F42),
        background = Color(0xFFF6F2FC),
        onBackground = Color(0xFF1A1625),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1A1625),
        surfaceVariant = Color(0xFFECE6F7),
        onSurfaceVariant = Color(0xFF564F6B),
        outline = Color(0xFFD5CCE8),
        error = Color(0xFFCC3B4B),
      ) to
        JoyExtraColors(
          bentoCardAlt = Color(0xFFEDE6FC),
          bentoCardHighlight = Color(0xFFE0D4FC),
          isDark = false,
          isPrivateMode = false,
          shieldActive = Color(0xFF1E8E5A),
          shieldWarning = Color(0xFFD97706),
        )

    JoyThemeId.MINT ->
      lightColorScheme(
        primary = Color(0xFF1E8E5A),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD2F3E2),
        onPrimaryContainer = Color(0xFF0A3822),
        secondary = Color(0xFF4D7A64),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE2F5EB),
        onSecondaryContainer = Color(0xFF133323),
        background = Color(0xFFF0FAF4),
        onBackground = Color(0xFF102119),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF102119),
        surfaceVariant = Color(0xFFE0F2E8),
        onSurfaceVariant = Color(0xFF426252),
        outline = Color(0xFFC0DFCE),
        error = Color(0xFFCC3B4B),
      ) to
        JoyExtraColors(
          bentoCardAlt = Color(0xFFE2F6EB),
          bentoCardHighlight = Color(0xFFCDEEE0),
          isDark = false,
          isPrivateMode = false,
          shieldActive = Color(0xFF16794B),
          shieldWarning = Color(0xFFD97706),
        )

    JoyThemeId.PEACH ->
      lightColorScheme(
        primary = Color(0xFFDC6534),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFE1D4),
        onPrimaryContainer = Color(0xFF4D1B06),
        secondary = Color(0xFF8C6252),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFDECE4),
        onSecondaryContainer = Color(0xFF3B2117),
        background = Color(0xFFFFF4EE),
        onBackground = Color(0xFF261712),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF261712),
        surfaceVariant = Color(0xFFFAE6DC),
        onSurfaceVariant = Color(0xFF6B4F43),
        outline = Color(0xFFEAD0C3),
        error = Color(0xFFCC3B4B),
      ) to
        JoyExtraColors(
          bentoCardAlt = Color(0xFFFFE9DD),
          bentoCardHighlight = Color(0xFFFFD8C4),
          isDark = false,
          isPrivateMode = false,
          shieldActive = Color(0xFF1E8E5A),
          shieldWarning = Color(0xFFB45309),
        )

    JoyThemeId.SKY_BLUE ->
      lightColorScheme(
        primary = Color(0xFF2874DF),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD8E9FF),
        onPrimaryContainer = Color(0xFF0A2C5E),
        secondary = Color(0xFF536F94),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE4EFFC),
        onSecondaryContainer = Color(0xFF182A42),
        background = Color(0xFFF0F6FE),
        onBackground = Color(0xFF121C29),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF121C29),
        surfaceVariant = Color(0xFFE1ECFA),
        onSurfaceVariant = Color(0xFF485C75),
        outline = Color(0xFFC7D8EE),
        error = Color(0xFFCC3B4B),
      ) to
        JoyExtraColors(
          bentoCardAlt = Color(0xFFE3EEFD),
          bentoCardHighlight = Color(0xFFCFE2FC),
          isDark = false,
          isPrivateMode = false,
          shieldActive = Color(0xFF1E8E5A),
          shieldWarning = Color(0xFFD97706),
        )

    JoyThemeId.ROSE ->
      lightColorScheme(
        primary = Color(0xFFCB4877),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDCE8),
        onPrimaryContainer = Color(0xFF4F0E27),
        secondary = Color(0xFF8A596B),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFCE8EF),
        onSecondaryContainer = Color(0xFF3A1C27),
        background = Color(0xFFFEF1F5),
        onBackground = Color(0xFF26121A),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF26121A),
        surfaceVariant = Color(0xFFF8E2EA),
        onSurfaceVariant = Color(0xFF6B4856),
        outline = Color(0xFFE8C8D4),
        error = Color(0xFFB91C1C),
      ) to
        JoyExtraColors(
          bentoCardAlt = Color(0xFFFCE3EC),
          bentoCardHighlight = Color(0xFFF9D0DF),
          isDark = false,
          isPrivateMode = false,
          shieldActive = Color(0xFF1E8E5A),
          shieldWarning = Color(0xFFD97706),
        )

    JoyThemeId.LEMON ->
      lightColorScheme(
        primary = Color(0xFFB57808),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFECC0),
        onPrimaryContainer = Color(0xFF422A00),
        secondary = Color(0xFF7D6E48),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFDF3D7),
        onSecondaryContainer = Color(0xFF332A12),
        background = Color(0xFFFEF9E9),
        onBackground = Color(0xFF231D0E),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF231D0E),
        surfaceVariant = Color(0xFFF7EED2),
        onSurfaceVariant = Color(0xFF63583B),
        outline = Color(0xFFE6D9B2),
        error = Color(0xFFCC3B4B),
      ) to
        JoyExtraColors(
          bentoCardAlt = Color(0xFFFCF2D2),
          bentoCardHighlight = Color(0xFFF9E6B0),
          isDark = false,
          isPrivateMode = false,
          shieldActive = Color(0xFF1E8E5A),
          shieldWarning = Color(0xFFB45309),
        )

    JoyThemeId.AQUA ->
      lightColorScheme(
        primary = Color(0xFF108A97),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFCFF4F7),
        onPrimaryContainer = Color(0xFF05353B),
        secondary = Color(0xFF4B757A),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE0F5F7),
        onSecondaryContainer = Color(0xFF132E32),
        background = Color(0xFFEDFAFA),
        onBackground = Color(0xFF0F2022),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF0F2022),
        surfaceVariant = Color(0xFFDDF1F3),
        onSurfaceVariant = Color(0xFF426063),
        outline = Color(0xFFBDDFE2),
        error = Color(0xFFCC3B4B),
      ) to
        JoyExtraColors(
          bentoCardAlt = Color(0xFFDFF6F8),
          bentoCardHighlight = Color(0xFFC8EDF1),
          isDark = false,
          isPrivateMode = false,
          shieldActive = Color(0xFF15803D),
          shieldWarning = Color(0xFFD97706),
        )

    JoyThemeId.CLOUD ->
      lightColorScheme(
        primary = Color(0xFF4B596C),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE0E5EC),
        onPrimaryContainer = Color(0xFF19212C),
        secondary = Color(0xFF647182),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFEAEDF2),
        onSecondaryContainer = Color(0xFF212933),
        background = Color(0xFFF3F4F7),
        onBackground = Color(0xFF171B21),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF171B21),
        surfaceVariant = Color(0xFFE6E9EF),
        onSurfaceVariant = Color(0xFF535C69),
        outline = Color(0xFFCFD5DE),
        error = Color(0xFFCC3B4B),
      ) to
        JoyExtraColors(
          bentoCardAlt = Color(0xFFE8EBF0),
          bentoCardHighlight = Color(0xFFDCE1E8),
          isDark = false,
          isPrivateMode = false,
          shieldActive = Color(0xFF1E8E5A),
          shieldWarning = Color(0xFFD97706),
        )

    JoyThemeId.AMOLED -> buildDarkPalette(JoyThemeId.AMOLED)
  }
}

private fun buildDarkPalette(themeId: JoyThemeId): Pair<ColorScheme, JoyExtraColors> {
  if (themeId == JoyThemeId.AMOLED) {
    return darkColorScheme(
      primary = Color(0xFF8C9EFF),
      onPrimary = Color(0xFF081036),
      primaryContainer = Color(0xFF1B234A),
      onPrimaryContainer = Color(0xFFDCE2FF),
      secondary = Color(0xFF94A3B8),
      onSecondary = Color(0xFF0F172A),
      secondaryContainer = Color(0xFF171923),
      onSecondaryContainer = Color(0xFFE2E8F0),
      background = Color(0xFF000000),
      onBackground = Color(0xFFF8FAFC),
      surface = Color(0xFF0C0D12),
      onSurface = Color(0xFFF8FAFC),
      surfaceVariant = Color(0xFF161822),
      onSurfaceVariant = Color(0xFFA0A8BA),
      outline = Color(0xFF262A38),
      error = Color(0xFFF87171),
    ) to
      JoyExtraColors(
        bentoCardAlt = Color(0xFF11131B),
        bentoCardHighlight = Color(0xFF181C2B),
        isDark = true,
        isPrivateMode = false,
        shieldActive = Color(0xFF34D399),
        shieldWarning = Color(0xFFFBBF24),
      )
  }

  val accent =
    when (themeId) {
      JoyThemeId.LAVENDER -> Color(0xFFA88BFF)
      JoyThemeId.MINT -> Color(0xFF52D194)
      JoyThemeId.PEACH -> Color(0xFFFF986B)
      JoyThemeId.SKY_BLUE -> Color(0xFF69ACFF)
      JoyThemeId.ROSE -> Color(0xFFFF7AA8)
      JoyThemeId.LEMON -> Color(0xFFF5C344)
      JoyThemeId.AQUA -> Color(0xFF47CEDB)
      JoyThemeId.CLOUD -> Color(0xFF94A3B8)
      JoyThemeId.AMOLED -> Color(0xFF8C9EFF)
    }

  val bg =
    when (themeId) {
      JoyThemeId.LAVENDER -> Color(0xFF120F1C)
      JoyThemeId.MINT -> Color(0xFF0D1712)
      JoyThemeId.PEACH -> Color(0xFF1A110E)
      JoyThemeId.SKY_BLUE -> Color(0xFF0E141F)
      JoyThemeId.ROSE -> Color(0xFF1B1015)
      JoyThemeId.LEMON -> Color(0xFF19150B)
      JoyThemeId.AQUA -> Color(0xFF0C181A)
      JoyThemeId.CLOUD -> Color(0xFF121418)
      JoyThemeId.AMOLED -> Color(0xFF000000)
    }

  val surface =
    when (themeId) {
      JoyThemeId.LAVENDER -> Color(0xFF1C172B)
      JoyThemeId.MINT -> Color(0xFF15241C)
      JoyThemeId.PEACH -> Color(0xFF261914)
      JoyThemeId.SKY_BLUE -> Color(0xFF161F2E)
      JoyThemeId.ROSE -> Color(0xFF27171F)
      JoyThemeId.LEMON -> Color(0xFF241E11)
      JoyThemeId.AQUA -> Color(0xFF132426)
      JoyThemeId.CLOUD -> Color(0xFF1B1E24)
      JoyThemeId.AMOLED -> Color(0xFF0C0D12)
    }

  val surfaceVar =
    when (themeId) {
      JoyThemeId.LAVENDER -> Color(0xFF27203B)
      JoyThemeId.MINT -> Color(0xFF1E3328)
      JoyThemeId.PEACH -> Color(0xFF35241D)
      JoyThemeId.SKY_BLUE -> Color(0xFF1F2B40)
      JoyThemeId.ROSE -> Color(0xFF36202B)
      JoyThemeId.LEMON -> Color(0xFF332B19)
      JoyThemeId.AQUA -> Color(0xFF1B3236)
      JoyThemeId.CLOUD -> Color(0xFF262A33)
      JoyThemeId.AMOLED -> Color(0xFF161822)
    }

  return darkColorScheme(
    primary = accent,
    onPrimary = Color(0xFF101018),
    primaryContainer = surfaceVar,
    onPrimaryContainer = Color(0xFFF3F4F6),
    secondary = accent.copy(alpha = 0.8f),
    onSecondary = Color(0xFF101018),
    secondaryContainer = surface,
    onSecondaryContainer = Color(0xFFE5E7EB),
    background = bg,
    onBackground = Color(0xFFF4F4F8),
    surface = surface,
    onSurface = Color(0xFFF4F4F8),
    surfaceVariant = surfaceVar,
    onSurfaceVariant = Color(0xFFB2B4C2),
    outline = Color(0xFF353746),
    error = Color(0xFFF87171),
  ) to
    JoyExtraColors(
      bentoCardAlt = surface,
      bentoCardHighlight = surfaceVar,
      isDark = true,
      isPrivateMode = false,
      shieldActive = Color(0xFF34D399),
      shieldWarning = Color(0xFFFBBF24),
    )
}

private fun buildPrivatePalette(): Pair<ColorScheme, JoyExtraColors> {
  return darkColorScheme(
    primary = PrivatePalette.Primary,
    onPrimary = PrivatePalette.OnPrimary,
    primaryContainer = PrivatePalette.PrimaryContainer,
    onPrimaryContainer = PrivatePalette.OnPrimaryContainer,
    secondary = PrivatePalette.Secondary,
    onSecondary = PrivatePalette.OnPrimary,
    secondaryContainer = PrivatePalette.SurfaceElevated,
    onSecondaryContainer = PrivatePalette.OnBackground,
    background = PrivatePalette.Background,
    onBackground = PrivatePalette.OnBackground,
    surface = PrivatePalette.Surface,
    onSurface = PrivatePalette.OnBackground,
    surfaceVariant = PrivatePalette.SurfaceElevated,
    onSurfaceVariant = PrivatePalette.OnSurfaceVariant,
    outline = PrivatePalette.Outline,
    error = Color(0xFFF87171),
  ) to
    JoyExtraColors(
      bentoCardAlt = PrivatePalette.Surface,
      bentoCardHighlight = PrivatePalette.SurfaceElevated,
      isDark = true,
      isPrivateMode = true,
      shieldActive = Color(0xFFA78BFA),
      shieldWarning = Color(0xFFFBBF24),
    )
}

@Composable
fun JoyBrowserTheme(
  themeId: JoyThemeId = JoyThemeId.LAVENDER,
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  isPrivateMode: Boolean = false,
  fontScaleMultiplier: Float = 1.0f,
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val useDark =
    when {
      isPrivateMode -> true
      themeId == JoyThemeId.AMOLED -> true
      themeMode == ThemeMode.DARK -> true
      themeMode == ThemeMode.LIGHT -> false
      else -> systemDark
    }

  val (colorScheme, extraColors) =
    when {
      isPrivateMode -> buildPrivatePalette()
      useDark -> buildDarkPalette(themeId)
      else -> buildLightPalette(themeId)
    }

  CompositionLocalProvider(LocalJoyExtraColors provides extraColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = joyTypography(fontScaleMultiplier),
      shapes = JoyShapes,
      content = content,
    )
  }
}
