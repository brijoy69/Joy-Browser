package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.example.data.model.DownloadEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class FileTypeCategory {
  object Pdf : FileTypeCategory()
  object ImageType : FileTypeCategory()
  object TextType : FileTypeCategory()
  object AudioType : FileTypeCategory()
  object VideoType : FileTypeCategory()
  object Unsupported : FileTypeCategory()
}

fun detectFileTypeCategory(fileName: String, mimeType: String): FileTypeCategory {
  val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
  val mime = mimeType.lowercase(Locale.ROOT)
  return when {
    ext == "pdf" || mime.contains("pdf") -> FileTypeCategory.Pdf
    ext in listOf("png", "jpg", "jpeg", "webp", "gif", "bmp") || mime.startsWith("image/") ->
      FileTypeCategory.ImageType
    ext in listOf("txt", "json", "xml", "html", "htm", "md", "csv", "log", "js", "ts", "kt", "rs", "java", "css") ||
      mime.startsWith("text/") || mime.contains("json") || mime.contains("xml") ->
      FileTypeCategory.TextType
    ext in listOf("mp3", "wav", "ogg", "m4a", "flac", "aac") || mime.startsWith("audio/") ->
      FileTypeCategory.AudioType
    ext in listOf("mp4", "mkv", "webm", "avi", "3gp", "mov") || mime.startsWith("video/") ->
      FileTypeCategory.VideoType
    else -> FileTypeCategory.Unsupported
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileViewerScreen(
  download: DownloadEntity,
  onBack: () -> Unit,
  onRenameFile: (DownloadEntity, String) -> Unit,
  onDeleteFile: (DownloadEntity) -> Unit,
) {
  BackHandler(onBack = onBack)
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current

  val file = remember(download.filePath) {
    if (download.filePath.isNotBlank()) File(download.filePath) else null
  }
  val fileExists = remember(file) { file != null && file.exists() && file.isFile }
  val fileCategory = remember(download.fileName, download.mimeType) {
    detectFileTypeCategory(download.fileName, download.mimeType)
  }

  var showRenameDialog by remember { mutableStateOf(false) }
  var showDeleteDialog by remember { mutableStateOf(false) }
  var showInfoDialog by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = download.fileName,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = if (fileExists) formatFileSize(file!!.length()) else "File missing",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("file_viewer_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
          }
        },
        actions = {
          IconButton(onClick = { showInfoDialog = true }, modifier = Modifier.testTag("file_viewer_info")) {
            Icon(Icons.Default.Info, contentDescription = "Detail File")
          }
          if (fileExists) {
            IconButton(
              onClick = { shareFile(context, file!!) },
              modifier = Modifier.testTag("file_viewer_share"),
            ) {
              Icon(Icons.Default.Share, contentDescription = "Bagikan File")
            }
            IconButton(
              onClick = { openWithExternalApp(context, file!!, download.mimeType) },
              modifier = Modifier.testTag("file_viewer_external"),
            ) {
              Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Buka dengan Aplikasi Lain")
            }
          }
          IconButton(onClick = { showRenameDialog = true }, modifier = Modifier.testTag("file_viewer_rename")) {
            Icon(Icons.Default.Edit, contentDescription = "Ganti Nama")
          }
          IconButton(onClick = { showDeleteDialog = true }, modifier = Modifier.testTag("file_viewer_delete")) {
            Icon(Icons.Default.Delete, contentDescription = "Hapus File", tint = MaterialTheme.colorScheme.error)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .navigationBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (!fileExists || file == null) {
        Column(
          modifier = Modifier.fillMaxSize().padding(32.dp),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            Icons.Default.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(56.dp),
          )
          Spacer(modifier = Modifier.height(16.dp))
          Text(
            text = "Berkas Tidak Ditemukan",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "Berkas pada lokasi:\n${download.filePath}\nmungkin telah dipindahkan atau dihapus.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      } else {
        when (fileCategory) {
          is FileTypeCategory.Pdf -> {
            PdfRendererViewer(file = file)
          }
          is FileTypeCategory.ImageType -> {
            ImageViewerContent(file = file)
          }
          is FileTypeCategory.TextType -> {
            TextViewerContent(file = file)
          }
          is FileTypeCategory.AudioType -> {
            AudioPlayerContent(file = file, download = download)
          }
          is FileTypeCategory.VideoType -> {
            VideoPlayerContent(file = file)
          }
          is FileTypeCategory.Unsupported -> {
            UnsupportedFileContent(
              file = file,
              download = download,
              onOpenWithExternal = { openWithExternalApp(context, file, download.mimeType) },
              onShare = { shareFile(context, file) },
            )
          }
        }
      }
    }
  }

  // Rename Dialog
  if (showRenameDialog && file != null) {
    var newNameInput by remember { mutableStateOf(download.fileName) }
    AlertDialog(
      onDismissRequest = { showRenameDialog = false },
      title = { Text("Ganti Nama Berkas") },
      text = {
        OutlinedTextField(
          value = newNameInput,
          onValueChange = { newNameInput = it },
          label = { Text("Nama Baru") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("rename_file_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val trimmed = newNameInput.trim()
            if (trimmed.isNotBlank() && trimmed != download.fileName) {
              onRenameFile(download, trimmed)
            }
            showRenameDialog = false
          },
          enabled = newNameInput.trim().isNotBlank(),
          modifier = Modifier.testTag("rename_file_confirm"),
        ) {
          Text("Simpan")
        }
      },
      dismissButton = {
        TextButton(onClick = { showRenameDialog = false }) {
          Text("Batal")
        }
      },
    )
  }

  // Delete Dialog
  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text("Hapus Berkas Ini?") },
      text = {
        Text("Berkas '${download.fileName}' akan dihapus secara permanen dari penyimpanan perangkat.")
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteFile(download)
            showDeleteDialog = false
            onBack()
          },
          colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
          ),
          modifier = Modifier.testTag("delete_file_confirm"),
        ) {
          Text("Hapus Permanen")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) {
          Text("Batal")
        }
      },
    )
  }

  // Info Dialog
  if (showInfoDialog) {
    val formatter = remember { SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale.getDefault()) }
    AlertDialog(
      onDismissRequest = { showInfoDialog = false },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Informasi Berkas")
        }
      },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          InfoRow("Nama File", download.fileName)
          InfoRow("Ukuran", if (file != null && file.exists()) formatFileSize(file.length()) else "${download.totalBytes} B")
          InfoRow("Tipe MIME", download.mimeType.ifBlank { "application/octet-stream" })
          InfoRow("Lokasi", download.filePath)
          if (!download.sha256Hash.isNullOrBlank()) {
            Column {
              Text("SHA-256 Checksum", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = download.sha256Hash ?: "",
                  style = MaterialTheme.typography.bodySmall,
                  fontFamily = FontFamily.Monospace,
                  fontSize = 11.sp,
                  modifier = Modifier.weight(1f),
                )
                IconButton(onClick = {
                  clipboard.setText(AnnotatedString(download.sha256Hash ?: ""))
                  Toast.makeText(context, "SHA-256 disalin!", Toast.LENGTH_SHORT).show()
                }) {
                  Icon(Icons.Default.ContentCopy, contentDescription = "Salin Hash", modifier = Modifier.size(16.dp))
                }
              }
            }
          }
          if (!download.safetyStatusLabel.isNullOrBlank()) {
            InfoRow("Status Keamanan", download.safetyStatusLabel ?: "Verified")
          }
          if (file != null && file.exists()) {
            InfoRow("Terakhir Diubah", formatter.format(Date(file.lastModified())))
          }
        }
      },
      confirmButton = {
        Button(onClick = { showInfoDialog = false }) {
          Text("Tutup")
        }
      },
    )
  }
}

