package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ShortcutEntity
import com.example.ui.MainNavDestination
import com.example.ui.theme.JoyRadius
import com.example.ui.theme.JoySpacing
import com.example.ui.theme.JoyThemeId
import com.example.ui.theme.LocalJoyExtraColors
import com.example.ui.theme.ThemeMode

@Composable
fun JoyLogoMark(
  modifier: Modifier = Modifier,
  size: Dp = 36.dp,
  ringColor: Color = MaterialTheme.colorScheme.primary,
  sparkColor: Color = MaterialTheme.colorScheme.primary,
  coreColor: Color = MaterialTheme.colorScheme.primaryContainer,
) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val cx = w / 2f
    val cy = h / 2f
    val radius = w * 0.40f

    drawCircle(
      color = ringColor,
      radius = radius,
      center = Offset(cx, cy),
      style = Stroke(width = w * 0.09f, cap = StrokeCap.Round),
    )

    val outer = w * 0.28f
    val inner = w * 0.09f
    val path =
      Path().apply {
        moveTo(cx, cy - outer)
        lineTo(cx + inner, cy - inner)
        lineTo(cx + outer, cy)
        lineTo(cx + inner, cy + inner)
        lineTo(cx, cy + outer)
        lineTo(cx - inner, cy + inner)
        lineTo(cx - outer, cy)
        lineTo(cx - inner, cy - inner)
        close()
      }
    drawPath(path = path, color = sparkColor)
    drawCircle(color = coreColor, radius = w * 0.07f, center = Offset(cx, cy))
  }
}

@Composable
fun BentoCard(
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.surface,
  borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
  onClick: (() -> Unit)? = null,
  contentPadding: PaddingValues = PaddingValues(JoySpacing.LG),
  content: @Composable ColumnScope.() -> Unit,
) {
  val extra = LocalJoyExtraColors.current
  val effectiveBorder =
    if (extra.highContrast) MaterialTheme.colorScheme.outline
    else borderColor
  Surface(
    modifier = modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    shape = RoundedCornerShape(JoyRadius.Card),
    color = containerColor,
    border = BorderStroke(if (extra.highContrast) 1.5.dp else 1.dp, effectiveBorder),
    tonalElevation = if (extra.isAmoled) 0.dp else 1.dp,
  ) {
    Column(modifier = Modifier.padding(contentPadding), content = content)
  }
}

