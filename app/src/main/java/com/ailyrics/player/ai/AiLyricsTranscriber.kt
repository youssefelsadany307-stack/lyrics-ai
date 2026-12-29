package com.ailyrics.player.ai

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.ailyrics.player.lyrics.LrcParser
import com.ailyrics.player.model.AiProvider
import com.ailyrics.player.model.LyricLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class AiLyricsTranscriber(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    suspend fun transcribe(
        uri: Uri,
        mimeType: String,
        provider: AiProvider,
        apiKey: String,
        model: String,
        languageHint: String,
    ): List<LyricLine> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw MissingApiKeyException("برجاء إدخال مفتاح الذكاء الاصطناعي (API Key) من الإعدادات أولاً.")
        }

        when (provider) {
            AiProvider.GEMINI -> transcribeWithGemini(uri, mimeType, apiKey, model, languageHint)
            AiProvider.GROQ_WHISPER -> transcribeWithWhisper(
                endpoint = "https://api.groq.com/openai/v1/audio/transcriptions",
                uri = uri,
                mimeType = mimeType,
                apiKey = apiKey,
                model = model,
                languageHint = languageHint,
            )
            AiProvider.OPENAI_WHISPER -> transcribeWithWhisper(
                endpoint = "https://api.openai.com/v1/audio/transcriptions",
                uri = uri,
                mimeType = mimeType,
                apiKey = apiKey,
                model = model,
                languageHint = languageHint,
            )
        }
    }

    private fun transcribeWithGemini(
        uri: Uri,
        mimeType: String,
        apiKey: String,
        model: String,
        languageHint: String,
    ): List<LyricLine> {
        val tempFile = copyUriToTempFile(uri, mimeType)
        try {
            val resolvedMime = normalizeAudioMime(mimeType)
            val audioPart: JSONObject = if (tempFile.length() <= INLINE_LIMIT_BYTES) {
                val base64Audio = Base64.encodeToString(tempFile.readBytes(), Base64.NO_WRAP)
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", resolvedMime)
                        .put("data", base64Audio)
                )
            } else {
                val fileUri = uploadToGeminiFiles(tempFile, resolvedMime, apiKey)
                JSONObject().put(
                    "file_data",
                    JSONObject()
                        .put("mime_type", resolvedMime)
                        .put("file_uri", fileUri)
                )
            }

            val langInstruction = if (languageHint.isNotBlank()) {
                "The song language is primarily: $languageHint."
            } else {
                "Detect the song language automatically (e.g. Arabic, English, etc.) and transcribe in the original language/script."
            }

            val prompt = """
                Listen carefully to this audio song and transcribe all sung lyrics into accurately time-synced lines.
                $langInstruction
                Rules:
                1. Return ONLY a JSON array of objects, with no markdown fences or extra text.
                2. Each object must have: "start_ms" (integer milliseconds), "end_ms" (integer milliseconds), and "text" (the sung line).
                3. Keep each line natural and concise (like standard song lyrics / LRC subtitles).
                4. Do not invent lyrics during purely instrumental intros/outros; only include sung vocal lines.
            """.trimIndent()

            val bodyJson = JSONObject()
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray()
                                .put(audioPart)
                                .put(JSONObject().put("text", prompt))
                        )
                    )
                )
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.1)
                        .put("responseMimeType", "application/json")
                )

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("خطأ من Gemini (${response.code}): ${extractErrorMessage(rawBody)}")
                }
                val text = extractGeminiText(rawBody)
                val parsed = parseGeminiLyricsPayload(text)
                if (parsed.isEmpty()) {
                    throw IOException("لم يتم العثور على كلمات واضحة في هذه الأغنية.")
                }
                return parsed
            }
        } finally {
            tempFile.delete()
        }
    }

    private fun uploadToGeminiFiles(file: File, mimeType: String, apiKey: String): String {
        val startReq = Request.Builder()
            .url("https://generativelanguage.googleapis.com/upload/v1beta/files?key=$apiKey")
            .addHeader("X-Goog-Upload-Protocol", "resumable")
            .addHeader("X-Goog-Upload-Command", "start")
            .addHeader("X-Goog-Upload-Header-Content-Length", file.length().toString())
            .addHeader("X-Goog-Upload-Header-Content-Type", mimeType)
            .post(
                JSONObject()
                    .put("file", JSONObject().put("display_name", file.name))
                    .toString()
                    .toRequestBody("application/json".toMediaType())
            )
            .build()

        val uploadUrl = client.newCall(startReq).execute().use { res ->
            if (!res.isSuccessful) {
                throw IOException("فشل بدء رفع الملف لـ Gemini (${res.code})")
            }
            res.header("X-Goog-Upload-URL")
                ?: throw IOException("لم يتم استلام رابط الرفع من Gemini")
        }

        val uploadReq = Request.Builder()
            .url(uploadUrl)
            .addHeader("X-Goog-Upload-Offset", "0")
            .addHeader("X-Goog-Upload-Command", "upload, finalize")
            .post(file.asRequestBody(mimeType.toMediaType()))
            .build()

        client.newCall(uploadReq).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IOException("فشل رفع الملف الصوتي لـ Gemini (${res.code}): ${extractErrorMessage(body)}")
            }
            val json = JSONObject(body)
            return json.getJSONObject("file").getString("uri")
        }
    }

    private fun transcribeWithWhisper(
        endpoint: String,
        uri: Uri,
        mimeType: String,
        apiKey: String,
        model: String,
        languageHint: String,
    ): List<LyricLine> {
        val tempFile = copyUriToTempFile(uri, mimeType)
        try {
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    tempFile.name,
                    tempFile.asRequestBody(normalizeAudioMime(mimeType).toMediaType())
                )
                .addFormDataPart("model", model)
                .addFormDataPart("response_format", "verbose_json")
                .addFormDataPart("timestamp_granularities[]", "segment")

            if (languageHint.isNotBlank() && languageHint.length <= 5) {
                multipart.addFormDataPart("language", languageHint.lowercase())
            }

            val request = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer $apiKey")
                .post(multipart.build())
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("خطأ من Whisper (${response.code}): ${extractErrorMessage(rawBody)}")
                }
                val json = JSONObject(rawBody)
                val segments = json.optJSONArray("segments")
                val lines = mutableListOf<LyricLine>()
                if (segments != null) {
                    for (i in 0 until segments.length()) {
                        val seg = segments.getJSONObject(i)
                        val text = seg.optString("text", "").trim()
                        if (text.isEmpty()) continue
                        val startMs = (seg.optDouble("start", 0.0) * 1_000.0).toLong()
                        val endMs = (seg.optDouble("end", (startMs + 3_000L) / 1_000.0) * 1_000.0).toLong()
                        lines.add(LyricLine(startMs, maxOf(startMs + 500L, endMs), text))
                    }
                }
                if (lines.isEmpty()) {
                    val fullText = json.optString("text", "").trim()
                    if (fullText.isNotEmpty()) {
                        lines.add(LyricLine(0L, 10_000L, fullText))
                    }
                }
                if (lines.isEmpty()) {
                    throw IOException("لم يتم استخراج كلمات من الملف الصوتي.")
                }
                return lines
            }
        } finally {
            tempFile.delete()
        }
    }

    private fun extractGeminiText(rawResponse: String): String {
        val root = JSONObject(rawResponse)
        val candidates = root.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val parts = candidates.getJSONObject(0)
            .optJSONObject("content")
            ?.optJSONArray("parts")
            ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            sb.append(parts.getJSONObject(i).optString("text", ""))
        }
        return sb.toString().trim()
    }

    private fun parseGeminiLyricsPayload(rawText: String): List<LyricLine> {
        val cleaned = rawText
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        if (cleaned.startsWith("[")) {
            val arr = JSONArray(cleaned)
            val lines = mutableListOf<LyricLine>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val text = obj.optString("text", "").trim()
                if (text.isEmpty()) continue
                val startMs = obj.optLong("start_ms", 0L).coerceAtLeast(0L)
                val endMs = obj.optLong("end_ms", startMs + 3_000L).coerceAtLeast(startMs + 500L)
                lines.add(LyricLine(startMs, endMs, text))
            }
            return lines.sortedBy { it.startMs }
        }
        return LrcParser.parse(cleaned)
    }

    private fun copyUriToTempFile(uri: Uri, mimeType: String): File {
        val ext = when {
            mimeType.contains("wav") -> "wav"
            mimeType.contains("ogg") -> "ogg"
            mimeType.contains("flac") -> "flac"
            mimeType.contains("mp4") || mimeType.contains("m4a") || mimeType.contains("aac") -> "m4a"
            else -> "mp3"
        }
        val out = File.createTempFile("ai_lyrics_", ".$ext", context.cacheDir)
        context.contentResolver.openInputStream(uri)?.use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IOException("تعذر قراءة الملف الصوتي من الجهاز.")
        return out
    }

    private fun normalizeAudioMime(mimeType: String): String =
        if (mimeType.startsWith("audio/")) mimeType else "audio/mpeg"

    private fun extractErrorMessage(rawBody: String): String =
        runCatching {
            val obj = JSONObject(rawBody)
            obj.optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: rawBody.take(160)
        }.getOrDefault(rawBody.take(160))

    companion object {
        private const val INLINE_LIMIT_BYTES = 18L * 1024L * 1024L
    }
}

class MissingApiKeyException(message: String) : Exception(message)
