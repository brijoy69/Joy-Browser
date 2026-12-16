package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class JoyThemeId(
  val displayName: String,
  val subtitle: String,
  val swatchPrimary: Color,
  val swatchAccent: Color,
) {
  LAVENDER("Lavender", "Soft Lavender · Purple", Color(0xFFF3EEFC), Color(0xFF6D4AFF)),
  MINT("Mint", "Soft Mint · Green", Color(0xFFEEFAF3), Color(0xFF1E8E5A)),
  PEACH("Peach", "Soft Peach · Orange", Color(0xFFFFF2EA), Color(0xFFDC6534)),
  SKY_BLUE("Sky Blue", "Soft Blue · Blue", Color(0xFFEDF5FE), Color(0xFF2874DF)),
  ROSE("Rose", "Soft Pink · Rose", Color(0xFFFDF0F5), Color(0xFFCB4877)),
  LEMON("Lemon", "Soft Yellow · Amber", Color(0xFFFEF8E6), Color(0xFFBC800C)),
  AQUA("Aqua", "Soft Cyan · Teal", Color(0xFFECFAFA), Color(0xFF108A97)),
  CLOUD("Cloud", "Soft Gray · Slate", Color(0xFFF3F4F7), Color(0xFF4B596C)),
  AMOLED("AMOLED", "Pure Black · Adaptive", Color(0xFF000000), Color(0xFF8C9EFF)),
}

enum class ThemeMode(val label: String) {
  SYSTEM("System Default"),
  LIGHT("Light Mode"),
  DARK("Dark Mode"),
}

// Private mode dedicated AMOLED + Muted Violet palette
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
