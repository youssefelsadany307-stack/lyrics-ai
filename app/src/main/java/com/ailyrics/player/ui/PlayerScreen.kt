package com.ailyrics.player.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ailyrics.player.model.LyricLine
import com.ailyrics.player.model.LyricsState
import com.ailyrics.player.model.SongItem
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    hasAudioPermission: Boolean,
    onRequestAudioPermission: () -> Unit,
    onPickAudioFile: () -> Unit,
) {
    val context = LocalContext.current
    val songs by viewModel.songs.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val lyricsState by viewModel.lyricsState.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val positionMs by viewModel.positionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val activeIndex by viewModel.activeLineIndex.collectAsState()
    val selectedProvider by viewModel.selectedProvider.collectAsState()

    var showSettings by remember { mutableStateOf(false) }
    var showSongsSheet by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "كلمات بالذكاء",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            selectedProvider.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                actions = {
                    IconButton(onClick = { showSongsSheet = true }) {
                        Icon(Icons.Default.LibraryMusic, contentDescription = "قائمة الأغاني")
                    }
                    IconButton(onClick = onPickAudioFile) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "اختيار ملف صوتي")
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "الإعدادات")
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            if (currentSong == null) {
                EmptyWelcomeState(
                    hasAudioPermission = hasAudioPermission,
                    songCount = songs.size,
                    onRequestPermission = onRequestAudioPermission,
                    onPickAudioFile = onPickAudioFile,
                    onBrowseSongs = { showSongsSheet = true },
                    onOpenSettings = { showSettings = true },
                    modifier = Modifier.weight(1f),
                )
            } else {
                NowPlayingHeader(
                    song = currentSong!!,
                    lyricsState = lyricsState,
                    onRegenerate = { viewModel.regenerateCurrentLyrics() },
                    onCopyLyrics = {
                        val text = viewModel.exportCurrentLyricsAsText()
                        if (!text.isNullOrBlank()) {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Lyrics", text))
                            Toast.makeText(context, "تم نسخ الكلمات", Toast.LENGTH_SHORT).show()
                        }
                    },
                )

                Spacer(Modifier.height(8.dp))

                LyricsContentArea(
                    lyricsState = lyricsState,
                    activeIndex = activeIndex,
                    onSeekToLine = { line -> viewModel.seekTo(line.startMs) },
                    onOpenSettings = { showSettings = true },
                    onRetry = { viewModel.regenerateCurrentLyrics() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )

                PlayerControlsBar(
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    durationMs = maxOf(durationMs, currentSong?.durationMs ?: 0L),
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onSeek = { viewModel.seekTo(it) },
                )
            }
        }
    }

    if (showSongsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSongsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            SongsSheetContent(
                songs = songs,
                currentSongId = currentSong?.id,
                hasAudioPermission = hasAudioPermission,
                onRequestPermission = onRequestAudioPermission,
                onPickAudioFile = {
                    showSongsSheet = false
                    onPickAudioFile()
                },
                onSelectSong = { song ->
                    showSongsSheet = false
                    viewModel.playSong(song)
                },
            )
        }
    }

    if (showSettings) {
        SettingsDialog(
            initialProvider = selectedProvider,
            getApiKey = viewModel::getApiKey,
            getModel = viewModel::getModel,
            initialLanguageHint = viewModel.getLanguageHint(),
            onDismiss = { showSettings = false },
            onSave = viewModel::saveSettings,
            onClearCache = viewModel::clearLyricsCache,
        )
    }
}

