package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object JoySpacing {
  val XS = 4.dp
  val SM = 8.dp
  val MD = 12.dp
  val LG = 16.dp
  val XL = 24.dp
  val XXL = 32.dp
  val Section = 40.dp
}

object JoyRadius {
  val SmallButton = 12.dp
  val SearchBar = 20.dp
  val Card = 20.dp
  val Dialog = 24.dp
  val LargePanel = 28.dp
}

enum class JoyThemeId(
  val displayName: String,
  val subtitle: String,
  val swatchPrimary: Color,
  val swatchAccent: Color,
  val swatchSurface: Color,
  val forcesDark: Boolean = false,
  val forcesAmoled: Boolean = false,
) {
  SYSTEM_ADAPTIVE(
    displayName = "System Adaptive",
    subtitle = "Auto · Follow Android",
    swatchPrimary = Color(0xFFF3F4F8),
    swatchAccent = Color(0xFF4F6DF5),
    swatchSurface = Color(0xFFFFFFFF),
  ),
  JOY_PASTEL(
    displayName = "Joy Pastel",
    subtitle = "Soft Pastel · Lavender",
    swatchPrimary = Color(0xFFF6F2FC),
    swatchAccent = Color(0xFF6D4AFF),
    swatchSurface = Color(0xFFFFFFFF),
  ),
  OCEAN_BLUE(
    displayName = "Ocean Blue",
    subtitle = "Fresh Marine · Blue",
    swatchPrimary = Color(0xFFEDF5FE),
    swatchAccent = Color(0xFF2874DF),
    swatchSurface = Color(0xFFFFFFFF),
  ),
  LAVENDER_DREAM(
    displayName = "Lavender Dream",
    subtitle = "Pastel Violet · Indigo",
    swatchPrimary = Color(0xFFF2EEFD),
    swatchAccent = Color(0xFF7C4DFF),
    swatchSurface = Color(0xFFFAF8FF),
  ),
  MINT_FRESH(
    displayName = "Mint Fresh",
    subtitle = "Soft Mint · Emerald",
    swatchPrimary = Color(0xFFEEFAF3),
    swatchAccent = Color(0xFF1E8E5A),
    swatchSurface = Color(0xFFFFFFFF),
  ),
  SAKURA_PINK(
    displayName = "Sakura Pink",
    subtitle = "Blossom · Soft Pink",
    swatchPrimary = Color(0xFFFDF0F5),
    swatchAccent = Color(0xFFCB4877),
    swatchSurface = Color(0xFFFFFFFF),
  ),
  SUNSET_ORANGE(
    displayName = "Sunset Orange",
    subtitle = "Warm Coral · Orange",
    swatchPrimary = Color(0xFFFFF2EA),
    swatchAccent = Color(0xFFDC6534),
    swatchSurface = Color(0xFFFFFFFF),
  ),
  FOREST_GREEN(
    displayName = "Forest Green",
    subtitle = "Botanical · Deep Pine",
    swatchPrimary = Color(0xFFECF6EF),
    swatchAccent = Color(0xFF256D43),
    swatchSurface = Color(0xFFF8FBF9),
  ),
  MIDNIGHT_AMOLED(
    displayName = "Midnight AMOLED",
    subtitle = "Deep Indigo · AMOLED",
    swatchPrimary = Color(0xFF000000),
    swatchAccent = Color(0xFF8C9EFF),
    swatchSurface = Color(0xFF0B0D18),
    forcesDark = true,
    forcesAmoled = true,
  ),
  PURE_BLACK(
    displayName = "Pure Black",
    subtitle = "True #000000 · Contrast",
    swatchPrimary = Color(0xFF000000),
    swatchAccent = Color(0xFFE2E8F0),
    swatchSurface = Color(0xFF0A0A0A),
    forcesDark = true,
    forcesAmoled = true,
  ),
  ARCTIC_WHITE(
    displayName = "Arctic White",
    subtitle = "Crisp Minimal · Ice",
    swatchPrimary = Color(0xFFF8FAFC),
    swatchAccent = Color(0xFF0284C7),
    swatchSurface = Color(0xFFFFFFFF),
  ),
  GRAPHITE(
    displayName = "Graphite",
    subtitle = "Neutral Slate · Charcoal",
    swatchPrimary = Color(0xFFECEFF4),
    swatchAccent = Color(0xFF475569),
    swatchSurface = Color(0xFFFFFFFF),
  ),
  CYBER_NEON(
    displayName = "Cyber Neon",
    subtitle = "Electric Cyan · Neon",
    swatchPrimary = Color(0xFF080B14),
    swatchAccent = Color(0xFF00E5FF),
    swatchSurface = Color(0xFF101626),
    forcesDark = true,
  ),
  ROSE_GOLD(
    displayName = "Rose Gold",
    subtitle = "Warm Copper · Blush",
    swatchPrimary = Color(0xFFFCF2F0),
    swatchAccent = Color(0xFFB76E79),
    swatchSurface = Color(0xFFFFFBFA),
  ),
  SOFT_BEIGE(
    displayName = "Soft Beige",
    subtitle = "Warm Paper · Sand",
    swatchPrimary = Color(0xFFFAF5EA),
    swatchAccent = Color(0xFF9E6B24),
    swatchSurface = Color(0xFFFFFDF7),
  ),
}

enum class ThemeMode(val label: String, val shortLabel: String) {
  SYSTEM("System Adaptive", "Auto"),
  LIGHT("Always Light", "Light"),
  DARK("Always Dark", "Dark"),
  AMOLED("AMOLED Black", "AMOLED"),
}

// Private mode dedicated Dark Graphite + Purple Accent palette
object PrivatePalette {
  val Background = Color(0xFF07050E)
  val Surface = Color(0xFF120E1F)
  val SurfaceElevated = Color(0xFF1B1630)
  val Primary = Color(0xFFA78BFA)
  val OnPrimary = Color(0xFF1A0F38)
  val PrimaryContainer = Color(0xFF2D2252)
  val OnPrimaryContainer = Color(0xFFEDE9FE)
  val Secondary = Color(0xFFC4B5FD)
  val OnBackground = Color(0xFFF3F0FF)
  val OnSurfaceVariant = Color(0xFFB5ACCF)
  val Outline = Color(0xFF31284F)
}
