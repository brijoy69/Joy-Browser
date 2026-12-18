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
  val accent: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val divider: Color,
  val success: Color,
  val warning: Color,
  val error: Color,
  val bentoCardAlt: Color,
  val bentoCardHighlight: Color,
  val isDark: Boolean,
  val isAmoled: Boolean,
  val isPrivateMode: Boolean,
  val shieldActive: Color,
  val shieldWarning: Color,
  val highContrast: Boolean = false,
  val reducedMotion: Boolean = false,
)

val LocalJoyExtraColors =
  staticCompositionLocalOf {
    JoyExtraColors(
      accent = Color(0xFF4F6DF5),
      textPrimary = Color(0xFF14171F),
      textSecondary = Color(0xFF565E70),
      divider = Color(0xFFE2E6F0),
      success = Color(0xFF1E8E5A),
      warning = Color(0xFFD97706),
      error = Color(0xFFCC3B4B),
      bentoCardAlt = Color(0xFFEEF1F8),
      bentoCardHighlight = Color(0xFFE4EAFA),
      isDark = false,
      isAmoled = false,
      isPrivateMode = false,
      shieldActive = Color(0xFF1E8E5A),
      shieldWarning = Color(0xFFD97706),
    )
  }

val JoyShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(JoyRadius.SmallButton),
    medium = RoundedCornerShape(JoyRadius.Card),
    large = RoundedCornerShape(JoyRadius.Dialog),
    extraLarge = RoundedCornerShape(JoyRadius.LargePanel),
  )

private data class ThemeLightSpec(
  val primary: Color,
  val onPrimary: Color = Color.White,
  val primaryContainer: Color,
  val onPrimaryContainer: Color,
  val secondary: Color,
  val secondaryContainer: Color,
  val background: Color,
  val surface: Color,
  val surfaceVariant: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val outline: Color,
  val bentoAlt: Color,
  val bentoHighlight: Color,
)

