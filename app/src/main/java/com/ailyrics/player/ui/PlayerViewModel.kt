package com.ailyrics.player.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ailyrics.player.ai.AiLyricsTranscriber
import com.ailyrics.player.ai.MissingApiKeyException
import com.ailyrics.player.data.AppPreferences
import com.ailyrics.player.data.SongRepository
import com.ailyrics.player.lyrics.LrcParser
import com.ailyrics.player.lyrics.LyricsCache
import com.ailyrics.player.model.AiProvider
import com.ailyrics.player.model.LyricsState
import com.ailyrics.player.model.SongItem
import com.ailyrics.player.player.AudioPlayerController
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AppPreferences(application)
    private val repository = SongRepository(application)
    private val cache = LyricsCache(application)
    private val transcriber = AiLyricsTranscriber(application)
    private val playerController = AudioPlayerController(application, viewModelScope)

    private val _songs = MutableStateFlow<List<SongItem>>(emptyList())
    val songs: StateFlow<List<SongItem>> = _songs.asStateFlow()

    private val _currentSong = MutableStateFlow<SongItem?>(null)
    val currentSong: StateFlow<SongItem?> = _currentSong.asStateFlow()

    private val _lyricsState = MutableStateFlow<LyricsState>(LyricsState.Idle)
    val lyricsState: StateFlow<LyricsState> = _lyricsState.asStateFlow()

    private val _selectedProvider = MutableStateFlow(prefs.getProvider())
    val selectedProvider: StateFlow<AiProvider> = _selectedProvider.asStateFlow()

    val isPlaying: StateFlow<Boolean> = playerController.isPlaying
    val positionMs: StateFlow<Long> = playerController.positionMs
    val durationMs: StateFlow<Long> = playerController.durationMs

    val activeLineIndex: StateFlow<Int> = combine(_lyricsState, positionMs) { state, pos ->
        if (state is LyricsState.Ready) LrcParser.findActiveIndex(state.lines, pos) else -1
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), -1)

    private var transcribeJob: Job? = null

    fun loadDeviceSongs() {
        viewModelScope.launch {
            _songs.value = runCatching { repository.loadDeviceSongs() }.getOrDefault(emptyList())
        }
    }

    fun playPickedUri(uri: Uri) {
        viewModelScope.launch {
            val song = repository.resolvePickedSong(uri)
            if (_songs.value.none { it.id == song.id }) {
                _songs.value = listOf(song) + _songs.value
            }
            playSong(song)
        }
    }

    fun playSong(song: SongItem, forceRegenerate: Boolean = false) {
        _currentSong.value = song
        playerController.play(song.uri)
        generateLyricsForSong(song, forceRegenerate)
    }

    fun regenerateCurrentLyrics() {
        val song = _currentSong.value ?: return
        generateLyricsForSong(song, forceRegenerate = true)
    }

    private fun generateLyricsForSong(song: SongItem, forceRegenerate: Boolean) {
        transcribeJob?.cancel()
        transcribeJob = viewModelScope.launch {
            if (!forceRegenerate) {
                val cached = cache.load(song.id)
                if (cached != null) {
                    _lyricsState.value = LyricsState.Ready(cached, fromCache = true)
                    return@launch
                }
            } else {
                cache.delete(song.id)
            }

            val provider = prefs.getProvider()
            val apiKey = prefs.getApiKey(provider)
            val model = prefs.getModel(provider)
            val languageHint = prefs.getLanguageHint()

            _lyricsState.value = LyricsState.Loading(
                "جاري استخراج الكلمات بالذكاء الاصطناعي (${provider.displayName})..."
            )

            try {
                val lines = transcriber.transcribe(
                    uri = song.uri,
                    mimeType = song.mimeType,
                    provider = provider,
                    apiKey = apiKey,
                    model = model,
                    languageHint = languageHint,
                )
                cache.save(song.id, lines)
                _lyricsState.value = LyricsState.Ready(lines, fromCache = false)
            } catch (e: MissingApiKeyException) {
                _lyricsState.value = LyricsState.Error(
                    message = e.message ?: "يرجى إدخال API Key في الإعدادات.",
                    needsApiKey = true,
                )
            } catch (e: Exception) {
                _lyricsState.value = LyricsState.Error(
                    message = e.message ?: "حدث خطأ أثناء تحليل الأغنية.",
                    needsApiKey = false,
                )
            }
        }
    }

    fun togglePlayPause() = playerController.togglePlayPause()

    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)

    fun getApiKey(provider: AiProvider): String = prefs.getApiKey(provider)

    fun getModel(provider: AiProvider): String = prefs.getModel(provider)

    fun getLanguageHint(): String = prefs.getLanguageHint()

    fun saveSettings(
        provider: AiProvider,
        apiKey: String,
        model: String,
        languageHint: String,
    ) {
        prefs.setProvider(provider)
        prefs.setApiKey(provider, apiKey)
        prefs.setModel(provider, model)
        prefs.setLanguageHint(languageHint)
        _selectedProvider.value = provider
    }

    fun clearLyricsCache() {
        cache.clearAll()
    }

    fun exportCurrentLyricsAsText(): String? {
        val state = _lyricsState.value as? LyricsState.Ready ?: return null
        return state.lines.joinToString("\n") { it.text }
    }

    override fun onCleared() {
        super.onCleared()
        playerController.release()
    }
}
