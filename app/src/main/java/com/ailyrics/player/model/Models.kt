package com.ailyrics.player.model

import android.net.Uri

data class SongItem(
    val id: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val uri: Uri,
    val mimeType: String = "audio/mpeg",
)

data class LyricLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

enum class AiProvider(val displayName: String, val defaultModel: String) {
    GEMINI("Google Gemini", "gemini-2.5-flash"),
    GROQ_WHISPER("Groq Whisper (سريع جداً)", "whisper-large-v3"),
    OPENAI_WHISPER("OpenAI Whisper", "whisper-1"),
}

sealed interface LyricsState {
    data object Idle : LyricsState
    data class Loading(val message: String) : LyricsState
    data class Ready(val lines: List<LyricLine>, val fromCache: Boolean) : LyricsState
    data class Error(val message: String, val needsApiKey: Boolean = false) : LyricsState
}