private fun lightSpecFor(themeId: JoyThemeId): ThemeLightSpec {
  return when (themeId) {
    JoyThemeId.SYSTEM_ADAPTIVE ->
      ThemeLightSpec(
        primary = Color(0xFF4F6DF5),
        primaryContainer = Color(0xFFE1E7FE),
        onPrimaryContainer = Color(0xFF10226B),
        secondary = Color(0xFF5A6B8C),
        secondaryContainer = Color(0xFFEBF0FA),
        background = Color(0xFFF5F7FB),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFE9EDF6),
        textPrimary = Color(0xFF14171F),
        textSecondary = Color(0xFF535B6E),
        outline = Color(0xFFD0D8E8),
        bentoAlt = Color(0xFFEDF1FA),
        bentoHighlight = Color(0xFFE2E8FD),
      )

    JoyThemeId.JOY_PASTEL ->
      ThemeLightSpec(
        primary = Color(0xFF6D4AFF),
        primaryContainer = Color(0xFFE7DFFF),
        onPrimaryContainer = Color(0xFF210F66),
        secondary = Color(0xFF7B6B99),
        secondaryContainer = Color(0xFFEEE8FA),
        background = Color(0xFFF6F2FC),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFECE6F7),
        textPrimary = Color(0xFF1A1625),
        textSecondary = Color(0xFF564F6B),
        outline = Color(0xFFD5CCE8),
        bentoAlt = Color(0xFFEDE6FC),
        bentoHighlight = Color(0xFFE0D4FC),
      )

    JoyThemeId.OCEAN_BLUE ->
      ThemeLightSpec(
        primary = Color(0xFF2874DF),
        primaryContainer = Color(0xFFD8E9FF),
        onPrimaryContainer = Color(0xFF0A2C5E),
        secondary = Color(0xFF4E6D94),
        secondaryContainer = Color(0xFFE4EFFC),
        background = Color(0xFFF0F6FE),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFE1ECFA),
        textPrimary = Color(0xFF121C29),
        textSecondary = Color(0xFF485C75),
        outline = Color(0xFFC7D8EE),
        bentoAlt = Color(0xFFE3EEFD),
        bentoHighlight = Color(0xFFCFE2FC),
      )

    JoyThemeId.LAVENDER_DREAM ->
      ThemeLightSpec(
        primary = Color(0xFF7C4DFF),
        primaryContainer = Color(0xFFE8DEFF),
        onPrimaryContainer = Color(0xFF270E6E),
        secondary = Color(0xFF6E5D94),
        secondaryContainer = Color(0xFFF0EAFC),
        background = Color(0xFFF4F0FD),
        surface = Color(0xFFFCFaff),
        surfaceVariant = Color(0xFFEBE4FA),
        textPrimary = Color(0xFF1D172B),
        textSecondary = Color(0xFF5B5175),
        outline = Color(0xFFD8CCF0),
        bentoAlt = Color(0xFFECE5FC),
        bentoHighlight = Color(0xFFDFD3FC),
      )

    JoyThemeId.MINT_FRESH ->
      ThemeLightSpec(
        primary = Color(0xFF1E8E5A),
        primaryContainer = Color(0xFFD2F3E2),
        onPrimaryContainer = Color(0xFF0A3822),
        secondary = Color(0xFF4D7A64),
        secondaryContainer = Color(0xFFE2F5EB),
        background = Color(0xFFF0FAF4),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFE0F2E8),
        textPrimary = Color(0xFF102119),
        textSecondary = Color(0xFF426252),
        outline = Color(0xFFC0DFCE),
        bentoAlt = Color(0xFFE2F6EB),
        bentoHighlight = Color(0xFFCDEEE0),
      )

    JoyThemeId.SAKURA_PINK ->
      ThemeLightSpec(
        primary = Color(0xFFCB4877),
        primaryContainer = Color(0xFFFFDCE8),
        onPrimaryContainer = Color(0xFF4F0E27),
        secondary = Color(0xFF8A596B),
        secondaryContainer = Color(0xFFFCE8EF),
        background = Color(0xFFFEF1F5),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFF8E2EA),
        textPrimary = Color(0xFF26121A),
        textSecondary = Color(0xFF6B4856),
        outline = Color(0xFFE8C8D4),
        bentoAlt = Color(0xFFFCE3EC),
        bentoHighlight = Color(0xFFF9D0DF),
      )

    JoyThemeId.SUNSET_ORANGE ->
      ThemeLightSpec(
        primary = Color(0xFFDC6534),
        primaryContainer = Color(0xFFFFE1D4),
        onPrimaryContainer = Color(0xFF4D1B06),
        secondary = Color(0xFF8C6252),
        secondaryContainer = Color(0xFFFDECE4),
        background = Color(0xFFFFF4EE),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFFAE6DC),
        textPrimary = Color(0xFF261712),
        textSecondary = Color(0xFF6B4F43),
        outline = Color(0xFFEAD0C3),
        bentoAlt = Color(0xFFFFE9DD),
        bentoHighlight = Color(0xFFFFD8C4),
      )

    JoyThemeId.FOREST_GREEN ->
      ThemeLightSpec(
        primary = Color(0xFF256D43),
        primaryContainer = Color(0xFFCFEAD9),
        onPrimaryContainer = Color(0xFF0A2E19),
        secondary = Color(0xFF4F705C),
        secondaryContainer = Color(0xFFDFEFE5),
        background = Color(0xFFEEF6F0),
        surface = Color(0xFFFAFCFA),
        surfaceVariant = Color(0xFFDDECE2),
        textPrimary = Color(0xFF122117),
        textSecondary = Color(0xFF445D4D),
        outline = Color(0xFFBED8C7),
        bentoAlt = Color(0xFFE1EFE6),
        bentoHighlight = Color(0xFFCBE4D4),
      )

    JoyThemeId.ARCTIC_WHITE ->
      ThemeLightSpec(
        primary = Color(0xFF0284C7),
        primaryContainer = Color(0xFFDDF2FD),
        onPrimaryContainer = Color(0xFF07324C),
        secondary = Color(0xFF64748B),
        secondaryContainer = Color(0xFFEFF4F9),
        background = Color(0xFFF8FAFC),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFEFF3F8),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF475569),
        outline = Color(0xFFD8E1EC),
        bentoAlt = Color(0xFFF1F5F9),
        bentoHighlight = Color(0xFFE0F2FE),
      )

    JoyThemeId.GRAPHITE ->
      ThemeLightSpec(
        primary = Color(0xFF475569),
        primaryContainer = Color(0xFFE2E8F0),
        onPrimaryContainer = Color(0xFF1E293B),
        secondary = Color(0xFF64748B),
        secondaryContainer = Color(0xFFEDF1F5),
        background = Color(0xFFF1F4F8),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFE5E9F0),
        textPrimary = Color(0xFF181C24),
        textSecondary = Color(0xFF525C6B),
        outline = Color(0xFFCBD5E1),
        bentoAlt = Color(0xFFE8ECF2),
        bentoHighlight = Color(0xFFDCE2EC),
      )

    JoyThemeId.ROSE_GOLD ->
      ThemeLightSpec(
        primary = Color(0xFFB76E79),
        primaryContainer = Color(0xFFF8E0DC),
        onPrimaryContainer = Color(0xFF4B2127),
        secondary = Color(0xFF8C696E),
        secondaryContainer = Color(0xFFFCEEEB),
        background = Color(0xFFFCF4F2),
        surface = Color(0xFFFFFBFA),
        surfaceVariant = Color(0xFFF5E6E3),
        textPrimary = Color(0xFF28191B),
        textSecondary = Color(0xFF6E5357),
        outline = Color(0xFFE5CECA),
        bentoAlt = Color(0xFFF8EAE7),
        bentoHighlight = Color(0xFFF3DAD5),
      )

    JoyThemeId.SOFT_BEIGE ->
      ThemeLightSpec(
        primary = Color(0xFF9E6B24),
        primaryContainer = Color(0xFFF7E6C8),
        onPrimaryContainer = Color(0xFF3E2705),
        secondary = Color(0xFF7D6C52),
        secondaryContainer = Color(0xFFF6EEDF),
        background = Color(0xFFFAF5EA),
        surface = Color(0xFFFFFDF7),
        surfaceVariant = Color(0xFFF2EADB),
        textPrimary = Color(0xFF241E14),
        textSecondary = Color(0xFF665A48),
        outline = Color(0xFFE2D6BF),
        bentoAlt = Color(0xFFF4ECDC),
        bentoHighlight = Color(0xFFEEE0C7),
      )

    JoyThemeId.MIDNIGHT_AMOLED,
    JoyThemeId.PURE_BLACK,
    JoyThemeId.CYBER_NEON ->
      ThemeLightSpec(
        primary = Color(0xFF4F6DF5),
        primaryContainer = Color(0xFFE1E7FE),
        onPrimaryContainer = Color(0xFF10226B),
        secondary = Color(0xFF5A6B8C),
        secondaryContainer = Color(0xFFEBF0FA),
        background = Color(0xFFF5F7FB),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFE9EDF6),
        textPrimary = Color(0xFF14171F),
        textSecondary = Color(0xFF535B6E),
        outline = Color(0xFFD0D8E8),
        bentoAlt = Color(0xFFEDF1FA),
        bentoHighlight = Color(0xFFE2E8FD),
      )
  }
}

