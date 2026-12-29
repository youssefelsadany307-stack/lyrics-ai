package com.ailyrics.player.lyrics

import android.content.Context
import com.ailyrics.player.model.LyricLine
import java.io.File
import java.security.MessageDigest

/**
 * Caches AI-generated lyrics locally as `.lrc` files so replaying a song loads lyrics instantly
 * without calling the AI API again.
 */
class LyricsCache(context: Context) {
    private val cacheDir = File(context.filesDir, "lyrics_cache").apply { mkdirs() }

    private fun cacheFile(songKey: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(songKey.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(24)
        return File(cacheDir, "$digest.lrc")
    }

    fun load(songKey: String): List<LyricLine>? {
        val file = cacheFile(songKey)
        if (!file.exists()) return null
        val parsed = LrcParser.parse(file.readText(Charsets.UTF_8))
        return parsed.ifEmpty { null }
    }

    fun save(songKey: String, lines: List<LyricLine>) {
        if (lines.isEmpty()) return
        cacheFile(songKey).writeText(LrcParser.toLrc(lines), Charsets.UTF_8)
    }

    fun delete(songKey: String) {
        val file = cacheFile(songKey)
        if (file.exists()) file.delete()
    }

    fun clearAll() {
        cacheDir.listFiles()?.forEach { it.delete() }
    }
}