@Composable
private fun EmptyWelcomeState(
    hasAudioPermission: Boolean,
    songCount: Int,
    onRequestPermission: () -> Unit,
    onPickAudioFile: () -> Unit,
    onBrowseSongs: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.secondary,
                        )
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(44.dp),
            )
        }

        Spacer(Modifier.height(20.dp))
        Text(
            "شغّل أي أغنية وشوف كلامها لحظياً",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "أول ما تختار الأغنية، الذكاء الاصطناعي بيسمعها ويكتبلك الكلمات متزامنة سطر بسطر مع الصوت.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onPickAudioFile,
            modifier = Modifier.fillMaxWidth(0.85f),
        ) {
            Icon(Icons.Default.FolderOpen, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("اختيار أغنية من الموبايل")
        }

        Spacer(Modifier.height(10.dp))

        if (hasAudioPermission) {
            OutlinedButton(
                onClick = onBrowseSongs,
                modifier = Modifier.fillMaxWidth(0.85f),
            ) {
                Icon(Icons.Default.LibraryMusic, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("تصفح أغاني الجهاز ($songCount)")
            }
        } else {
            OutlinedButton(
                onClick = onRequestPermission,
                modifier = Modifier.fillMaxWidth(0.85f),
            ) {
                Icon(Icons.Default.LibraryMusic, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("السماح بعرض أغاني الجهاز")
            }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenSettings,
            modifier = Modifier.fillMaxWidth(0.85f),
        ) {
            Icon(Icons.Default.Settings, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("إعداد مفتاح الذكاء الاصطناعي (API Key)")
        }
    }
}

@Composable
private fun NowPlayingHeader(
    song: SongItem,
    lyricsState: LyricsState,
    onRegenerate: () -> Unit,
    onCopyLyrics: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.AudioFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (lyricsState is LyricsState.Ready) {
                IconButton(onClick = onCopyLyrics) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "نسخ الكلمات")
                }
            }
            IconButton(onClick = onRegenerate) {
                Icon(Icons.Default.Refresh, contentDescription = "إعادة استخراج الكلمات")
            }
        }
    }
}

@Composable
private fun LyricsContentArea(
    lyricsState: LyricsState,
    activeIndex: Int,
    onSeekToLine: (LyricLine) -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        shape = RoundedCornerShape(20.dp),
    ) {
        when (lyricsState) {
            LyricsState.Idle -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("اختر أغنية للبدء", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            is LyricsState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        lyricsState.message,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "الأغنية شغالة دلوقتي وهتظهر الكلمات تلقائياً أول ما تجهز...",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            is LyricsState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        lyricsState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (lyricsState.needsApiKey) {
                            Button(onClick = onOpenSettings) {
                                Text("فتح الإعدادات")
                            }
                        }
                        OutlinedButton(onClick = onRetry) {
                            Text("إعادة المحاولة")
                        }
                    }
                }
            }

            is LyricsState.Ready -> {
                val listState = rememberLazyListState()
                LaunchedEffect(activeIndex) {
                    if (activeIndex >= 0 && activeIndex < lyricsState.lines.size) {
                        val target = (activeIndex - 2).coerceAtLeast(0)
                        listState.animateScrollToItem(target)
                    }
                }

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(lyricsState.lines) { index, line ->
                        val isActive = index == activeIndex
                        val color by animateColorAsState(
                            targetValue = if (isActive) {
                                MaterialTheme.colorScheme.secondary
                            } else if (index < activeIndex) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            },
                            label = "lyricColor",
                        )
                        val scale by animateFloatAsState(
                            targetValue = if (isActive) 1.05f else 0.98f,
                            label = "lyricScale",
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isActive) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable { onSeekToLine(line) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .graphicsLayer(scaleX = scale, scaleY = scale),
                        ) {
                            Text(
                                text = line.text,
                                color = color,
                                fontSize = if (isActive) 22.sp else 18.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                lineHeight = 30.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerControlsBar(
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val sliderPos = positionMs.coerceIn(0L, safeDuration).toFloat()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
    ) {
        Slider(
            value = sliderPos,
            onValueChange = { onSeek(it.toLong()) },
            valueRange = 0f..safeDuration.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.secondary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                formatTime(positionMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FilledIconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                    modifier = Modifier.size(30.dp),
                )
            }

            Text(
                formatTime(durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SongsSheetContent(
    songs: List<SongItem>,
    currentSongId: String?,
    hasAudioPermission: Boolean,
    onRequestPermission: () -> Unit,
    onPickAudioFile: () -> Unit,
    onSelectSong: (SongItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "أغاني الجهاز",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            OutlinedButton(onClick = onPickAudioFile) {
                Text("اختيار ملف")
            }
        }
        Spacer(Modifier.height(10.dp))

        if (!hasAudioPermission && songs.isEmpty()) {
            Button(
                onClick = onRequestPermission,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("منح صلاحية الوصول للصوتيات")
            }
            Spacer(Modifier.height(16.dp))
        } else if (songs.isEmpty()) {
            Text(
                "لا توجد ملفات صوتية مكتشفة. استخدم زر (اختيار ملف) لاختيار أي أغنية.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.height(360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(songs, key = { it.id }) { song ->
                    val isSelected = song.id == currentSongId
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSong(song) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Default.AudioFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    song.title,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    song.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (song.durationMs > 0) {
                                Text(
                                    formatTime(song.durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1_000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