private fun buildLightPalette(
  themeId: JoyThemeId,
  highContrast: Boolean,
  reducedMotion: Boolean,
): Pair<ColorScheme, JoyExtraColors> {
  val spec = lightSpecFor(themeId)
  val outlineColor = if (highContrast) spec.textPrimary.copy(alpha = 0.65f) else spec.outline
  val errorColor = Color(0xFFCC3B4B)
  val successColor = Color(0xFF1E8E5A)
  val warningColor = Color(0xFFD97706)

  val scheme =
    lightColorScheme(
      primary = spec.primary,
      onPrimary = spec.onPrimary,
      primaryContainer = spec.primaryContainer,
      onPrimaryContainer = spec.onPrimaryContainer,
      secondary = spec.secondary,
      onSecondary = Color.White,
      secondaryContainer = spec.secondaryContainer,
      onSecondaryContainer = spec.textPrimary,
      background = spec.background,
      onBackground = spec.textPrimary,
      surface = spec.surface,
      onSurface = spec.textPrimary,
      surfaceVariant = spec.surfaceVariant,
      onSurfaceVariant = spec.textSecondary,
      outline = outlineColor,
      error = errorColor,
    )

  val extra =
    JoyExtraColors(
      accent = spec.primary,
      textPrimary = spec.textPrimary,
      textSecondary = spec.textSecondary,
      divider = outlineColor.copy(alpha = 0.35f),
      success = successColor,
      warning = warningColor,
      error = errorColor,
      bentoCardAlt = spec.bentoAlt,
      bentoCardHighlight = spec.bentoHighlight,
      isDark = false,
      isAmoled = false,
      isPrivateMode = false,
      shieldActive = successColor,
      shieldWarning = warningColor,
      highContrast = highContrast,
      reducedMotion = reducedMotion,
    )
  return scheme to extra
}