@Composable
fun JoySearchBar(
  query: String,
  onQueryChange: (String) -> Unit,
  onSubmit: (String) -> Unit,
  suggestions: List<String>,
  onSuggestionClick: (String) -> Unit,
  voiceSearchEnabled: Boolean,
  onVoiceSearchClick: () -> Unit,
  placeholder: String,
  isPrivate: Boolean = false,
  clipboardText: String? = null,
  onPasteAndGo: ((String) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    Surface(
      shape = RoundedCornerShape(JoyRadius.SearchBar),
      color = MaterialTheme.colorScheme.surface,
      border =
        BorderStroke(
          1.2.dp,
          if (isPrivate) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        ),
      tonalElevation = 2.dp,
      modifier = Modifier.fillMaxWidth().testTag("home_search_bar"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Search,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f).padding(vertical = 10.dp)) {
          if (query.isEmpty()) {
            Text(
              text = placeholder,
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle =
              MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface,
              ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank()) onSubmit(query) }),
            modifier = Modifier.fillMaxWidth().testTag("home_search_input"),
          )
        }
        if (query.isNotEmpty()) {
          IconButton(
            onClick = { onQueryChange("") },
            modifier = Modifier.testTag("clear_search_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Clear,
              contentDescription = stringResource(R.string.cd_clear_input),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }
          IconButton(
            onClick = { onSubmit(query) },
            modifier = Modifier.testTag("submit_search_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = "Search",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
        } else if (voiceSearchEnabled) {
          IconButton(
            onClick = onVoiceSearchClick,
            modifier = Modifier.testTag("voice_search_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Mic,
              contentDescription = stringResource(R.string.cd_voice_search),
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }

    // Clipboard Paste & Go suggestion banner
    if (query.isEmpty() && !clipboardText.isNullOrBlank() && onPasteAndGo != null) {
      Spacer(modifier = Modifier.height(JoySpacing.SM))
      Surface(
        shape = RoundedCornerShape(JoyRadius.SmallButton),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier =
          Modifier.fillMaxWidth()
            .clickable { onPasteAndGo(clipboardText) }
            .testTag("clipboard_paste_and_go"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
          Icon(
            imageVector = Icons.Default.ContentPaste,
            contentDescription = "Paste and Go",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Paste & Go: ${clipboardText.take(44)}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    AnimatedVisibility(visible = suggestions.isNotEmpty()) {
      Surface(
        shape = RoundedCornerShape(JoyRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
      ) {
        Column {
          suggestions.forEachIndexed { idx, suggestion ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onSuggestionClick(suggestion) }
                  .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = suggestion,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (idx < suggestions.lastIndex) {
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GoogleShortcutTile(
  shortcut: ShortcutEntity,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val (icon, tint, bg) = shortcutStyleFor(shortcut.iconKey)
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      modifier
        .clip(RoundedCornerShape(JoyRadius.SmallButton))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .padding(vertical = 8.dp, horizontal = 4.dp)
        .testTag("shortcut_tile_${shortcut.iconKey}"),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(48.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(bg),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = shortcut.title,
        tint = tint,
        modifier = Modifier.size(24.dp),
      )
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = shortcut.title,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

private fun shortcutStyleFor(iconKey: String): Triple<ImageVector, Color, Color> {
  return when (iconKey) {
    "google" -> Triple(Icons.Default.Search, Color(0xFF2563EB), Color(0xFFDBEAFE))
    "gmail" -> Triple(Icons.Default.Mail, Color(0xFFDC2626), Color(0xFFFEE2E2))
    "youtube" -> Triple(Icons.Default.PlayCircle, Color(0xFFE11D48), Color(0xFFFFE4E6))
    "maps" -> Triple(Icons.Default.Map, Color(0xFF16A34A), Color(0xFFDCFCE7))
    "drive" -> Triple(Icons.Default.Cloud, Color(0xFFD97706), Color(0xFFFEF3C7))
    "photos" -> Triple(Icons.Default.Collections, Color(0xFF0284C7), Color(0xFFE0F2FE))
    "translate" -> Triple(Icons.Default.Translate, Color(0xFF4F46E5), Color(0xFFE0E7FF))
    "calendar" -> Triple(Icons.Default.CalendarToday, Color(0xFF0D9488), Color(0xFFCCFBF1))
    "meet" -> Triple(Icons.Default.Videocam, Color(0xFF059669), Color(0xFFD1FAE5))
    "gemini" -> Triple(Icons.Default.AutoAwesome, Color(0xFF7C3AED), Color(0xFFEDE9FE))
    "news" -> Triple(Icons.Default.Newspaper, Color(0xFF475569), Color(0xFFE2E8F0))
    "play" -> Triple(Icons.Default.ShoppingBag, Color(0xFF0EA5E9), Color(0xFFE0F2FE))
    else -> Triple(Icons.Default.Language, Color(0xFF6D4AFF), Color(0xFFEDE9FE))
  }
}

@Composable
fun JoyBottomNavBar(
  currentNav: MainNavDestination,
  tabCount: Int,
  hasPrivateTabs: Boolean,
  onSelect: (MainNavDestination) -> Unit,
) {
  NavigationBar(
    containerColor = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    modifier = Modifier.navigationBarsPadding(),
  ) {
    NavigationBarItem(
      selected = currentNav == MainNavDestination.HOME,
      onClick = { onSelect(MainNavDestination.HOME) },
      icon = {
        Icon(
          if (currentNav == MainNavDestination.HOME) Icons.Filled.Home else Icons.Outlined.Home,
          contentDescription = stringResource(R.string.nav_home),
        )
      },
      label = { Text(stringResource(R.string.nav_home)) },
      modifier = Modifier.testTag("bottom_nav_home"),
    )
    NavigationBarItem(
      selected = currentNav == MainNavDestination.TABS,
      onClick = { onSelect(MainNavDestination.TABS) },
      icon = {
        BadgedBox(
          badge = {
            Badge(
              containerColor =
                if (hasPrivateTabs) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.primary,
              contentColor = Color.White,
            ) {
              Text(tabCount.toString())
            }
          }
        ) {
          Icon(
            if (currentNav == MainNavDestination.TABS) Icons.Filled.Tab else Icons.Outlined.Tab,
            contentDescription = stringResource(R.string.nav_tabs),
          )
        }
      },
      label = { Text(stringResource(R.string.nav_tabs)) },
      modifier = Modifier.testTag("bottom_nav_tabs"),
    )
    NavigationBarItem(
      selected = currentNav == MainNavDestination.BOOKMARKS,
      onClick = { onSelect(MainNavDestination.BOOKMARKS) },
      icon = {
        Icon(
          if (currentNav == MainNavDestination.BOOKMARKS) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
          contentDescription = stringResource(R.string.nav_bookmarks),
        )
      },
      label = { Text(stringResource(R.string.nav_bookmarks)) },
      modifier = Modifier.testTag("bottom_nav_bookmarks"),
    )
    NavigationBarItem(
      selected = currentNav == MainNavDestination.SETTINGS,
      onClick = { onSelect(MainNavDestination.SETTINGS) },
      icon = {
        Icon(
          if (currentNav == MainNavDestination.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
          contentDescription = stringResource(R.string.nav_settings),
        )
      },
      label = { Text(stringResource(R.string.nav_settings)) },
      modifier = Modifier.testTag("bottom_nav_settings"),
    )
  }
}

@Composable
fun JoyNavRail(
  currentNav: MainNavDestination,
  tabCount: Int,
  hasPrivateTabs: Boolean,
  onSelect: (MainNavDestination) -> Unit,
) {
  NavigationRail(
    containerColor = MaterialTheme.colorScheme.surface,
    modifier = Modifier.fillMaxHeight().statusBarsPadding().navigationBarsPadding(),
    header = {
      Box(modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)) {
        JoyLogoMark(size = 36.dp)
      }
    },
  ) {
    NavigationRailItem(
      selected = currentNav == MainNavDestination.HOME,
      onClick = { onSelect(MainNavDestination.HOME) },
      icon = {
        Icon(
          if (currentNav == MainNavDestination.HOME) Icons.Filled.Home else Icons.Outlined.Home,
          contentDescription = stringResource(R.string.nav_home),
        )
      },
      label = { Text(stringResource(R.string.nav_home)) },
    )
    NavigationRailItem(
      selected = currentNav == MainNavDestination.TABS,
      onClick = { onSelect(MainNavDestination.TABS) },
      icon = {
        BadgedBox(
          badge = {
            Badge(
              containerColor =
                if (hasPrivateTabs) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.primary,
              contentColor = Color.White,
            ) {
              Text(tabCount.toString())
            }
          }
        ) {
          Icon(
            if (currentNav == MainNavDestination.TABS) Icons.Filled.Tab else Icons.Outlined.Tab,
            contentDescription = stringResource(R.string.nav_tabs),
          )
        }
      },
      label = { Text(stringResource(R.string.nav_tabs)) },
    )
    NavigationRailItem(
      selected = currentNav == MainNavDestination.BOOKMARKS,
      onClick = { onSelect(MainNavDestination.BOOKMARKS) },
      icon = {
        Icon(
          if (currentNav == MainNavDestination.BOOKMARKS) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
          contentDescription = stringResource(R.string.nav_bookmarks),
        )
      },
      label = { Text(stringResource(R.string.nav_bookmarks)) },
    )
    NavigationRailItem(
      selected = currentNav == MainNavDestination.SETTINGS,
      onClick = { onSelect(MainNavDestination.SETTINGS) },
      icon = {
        Icon(
          if (currentNav == MainNavDestination.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
          contentDescription = stringResource(R.string.nav_settings),
        )
      },
      label = { Text(stringResource(R.string.nav_settings)) },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemeSelectorSheet(
  selectedTheme: JoyThemeId,
  selectedMode: ThemeMode,
  onSelectTheme: (JoyThemeId) -> Unit,
  onSelectMode: (ThemeMode) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 32.dp),
    ) {
      Text(
        text = "Joy Theme Engine",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "15 curated themes & 4 adaptive appearance modes. Instant live switching.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(14.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ThemeMode.entries.forEach { mode ->
          FilterChip(
            selected = selectedMode == mode,
            onClick = { onSelectMode(mode) },
            label = { Text(mode.shortLabel) },
            leadingIcon =
              if (selectedMode == mode) {
                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
              } else null,
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        JoyThemeId.entries.forEach { theme ->
          val isSelected = theme == selectedTheme
          Surface(
            shape = RoundedCornerShape(JoyRadius.Card),
            color =
              if (isSelected) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border =
              BorderStroke(
                width = if (isSelected) 2.dp else 1.dp,
                color =
                  if (isSelected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
              ),
            modifier =
              Modifier.clickable { onSelectTheme(theme) }
                .testTag("theme_option_${theme.name}"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(26.dp)
                    .clip(CircleShape)
                    .background(theme.swatchPrimary)
                    .border(2.dp, theme.swatchAccent, CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier = Modifier.size(11.dp).clip(CircleShape).background(theme.swatchAccent)
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text(
                  text = theme.displayName,
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = theme.subtitle,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}
