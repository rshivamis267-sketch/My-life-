package com.mylife.ai.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class AiProviderConfig(
    val cloudEnabled: Boolean = false,
    val endpointUrl: String = "",
    val modelName: String = "",
    val hasApiKey: Boolean = false
)

data class AiContextPayload(
    val minimalContextSummary: String
)

data class AiAssistResult(
    val text: String,
    val usedCloudAi: Boolean,
    val statusNote: String
)

interface AiProvider {
    fun getConfig(): AiProviderConfig
    fun saveConfig(cloudEnabled: Boolean, endpointUrl: String, modelName: String, apiKey: String?)
    fun clearApiKey()
    suspend fun assist(userPrompt: String, context: AiContextPayload): AiAssistResult
}

/**
 * Hybrid AI provider:
 * - Deterministic local scheduling/analytics always work 100% offline.
 * - Cloud AI is strictly optional, user-consented, and sends only minimal context.
 * - Never hardcodes or logs API keys.
 */
class HybridAiProvider(context: Context) : AiProvider {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getConfig(): AiProviderConfig {
        val enabled = prefs.getBoolean(KEY_CLOUD_ENABLED, false)
        val endpoint = prefs.getString(KEY_ENDPOINT, "").orEmpty()
        val model = prefs.getString(KEY_MODEL, "").orEmpty()
        val hasKey = !prefs.getString(KEY_SECRET, "").isNullOrBlank()
        return AiProviderConfig(
            cloudEnabled = enabled,
            endpointUrl = endpoint,
            modelName = model,
            hasApiKey = hasKey
        )
    }

    override fun saveConfig(
        cloudEnabled: Boolean,
        endpointUrl: String,
        modelName: String,
        apiKey: String?
    ) {
        val editor = prefs.edit()
            .putBoolean(KEY_CLOUD_ENABLED, cloudEnabled)
            .putString(KEY_ENDPOINT, endpointUrl.trim())
            .putString(KEY_MODEL, modelName.trim())
        if (apiKey != null && apiKey.isNotBlank()) {
            editor.putString(KEY_SECRET, apiKey.trim())
        }
        editor.apply()
    }

    override fun clearApiKey() {
        prefs.edit().remove(KEY_SECRET).putBoolean(KEY_CLOUD_ENABLED, false).apply()
    }

    override suspend fun assist(userPrompt: String, context: AiContextPayload): AiAssistResult {
        val config = getConfig()
        val apiKey = prefs.getString(KEY_SECRET, "").orEmpty()

        if (!config.cloudEnabled || apiKey.isBlank() || config.endpointUrl.isBlank()) {
            return AiAssistResult(
                text = "",
                usedCloudAi = false,
                statusNote = "Offline deterministic mode active (no cloud AI configured)."
            )
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val url = URL(config.endpointUrl)
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer $apiKey")
                }

                val body = JSONObject().apply {
                    if (config.modelName.isNotBlank()) put("model", config.modelName)
                    put(
                        "messages",
                        JSONArray().apply {
                            put(
                                JSONObject().apply {
                                    put("role", "system")
                                    put(
                                        "content",
                                        "You are MYLIFE AI, a concise academic study coach. Never invent study progress or claim schedule edits. Use only the provided minimal summary."
                                    )
                                }
                            )
                            put(
                                JSONObject().apply {
                                    put("role", "user")
                                    put("content", "Context:\n${context.minimalContextSummary}\n\nRequest:\n$userPrompt")
                                }
                            )
                        }
                    )
                }

                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }

                val code = conn.responseCode
                val rawResponse = if (code in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    conn.disconnect()
                    return@runCatching AiAssistResult(
                        text = "",
                        usedCloudAi = false,
                        statusNote = "Cloud provider returned HTTP $code — fell back safely to offline mode."
                    )
                }
                conn.disconnect()

                val json = JSONObject(rawResponse)
                val content = json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                    .trim()

                if (content.isNotBlank()) {
                    AiAssistResult(
                        text = content,
                        usedCloudAi = true,
                        statusNote = "Cloud AI explanation assisted with minimal consented context."
                    )
                } else {
                    AiAssistResult(
                        text = "",
                        usedCloudAi = false,
                        statusNote = "Empty cloud response — offline mode used."
                    )
                }
            }.getOrElse {
                AiAssistResult(
                    text = "",
                    usedCloudAi = false,
                    statusNote = "Cloud AI unreachable — continuing smoothly offline."
                )
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "mylife_ai_provider_prefs"
        private const val KEY_CLOUD_ENABLED = "cloud_enabled"
        private const val KEY_ENDPOINT = "endpoint_url"
        private const val KEY_MODEL = "model_name"
        private const val KEY_SECRET = "provider_secret"
    }
}