private fun buildDarkPalette(
  themeId: JoyThemeId,
  amoled: Boolean,
  highContrast: Boolean,
  reducedMotion: Boolean,
): Pair<ColorScheme, JoyExtraColors> {
  val accent =
    when (themeId) {
      JoyThemeId.SYSTEM_ADAPTIVE -> Color(0xFF8AA4FF)
      JoyThemeId.JOY_PASTEL -> Color(0xFFA88BFF)
      JoyThemeId.OCEAN_BLUE -> Color(0xFF69ACFF)
      JoyThemeId.LAVENDER_DREAM -> Color(0xFFB794FF)
      JoyThemeId.MINT_FRESH -> Color(0xFF52D194)
      JoyThemeId.SAKURA_PINK -> Color(0xFFFF7AA8)
      JoyThemeId.SUNSET_ORANGE -> Color(0xFFFF986B)
      JoyThemeId.FOREST_GREEN -> Color(0xFF5AC485)
      JoyThemeId.MIDNIGHT_AMOLED -> Color(0xFF8C9EFF)
      JoyThemeId.PURE_BLACK -> Color(0xFFF1F5F9)
      JoyThemeId.ARCTIC_WHITE -> Color(0xFF5CC8FF)
      JoyThemeId.GRAPHITE -> Color(0xFF94A3B8)
      JoyThemeId.CYBER_NEON -> Color(0xFF00E5FF)
      JoyThemeId.ROSE_GOLD -> Color(0xFFE8A4AD)
      JoyThemeId.SOFT_BEIGE -> Color(0xFFE0B46B)
    }

  val isTrueAmoled = amoled || themeId.forcesAmoled

  val bg =
    when {
      isTrueAmoled -> Color(0xFF000000)
      themeId == JoyThemeId.CYBER_NEON -> Color(0xFF080B14)
      themeId == JoyThemeId.JOY_PASTEL || themeId == JoyThemeId.LAVENDER_DREAM -> Color(0xFF120F1C)
      themeId == JoyThemeId.MINT_FRESH || themeId == JoyThemeId.FOREST_GREEN -> Color(0xFF0D1712)
      themeId == JoyThemeId.SUNSET_ORANGE -> Color(0xFF1A110E)
      themeId == JoyThemeId.OCEAN_BLUE || themeId == JoyThemeId.ARCTIC_WHITE -> Color(0xFF0E141F)
      themeId == JoyThemeId.SAKURA_PINK || themeId == JoyThemeId.ROSE_GOLD -> Color(0xFF1B1015)
      themeId == JoyThemeId.SOFT_BEIGE -> Color(0xFF18140D)
      else -> Color(0xFF111318)
    }

  val surface =
    when {
      themeId == JoyThemeId.PURE_BLACK -> Color(0xFF0A0A0A)
      isTrueAmoled -> Color(0xFF0B0D14)
      themeId == JoyThemeId.CYBER_NEON -> Color(0xFF101626)
      themeId == JoyThemeId.JOY_PASTEL || themeId == JoyThemeId.LAVENDER_DREAM -> Color(0xFF1C172B)
      themeId == JoyThemeId.MINT_FRESH || themeId == JoyThemeId.FOREST_GREEN -> Color(0xFF15241C)
      themeId == JoyThemeId.SUNSET_ORANGE -> Color(0xFF261914)
      themeId == JoyThemeId.OCEAN_BLUE || themeId == JoyThemeId.ARCTIC_WHITE -> Color(0xFF161F2E)
      themeId == JoyThemeId.SAKURA_PINK || themeId == JoyThemeId.ROSE_GOLD -> Color(0xFF27171F)
      themeId == JoyThemeId.SOFT_BEIGE -> Color(0xFF231D14)
      else -> Color(0xFF1A1D24)
    }

  val surfaceVar =
    when {
      themeId == JoyThemeId.PURE_BLACK -> Color(0xFF151518)
      isTrueAmoled -> Color(0xFF141724)
      themeId == JoyThemeId.CYBER_NEON -> Color(0xFF18223A)
      themeId == JoyThemeId.JOY_PASTEL || themeId == JoyThemeId.LAVENDER_DREAM -> Color(0xFF27203B)
      themeId == JoyThemeId.MINT_FRESH || themeId == JoyThemeId.FOREST_GREEN -> Color(0xFF1E3328)
      themeId == JoyThemeId.SUNSET_ORANGE -> Color(0xFF35241D)
      themeId == JoyThemeId.OCEAN_BLUE || themeId == JoyThemeId.ARCTIC_WHITE -> Color(0xFF1F2B40)
      themeId == JoyThemeId.SAKURA_PINK || themeId == JoyThemeId.ROSE_GOLD -> Color(0xFF36202B)
      themeId == JoyThemeId.SOFT_BEIGE -> Color(0xFF31291D)
      else -> Color(0xFF242833)
    }

  val textPrimary = if (highContrast) Color(0xFFFFFFFF) else Color(0xFFF4F6FB)
  val textSecondary = if (highContrast) Color(0xFFD1D5DB) else Color(0xFFA8B0C2)
  val outlineColor = if (highContrast) Color(0xFF6B7280) else Color(0xFF323746)
  val successColor = Color(0xFF34D399)
  val warningColor = Color(0xFFFBBF24)
  val errorColor = Color(0xFFF87171)

  val scheme =
    darkColorScheme(
      primary = accent,
      onPrimary = Color(0xFF0A0D14),
      primaryContainer = surfaceVar,
      onPrimaryContainer = Color(0xFFF4F6FB),
      secondary = accent.copy(alpha = 0.85f),
      onSecondary = Color(0xFF0A0D14),
      secondaryContainer = surface,
      onSecondaryContainer = Color(0xFFE5E7EB),
      background = bg,
      onBackground = textPrimary,
      surface = surface,
      onSurface = textPrimary,
      surfaceVariant = surfaceVar,
      onSurfaceVariant = textSecondary,
      outline = outlineColor,
      error = errorColor,
    )

  val extra =
    JoyExtraColors(
      accent = accent,
      textPrimary = textPrimary,
      textSecondary = textSecondary,
      divider = outlineColor.copy(alpha = 0.45f),
      success = successColor,
      warning = warningColor,
      error = errorColor,
      bentoCardAlt = surface,
      bentoCardHighlight = surfaceVar,
      isDark = true,
      isAmoled = isTrueAmoled,
      isPrivateMode = false,
      shieldActive = successColor,
      shieldWarning = warningColor,
      highContrast = highContrast,
      reducedMotion = reducedMotion,
    )
  return scheme to extra
}