@Composable
private fun InfoRow(label: String, value: String) {
  Column {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

/**
 * Built-in native Android PDF Renderer with page navigation.
 */
@Composable
fun PdfRendererViewer(file: File) {
  val context = LocalContext.current
  var currentPageIndex by remember { mutableIntStateOf(0) }
  var totalPages by remember { mutableIntStateOf(0) }
  var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var isLoadingPage by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  val coroutineScope = rememberCoroutineScope()

  DisposableEffect(file) {
    var pfd: ParcelFileDescriptor? = null
    var renderer: PdfRenderer? = null

    try {
      pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
      renderer = PdfRenderer(pfd)
      totalPages = renderer.pageCount

      fun loadPage(index: Int) {
        if (index in 0 until (renderer?.pageCount ?: 0)) {
          isLoadingPage = true
          coroutineScope.launch(Dispatchers.IO) {
            try {
              val page = renderer!!.openPage(index)
              // Render page bitmap scaled for high-DPI display
              val width = page.width * 2
              val height = page.height * 2
              val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
              page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
              page.close()
              withContext(Dispatchers.Main) {
                currentBitmap = bitmap
                isLoadingPage = false
              }
            } catch (e: Exception) {
              withContext(Dispatchers.Main) {
                errorMessage = "Gagal memuat halaman: ${e.message}"
                isLoadingPage = false
              }
            }
          }
        }
      }

      loadPage(currentPageIndex)
    } catch (e: Exception) {
      errorMessage = "Berkas PDF tidak dapat dibuka: ${e.message}"
    }

    onDispose {
      try {
        renderer?.close()
        pfd?.close()
      } catch (_: Exception) {}
    }
  }

  LaunchedEffect(currentPageIndex) {
    if (totalPages > 0) {
      try {
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        val page = renderer.openPage(currentPageIndex)
        val width = page.width * 2
        val height = page.height * 2
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        page.close()
        renderer.close()
        pfd.close()
        currentBitmap = bitmap
        isLoadingPage = false
      } catch (e: Exception) {
        errorMessage = e.message
      }
    }
  }

  Column(
    modifier = Modifier.fillMaxSize(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Navigation bar for PDF pages
    Surface(
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      shape = RoundedCornerShape(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { if (currentPageIndex > 0) currentPageIndex-- },
          enabled = currentPageIndex > 0,
        ) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Halaman Sebelumnya")
        }

        Text(
          text = if (totalPages > 0) "Halaman ${currentPageIndex + 1} dari $totalPages" else "Memuat...",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )

        IconButton(
          onClick = { if (currentPageIndex < totalPages - 1) currentPageIndex++ },
          enabled = currentPageIndex < totalPages - 1,
        ) {
          Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Halaman Berikutnya")
        }
      }
    }

    // Page Content Box
    Box(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .padding(8.dp)
          .verticalScroll(rememberScrollState()),
      contentAlignment = Alignment.Center,
    ) {
      when {
        errorMessage != null -> {
          Text(
            text = errorMessage ?: "Terjadi kesalahan",
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(16.dp),
          )
        }
        isLoadingPage -> {
          CircularProgressIndicator()
        }
        currentBitmap != null -> {
          Image(
            bitmap = currentBitmap!!.asImageBitmap(),
            contentDescription = "Halaman PDF ${currentPageIndex + 1}",
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(8.dp)),
          )
        }
      }
    }
  }
}

