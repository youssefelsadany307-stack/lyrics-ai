package com.ailyrics.player.data

import android.content.Context
import com.ailyrics.player.model.AiProvider

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("ai_lyrics_prefs", Context.MODE_PRIVATE)

    fun getProvider(): AiProvider {
        val raw = prefs.getString(KEY_PROVIDER, AiProvider.GEMINI.name)
        return runCatching { AiProvider.valueOf(raw ?: AiProvider.GEMINI.name) }
            .getOrDefault(AiProvider.GEMINI)
    }

    fun setProvider(provider: AiProvider) {
        prefs.edit().putString(KEY_PROVIDER, provider.name).apply()
    }

    fun getApiKey(provider: AiProvider): String =
        prefs.getString(apiKeyPref(provider), "")?.trim().orEmpty()

    fun setApiKey(provider: AiProvider, key: String) {
        prefs.edit().putString(apiKeyPref(provider), key.trim()).apply()
    }

    fun getModel(provider: AiProvider): String =
        prefs.getString(modelPref(provider), provider.defaultModel)
            ?.ifBlank { provider.defaultModel }
            ?: provider.defaultModel

    fun setModel(provider: AiProvider, model: String) {
        prefs.edit().putString(modelPref(provider), model.trim()).apply()
    }

    fun getLanguageHint(): String =
        prefs.getString(KEY_LANGUAGE_HINT, "")?.trim().orEmpty()

    fun setLanguageHint(hint: String) {
        prefs.edit().putString(KEY_LANGUAGE_HINT, hint.trim()).apply()
    }

    private fun apiKeyPref(provider: AiProvider) = "api_key_${provider.name}"
    private fun modelPref(provider: AiProvider) = "model_${provider.name}"

    companion object {
        private const val KEY_PROVIDER = "ai_provider"
        private const val KEY_LANGUAGE_HINT = "language_hint"
    }
}
