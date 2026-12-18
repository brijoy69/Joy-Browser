package com.example.ui.screens

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

enum class ReaderTheme(val label: String, val bg: Color, val text: Color) {
  LIGHT("Terang", Color(0xFFFBFBFB), Color(0xFF1E1E1E)),
  SEPIA("Sepia", Color(0xFFF7EFE2), Color(0xFF433422)),
  NIGHT("Malam", Color(0xFF181818), Color(0xFFE2E2E2)),
}

data class ReaderArticleData(
  val title: String,
  val domain: String,
  val url: String,
  val paragraphs: List<String>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderModeScreen(
  article: ReaderArticleData,
  onClose: () -> Unit,
) {
  BackHandler(onBack = onClose)
  val context = LocalContext.current

  var readerTheme by remember { mutableStateOf(ReaderTheme.SEPIA) }
  var fontSizeSp by remember { mutableFloatStateOf(17f) }
  var useSerifFont by remember { mutableStateOf(true) }

  // TTS State
  var ttsInstance by remember { mutableStateOf<TextToSpeech?>(null) }
  var isTtsPlaying by remember { mutableStateOf(false) }
  var isTtsReady by remember { mutableStateOf(false) }
  var currentSpeakingIndex by remember { mutableIntStateOf(-1) }

  DisposableEffect(context) {
    var textToSpeech: TextToSpeech? = null
    textToSpeech = TextToSpeech(context) { status ->
      if (status == TextToSpeech.SUCCESS) {
        val result = textToSpeech?.setLanguage(Locale("id", "ID"))
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
          textToSpeech?.language = Locale.US
        }
        isTtsReady = true
      }
    }

    textToSpeech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
      override fun onStart(utteranceId: String?) {
        isTtsPlaying = true
      }

      override fun onDone(utteranceId: String?) {
        val nextIdx = utteranceId?.toIntOrNull()?.plus(1) ?: -1
        if (nextIdx in article.paragraphs.indices) {
          currentSpeakingIndex = nextIdx
          textToSpeech?.speak(
            article.paragraphs[nextIdx],
            TextToSpeech.QUEUE_FLUSH,
            null,
            nextIdx.toString(),
          )
        } else {
          isTtsPlaying = false
          currentSpeakingIndex = -1
        }
      }

      @Deprecated("Deprecated in Java")
      override fun onError(utteranceId: String?) {
        isTtsPlaying = false
        currentSpeakingIndex = -1
      }
    })

    ttsInstance = textToSpeech

    onDispose {
      textToSpeech.stop()
      textToSpeech.shutdown()
    }
  }

  fun toggleTts() {
    val tts = ttsInstance ?: return
    if (isTtsPlaying) {
      tts.stop()
      isTtsPlaying = false
    } else {
      val startIdx = if (currentSpeakingIndex >= 0) currentSpeakingIndex else 0
      if (startIdx in article.paragraphs.indices) {
        currentSpeakingIndex = startIdx
        isTtsPlaying = true
        tts.speak(
          article.paragraphs[startIdx],
          TextToSpeech.QUEUE_FLUSH,
          null,
          startIdx.toString(),
        )
      } else if (article.paragraphs.isNotEmpty()) {
        currentSpeakingIndex = 0
        isTtsPlaying = true
        tts.speak(
          article.paragraphs[0],
          TextToSpeech.QUEUE_FLUSH,
          null,
          "0",
        )
      }
    }
  }

  fun stopTts() {
    ttsInstance?.stop()
    isTtsPlaying = false
    currentSpeakingIndex = -1
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "Mode Baca Cerdas",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        },
        navigationIcon = {
          IconButton(onClick = onClose, modifier = Modifier.testTag("reader_mode_close")) {
            Icon(Icons.Default.Close, contentDescription = "Tutup Mode Baca")
          }
        },
        actions = {
          // TTS Play/Pause Button
          IconButton(
            onClick = { toggleTts() },
            enabled = isTtsReady && article.paragraphs.isNotEmpty(),
            modifier = Modifier.testTag("reader_mode_tts_toggle"),
          ) {
            Icon(
              imageVector = if (isTtsPlaying) Icons.Default.Pause else Icons.AutoMirrored.Filled.VolumeUp,
              contentDescription = if (isTtsPlaying) "Jeda Suara" else "Bacakan Artikel",
              tint = if (isTtsPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
          }
          if (isTtsPlaying) {
            IconButton(onClick = { stopTts() }, modifier = Modifier.testTag("reader_mode_tts_stop")) {
              Icon(Icons.Default.Stop, contentDescription = "Hentikan Suara", tint = MaterialTheme.colorScheme.error)
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = readerTheme.bg,
          titleContentColor = readerTheme.text,
          navigationIconContentColor = readerTheme.text,
          actionIconContentColor = readerTheme.text,
        ),
      )
    },
    containerColor = readerTheme.bg,
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .navigationBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 680.dp)
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
      ) {
        // --- CUSTOMIZATION CONTROLS BAR ---
        Surface(
          color = readerTheme.text.copy(alpha = 0.05f),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Theme selection
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                "Tema Baca",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = readerTheme.text,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReaderTheme.entries.forEach { th ->
                  FilterChip(
                    selected = readerTheme == th,
                    onClick = { readerTheme = th },
                    label = { Text(th.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                      containerColor = th.bg,
                      labelColor = th.text,
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                  )
                }
              }
            }

            // Font and size controls
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (fontSizeSp > 13f) fontSizeSp -= 2f }) {
                  Text("A-", fontWeight = FontWeight.Bold, color = readerTheme.text)
                }
                Text(
                  "${fontSizeSp.toInt()} sp",
                  style = MaterialTheme.typography.bodySmall,
                  color = readerTheme.text,
                  modifier = Modifier.padding(horizontal = 4.dp),
                )
                IconButton(onClick = { if (fontSizeSp < 26f) fontSizeSp += 2f }) {
                  Text("A+", fontWeight = FontWeight.Bold, color = readerTheme.text)
                }
              }

              OutlinedButton(
                onClick = { useSerifFont = !useSerifFont },
                modifier = Modifier.height(36.dp),
              ) {
                Text(
                  text = if (useSerifFont) "Font: Serif" else "Font: Sans",
                  fontSize = 12.sp,
                  color = readerTheme.text,
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Title
        Text(
          text = article.title.ifBlank { "Artikel Web" },
          style = MaterialTheme.typography.headlineMedium.copy(
            fontFamily = if (useSerifFont) FontFamily.Serif else FontFamily.Default,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 32.sp,
          ),
          color = readerTheme.text,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = article.domain,
          style = MaterialTheme.typography.labelMedium,
          color = readerTheme.text.copy(alpha = 0.65f),
        )

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = readerTheme.text.copy(alpha = 0.15f))
        Spacer(modifier = Modifier.height(16.dp))

        // Paragraphs
        if (article.paragraphs.isEmpty()) {
          Text(
            text = "Halaman ini tidak memiliki struktur teks artikel yang cukup untuk ditampilkan dalam Mode Baca.",
            style = MaterialTheme.typography.bodyLarge,
            color = readerTheme.text.copy(alpha = 0.7f),
            fontFamily = if (useSerifFont) FontFamily.Serif else FontFamily.Default,
          )
        } else {
          article.paragraphs.forEachIndexed { index, paragraph ->
            val isCurrentSpeaking = isTtsPlaying && currentSpeakingIndex == index
            Surface(
              color = if (isCurrentSpeaking) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
              shape = RoundedCornerShape(8.dp),
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
              Text(
                text = paragraph,
                style = MaterialTheme.typography.bodyLarge.copy(
                  fontSize = fontSizeSp.sp,
                  lineHeight = (fontSizeSp * 1.6f).sp,
                  fontFamily = if (useSerifFont) FontFamily.Serif else FontFamily.Default,
                ),
                color = if (isCurrentSpeaking) MaterialTheme.colorScheme.primary else readerTheme.text,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(48.dp))
      }
    }
  }
}