@Composable
fun ImageViewerContent(file: File) {
  var bitmap by remember { mutableStateOf<Bitmap?>(null) }
  var loadError by remember { mutableStateOf(false) }

  LaunchedEffect(file) {
    withContext(Dispatchers.IO) {
      try {
        bitmap = BitmapFactory.decodeFile(file.absolutePath)
        loadError = bitmap == null
      } catch (e: Exception) {
        loadError = true
      }
    }
  }

  Box(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    contentAlignment = Alignment.Center,
  ) {
    when {
      loadError -> {
        Text("Gagal memuat gambar", color = MaterialTheme.colorScheme.error)
      }
      bitmap != null -> {
        Image(
          bitmap = bitmap!!.asImageBitmap(),
          contentDescription = file.name,
          modifier =
            Modifier.fillMaxSize()
              .clip(RoundedCornerShape(12.dp)),
        )
      }
      else -> {
        CircularProgressIndicator()
      }
    }
  }
}

@Composable
fun TextViewerContent(file: File) {
  var content by remember { mutableStateOf<String?>(null) }
  val clipboard = LocalClipboardManager.current
  val context = LocalContext.current

  LaunchedEffect(file) {
    withContext(Dispatchers.IO) {
      try {
        // Read up to 500 KB to avoid OutOfMemory
        val maxBytes = 500 * 1024
        val bytes = file.inputStream().use { it.readNBytes(maxBytes) }
        content = String(bytes, Charsets.UTF_8)
      } catch (e: Exception) {
        content = "Gagal membaca berkas: ${e.message}"
      }
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.End,
    ) {
      TextButton(
        onClick = {
          content?.let {
            clipboard.setText(AnnotatedString(it))
            Toast.makeText(context, "Teks disalin ke papan klip", Toast.LENGTH_SHORT).show()
          }
        },
      ) {
        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Salin Teks")
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
      modifier =
        Modifier.fillMaxSize()
          .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .horizontalScroll(rememberScrollState())
            .padding(16.dp),
      ) {
        if (content == null) {
          CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        } else {
          Text(
            text = content ?: "",
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
  }
}

@Composable
fun AudioPlayerContent(file: File, download: DownloadEntity) {
  var isPlaying by remember { mutableStateOf(false) }
  var durationMs by remember { mutableIntStateOf(0) }
  var currentPositionMs by remember { mutableIntStateOf(0) }
  var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

  DisposableEffect(file) {
    val player = MediaPlayer().apply {
      setDataSource(file.absolutePath)
      prepare()
      setOnCompletionListener {
        isPlaying = false
        currentPositionMs = 0
      }
    }
    mediaPlayer = player
    durationMs = player.duration

    onDispose {
      player.stop()
      player.release()
    }
  }

  LaunchedEffect(isPlaying) {
    while (isPlaying && mediaPlayer != null) {
      currentPositionMs = mediaPlayer?.currentPosition ?: 0
      kotlinx.coroutines.delay(500)
    }
  }

  Column(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primaryContainer,
      modifier = Modifier.size(96.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          Icons.Default.Audiotrack,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(48.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(20.dp))

    Text(
      text = download.fileName,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
    )

    Spacer(modifier = Modifier.height(6.dp))

    Text(
      text = "${formatDuration(currentPositionMs)} / ${formatDuration(durationMs)}",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(20.dp))

    val progress = if (durationMs > 0) currentPositionMs.toFloat() / durationMs.toFloat() else 0f
    LinearProgressIndicator(
      progress = { progress.coerceIn(0f, 1f) },
      modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
    )

    Spacer(modifier = Modifier.height(24.dp))

    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(64.dp),
    ) {
      IconButton(
        onClick = {
          if (isPlaying) {
            mediaPlayer?.pause()
            isPlaying = false
          } else {
            mediaPlayer?.start()
            isPlaying = true
          }
        },
      ) {
        Icon(
          if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
          contentDescription = if (isPlaying) "Jeda" else "Putar",
          tint = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.size(32.dp),
        )
      }
    }
  }
}

@Composable
fun VideoPlayerContent(file: File) {
  val context = LocalContext.current

  Box(
    modifier = Modifier.fillMaxSize().background(Color.Black),
    contentAlignment = Alignment.Center,
  ) {
    AndroidView(
      factory = { ctx ->
        VideoView(ctx).apply {
          val mediaController = MediaController(ctx)
          mediaController.setAnchorView(this)
          setMediaController(mediaController)
          setVideoPath(file.absolutePath)
          setOnPreparedListener { start() }
        }
      },
      modifier = Modifier.fillMaxSize(),
    )
  }
}

@Composable
fun UnsupportedFileContent(
  file: File,
  download: DownloadEntity,
  onOpenWithExternal: () -> Unit,
  onShare: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.secondaryContainer,
      modifier = Modifier.size(80.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          Icons.Default.Description,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.size(40.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Text(
      text = download.fileName,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = "Format berkas ini tidak dapat dipratinjau langsung di dalam Joy Browser. Anda dapat membukanya menggunakan aplikasi sistem yang sesuai.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )

    Spacer(modifier = Modifier.height(24.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Button(
        onClick = onOpenWithExternal,
        modifier = Modifier.weight(1f).height(48.dp),
      ) {
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Buka dengan Sistem")
      }

      OutlinedButton(
        onClick = onShare,
        modifier = Modifier.weight(1f).height(48.dp),
      ) {
        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Bagikan")
      }
    }
  }
}

private fun formatDuration(ms: Int): String {
  val totalSec = ms / 1000
  val min = totalSec / 60
  val sec = totalSec % 60
  return String.format(Locale.ROOT, "%02d:%02d", min, sec)
}

private fun formatFileSize(bytes: Long): String {
  if (bytes <= 0) return "0 B"
  val units = arrayOf("B", "KB", "MB", "GB")
  var size = bytes.toDouble()
  var unitIdx = 0
  while (size >= 1024 && unitIdx < units.size - 1) {
    size /= 1024
    unitIdx++
  }
  return String.format(Locale.ROOT, "%.1f %s", size, units[unitIdx])
}

private fun shareFile(context: Context, file: File) {
  try {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "*/*"
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Bagikan Berkas"))
  } catch (e: Exception) {
    Toast.makeText(context, "Gagal membagikan berkas: ${e.message}", Toast.LENGTH_SHORT).show()
  }
}

private fun openWithExternalApp(context: Context, file: File, mimeType: String) {
  try {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, mimeType.ifBlank { "*/*" })
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(Intent.createChooser(intent, "Buka dengan..."))
  } catch (e: Exception) {
    Toast.makeText(context, "Tidak ada aplikasi yang dapat membuka berkas ini.", Toast.LENGTH_SHORT).show()
  }
}
