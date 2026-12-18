package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebView
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.repository.BrowserSettings
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.launch

@Composable
fun FloatingToolboxFab(
  settings: BrowserSettings,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isAnyEcoActive =
    settings.dataSaverEnabled || settings.batterySaverEnabled || settings.theaterModeEnabled

  val infiniteTransition = rememberInfiniteTransition(label = "fabGlow")
  val pulseScale by
    infiniteTransition.animateFloat(
      initialValue = 1f,
      targetValue = if (isAnyEcoActive) 1.08f else 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(1200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "fabPulse",
    )

  Surface(
    shape = CircleShape,
    color =
      if (isAnyEcoActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f)
      else MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
    tonalElevation = 6.dp,
    shadowElevation = 8.dp,
    border =
      BorderStroke(
        width = if (isAnyEcoActive) 1.5.dp else 1.dp,
        color =
          if (isAnyEcoActive) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
      ),
    modifier =
      modifier
        .size(48.dp)
        .scale(pulseScale)
        .clickable(onClick = onClick)
        .testTag("floating_toolbox_fab"),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = if (isAnyEcoActive) Icons.Default.Bolt else Icons.Default.Build,
        contentDescription = "Buka Kotak Alat Pintasan",
        tint =
          if (isAnyEcoActive) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(22.dp),
      )

      if (isAnyEcoActive) {
        Box(
          modifier =
            Modifier.size(8.dp)
              .align(Alignment.TopEnd)
              .padding(top = 2.dp, end = 2.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary),
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatingToolboxSheet(
  settings: BrowserSettings,
  currentUrl: String,
  isDesktopMode: Boolean,
  onDismiss: () -> Unit,
  onToggleDataSaver: () -> Unit,
  onBoostRam: () -> Unit,
  onCleanStorageCache: () -> Unit,
  onToggleBatterySaver: () -> Unit,
  onToggleTheaterMode: () -> Unit,
  onToggleBackgroundAudio: () -> Unit,
  onActivateGameMode: () -> Unit,
  onToggleDesktopMode: () -> Unit,
  onToggleEyeComfort: () -> Unit,
  onFindInPage: () -> Unit,
  onTakeScreenshot: () -> Unit,
  onTranslatePage: () -> Unit,
  onCopyPageLink: () -> Unit,
  onEnterPip: () -> Unit = {},
  onOpenReaderMode: () -> Unit = {},

) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showScreenRecordDialog by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 32.dp)
          .verticalScroll(rememberScrollState()),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(36.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                Icons.Default.Build,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              "Kotak Alat Pintasan",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              "Akselerasi, penghemat daya & kontrol cepat",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "Tutup")
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // --- SECTION 1: MODE HEMAT & PERFORMA ---
      Text(
        "MODE HEMAT & PERFORMA",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.primary,
      )
      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Hemat Data
        ToolboxBentoCard(
          icon = Icons.Default.Bolt,
          title = "Hemat Data",
          subtitle = if (settings.dataSaverEnabled) "Aktif (Blokir Gambar)" else "Hemat kuota seluler",
          isActive = settings.dataSaverEnabled,
          onClick = onToggleDataSaver,
          modifier = Modifier.weight(1f),
        )

        // Hemat Baterai
        ToolboxBentoCard(
          icon = Icons.Default.BatteryChargingFull,
          title = "Hemat Baterai",
          subtitle = if (settings.batterySaverEnabled) "Aktif (Kunci 60Hz)" else "Optimasi konsumsi daya",
          isActive = settings.batterySaverEnabled,
          onClick = onToggleBatterySaver,
          modifier = Modifier.weight(1f),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Hemat RAM
        ToolboxBentoCard(
          icon = Icons.Default.Speed,
          title = "Hemat RAM",
          subtitle = "Hibernasi tab idle",
          isActive = false,
          actionLabel = "Boost",
          onClick = onBoostRam,
          modifier = Modifier.weight(1f),
        )

        // Hemat Ruang
        ToolboxBentoCard(
          icon = Icons.Default.DeleteSweep,
          title = "Hemat Ruang",
          subtitle = "Bersihkan cache web",
          isActive = false,
          actionLabel = "Bersihkan",
          onClick = onCleanStorageCache,
          modifier = Modifier.weight(1f),
        )
      }

      Spacer(modifier = Modifier.height(18.dp))

      // --- SECTION 2: MEDIA, MUSIK & GAME ---
      Text(
        "MEDIA, MUSIK & GAME",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.secondary,
      )
      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Screenshot
        ToolboxBentoCard(
          icon = Icons.Default.CameraAlt,
          title = "Screenshot",
          subtitle = "Tangkap halaman web",
          isActive = false,
          actionLabel = "Ambil",
          onClick = {
            onDismiss()
            onTakeScreenshot()
          },
          modifier = Modifier.weight(1f),
        )

        // Screen Record Helper
        ToolboxBentoCard(
          icon = Icons.Default.Videocam,
          title = "Rekam Layar",
          subtitle = "Perekam layar video",
          isActive = false,
          actionLabel = "Panduan",
          onClick = { showScreenRecordDialog = true },
          modifier = Modifier.weight(1f),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Audio Latar
        ToolboxBentoCard(
          icon = Icons.Default.Headphones,
          title = "Audio Latar",
          subtitle = if (settings.backgroundAudioEnabled) "Musik tetap nyala" else "Jeda saat ganti tab",
          isActive = settings.backgroundAudioEnabled,
          onClick = onToggleBackgroundAudio,
          modifier = Modifier.weight(1f),
        )

        // Mode Teater (Nonton)
        ToolboxBentoCard(
          icon = Icons.Default.Movie,
          title = "Mode Teater",
          subtitle = if (settings.theaterModeEnabled) "Layar selalu nyala" else "Nonton bebas mati",
          isActive = settings.theaterModeEnabled,
          onClick = onToggleTheaterMode,
          modifier = Modifier.weight(1f),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Video PiP (Picture-in-Picture)
        ToolboxBentoCard(
          icon = Icons.Default.PictureInPictureAlt,
          title = "Video PiP",
          subtitle = "Jendela video mengambang",
          isActive = false,
          actionLabel = "PiP",
          onClick = {
            onDismiss()
            onEnterPip()
          },
          modifier = Modifier.weight(1f),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Mode Game (180Hz Boost)
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onActivateGameMode),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(12.dp),
        ) {
          Icon(
            Icons.Default.SportsEsports,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(24.dp),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "Mode Game (Boost 180Hz)",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              "Buka refresh rate panel maksimal hingga 180Hz untuk gaming tanpa lag.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TextButton(onClick = onActivateGameMode) {
            Text("Aktifkan")
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      // --- SECTION 3: PINTASAN BROWSING CEPAT ---
      Text(
        "PINTASAN BROWSING",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.primary,
      )
      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = false,
          onClick = {
            onDismiss()
            onOpenReaderMode()
          },
          label = { Text("Mode Baca") },
          leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp)) },
        )



        FilterChip(
          selected = false,
          onClick = {
            onDismiss()
            onFindInPage()
          },
          label = { Text("Cari di Halaman") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
        )

        FilterChip(
          selected = isDesktopMode,
          onClick = onToggleDesktopMode,
          label = { Text(if (isDesktopMode) "Situs Desktop (Aktif)" else "Situs Desktop") },
          leadingIcon = { Icon(Icons.Default.DesktopWindows, contentDescription = null, modifier = Modifier.size(16.dp)) },
        )

        FilterChip(
          selected = settings.eyeComfortEnabled,
          onClick = onToggleEyeComfort,
          label = { Text("Pelindung Mata") },
          leadingIcon = { Icon(Icons.Default.WbTwilight, contentDescription = null, modifier = Modifier.size(16.dp)) },
        )

        FilterChip(
          selected = false,
          onClick = {
            onDismiss()
            onTranslatePage()
          },
          label = { Text("Terjemahkan") },
          leadingIcon = { Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(16.dp)) },
        )

        FilterChip(
          selected = false,
          onClick = {
            onDismiss()
            onCopyPageLink()
          },
          label = { Text("Salin Link") },
          leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)) },
        )
      }
    }
  }

  if (showScreenRecordDialog) {
    AlertDialog(
      onDismissRequest = { showScreenRecordDialog = false },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Perekaman Layar (Screen Record)")
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "Untuk kualitas rekam terbaik tanpa beban memori pada browser, gunakan fitur Perekam Layar bawaan Android:",
            style = MaterialTheme.typography.bodyMedium,
          )
          Text(
            "1. Geser ke bawah dari bagian atas layar untuk membuka panel Quick Settings.\n" +
              "2. Pilih ikon 'Perekaman Layar' (Screen Record).\n" +
              "3. Pilih opsi Rekam Audio Perangkat untuk menangkap suara musik atau game.\n" +
              "4. Rekaman akan tersimpan langsung di Galeri Anda.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = { showScreenRecordDialog = false },
        ) {
          Text("Mengerti")
        }
      },
    )
  }
}

