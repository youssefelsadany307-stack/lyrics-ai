package com.ailyrics.player.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.ailyrics.player.model.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SongRepository(private val context: Context) {

    suspend fun loadDeviceSongs(): List<SongItem> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<SongItem>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 5000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            sortOrder,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                val title = cursor.getString(titleCol)?.ifBlank { "أغنية بدون عنوان" } ?: "أغنية بدون عنوان"
                val artist = cursor.getString(artistCol)
                    ?.takeUnless { it == "<unknown>" || it.isBlank() }
                    ?: "فنان غير معروف"
                val duration = cursor.getLong(durationCol)
                val mime = cursor.getString(mimeCol) ?: "audio/mpeg"

                songs.add(
                    SongItem(
                        id = uri.toString(),
                        title = title,
                        artist = artist,
                        durationMs = duration,
                        uri = uri,
                        mimeType = mime,
                    )
                )
            }
        }
        songs
    }

    suspend fun resolvePickedSong(uri: Uri): SongItem = withContext(Dispatchers.IO) {
        var displayName = "ملف صوتي"
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    displayName = cursor.getString(idx) ?: displayName
                }
            }
        }
        val fallbackTitle = displayName.substringBeforeLast('.')
        val mimeType = context.contentResolver.getType(uri) ?: "audio/mpeg"

        var title = fallbackTitle
        var artist = "فنان غير معروف"
        var durationMs = 0L

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }
                ?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.let { durationMs = it }
        } catch (_: Exception) {
            // Keep fallback metadata when container tags are missing.
        } finally {
            runCatching { retriever.release() }
        }

        SongItem(
            id = uri.toString(),
            title = title,
            artist = artist,
            durationMs = durationMs,
            uri = uri,
            mimeType = mimeType,
        )
    }
}