private fun buildPrivatePalette(
  highContrast: Boolean,
  reducedMotion: Boolean,
): Pair<ColorScheme, JoyExtraColors> {
  val outlineColor = if (highContrast) PrivatePalette.Primary else PrivatePalette.Outline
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
    outline = outlineColor,
    error = Color(0xFFF87171),
  ) to
    JoyExtraColors(
      accent = PrivatePalette.Primary,
      textPrimary = PrivatePalette.OnBackground,
      textSecondary = PrivatePalette.OnSurfaceVariant,
      divider = outlineColor,
      success = Color(0xFFA78BFA),
      warning = Color(0xFFFBBF24),
      error = Color(0xFFF87171),
      bentoCardAlt = PrivatePalette.Surface,
      bentoCardHighlight = PrivatePalette.SurfaceElevated,
      isDark = true,
      isAmoled = true,
      isPrivateMode = true,
      shieldActive = Color(0xFFA78BFA),
      shieldWarning = Color(0xFFFBBF24),
      highContrast = highContrast,
      reducedMotion = reducedMotion,
    )
}

@Composable
fun JoyBrowserTheme(
  themeId: JoyThemeId = JoyThemeId.SYSTEM_ADAPTIVE,
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  isPrivateMode: Boolean = false,
  fontScaleMultiplier: Float = 1.0f,
  highContrast: Boolean = false,
  reducedMotion: Boolean = false,
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val useAmoled = themeMode == ThemeMode.AMOLED || themeId.forcesAmoled
  val useDark =
    when {
      isPrivateMode -> true
      themeMode == ThemeMode.AMOLED -> true
      themeMode == ThemeMode.DARK -> true
      themeMode == ThemeMode.LIGHT && !themeId.forcesDark -> false
      themeId.forcesDark -> true
      else -> systemDark
    }

  val (colorScheme, extraColors) =
    when {
      isPrivateMode -> buildPrivatePalette(highContrast, reducedMotion)
      useDark -> buildDarkPalette(themeId, amoled = useAmoled, highContrast = highContrast, reducedMotion = reducedMotion)
      else -> buildLightPalette(themeId, highContrast = highContrast, reducedMotion = reducedMotion)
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