@Composable
private fun ToolboxBentoCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  isActive: Boolean,
  actionLabel: String? = null,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color =
      if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    border =
      BorderStroke(
        1.dp,
        if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
      ),
    modifier = modifier.height(82.dp).clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          icon,
          contentDescription = null,
          tint =
            if (isActive) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
        if (actionLabel != null) {
          Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
          ) {
            Text(
              text = actionLabel,
              style = MaterialTheme.typography.labelSmall,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        } else if (isActive) {
          Box(
            modifier =
              Modifier.size(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
          )
        }
      }

      Column {
        Text(
          title,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
        )
        Text(
          subtitle,
          style = MaterialTheme.typography.labelSmall,
          fontSize = 10.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

/**
 * Helper to capture a screenshot of the active WebView and trigger Android share sheet.
 */
fun captureAndShareWebView(context: Context, webView: WebView) {
  try {
    if (webView.width <= 0 || webView.height <= 0) {
      Toast.makeText(context, "Halaman belum siap diambil gambarnya", Toast.LENGTH_SHORT).show()
      return
    }

    val bitmap = Bitmap.createBitmap(webView.width, webView.height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    webView.draw(canvas)

    val dir = File(context.cacheDir, "screenshots").apply { mkdirs() }
    val file = File(dir, "joy_screenshot_${System.currentTimeMillis()}.png")
    FileOutputStream(file).use { out ->
      bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
    }

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }

    val chooser = Intent.createChooser(shareIntent, "Bagikan Tangkapan Layar").apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
    Toast.makeText(context, "Tangkapan layar berhasil diambil!", Toast.LENGTH_SHORT).show()
  } catch (e: Exception) {
    Toast.makeText(context, "Gagal mengambil screenshot: ${e.message}", Toast.LENGTH_SHORT).show()
  }
}
