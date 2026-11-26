package com.android_ca3.lostandfoundv2.data.remote

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AiGeneratedPost(
    val title: String,
    val description: String
)

object GroqAiService {

    private const val PREFS_NAME = "groq_ai_prefs"
    private const val KEY_GROQ_API_KEY = "groq_api_key"
    private const val GROQ_URL = "https://api.groq.com/openai/v1/chat/completions"
    const val DEFAULT_VISION_MODEL = "llama-3.2-11b-vision-preview"

    // 👉 Paste your Groq API Key here (e.g. "gsk_...") if you want it hardcoded as default:
    const val DEFAULT_API_KEY = ""

    fun getApiKey(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_GROQ_API_KEY, "") ?: ""
        return saved.ifBlank { DEFAULT_API_KEY }
    }

    fun saveApiKey(context: Context, apiKey: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_GROQ_API_KEY, apiKey.trim()).apply()
    }

    suspend fun analyzeLostItemImage(
        context: Context,
        base64Image: String,
        status: String = "Lost",
        customApiKey: String? = null
    ): Result<AiGeneratedPost> = withContext(Dispatchers.IO) {
        runCatching {
            val key = customApiKey?.trim()?.ifBlank { null }
                ?: getApiKey(context).ifBlank {
                    throw IllegalStateException("GROQ_API_KEY_REQUIRED")
                }

            val url = URL(GROQ_URL)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Authorization", "Bearer $key")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", "Findly-Android-App")
                doOutput = true
                connectTimeout = 20000
                readTimeout = 30000
            }

            val prompt = """
                You are an AI assistant for a campus Lost & Found app (Findly).
                The user is posting a '$status' item with this photo.
                Analyze the image carefully to extract key identifying features:
                1. Item name, brand, model, and primary color.
                2. Distinctive physical marks (scratches, stickers, dents, keychains, engravings, zipper colors).
                3. Condition and approximate size.

                Respond ONLY with a valid JSON object in this exact schema:
                {
                  "title": "<Concise 3-7 word title with brand and color, e.g. Black Hydro Flask Water Bottle>",
                  "description": "<2-4 sentences describing distinctive features, brand logos, condition, and stickers to help identify the item>"
                }
            """.trimIndent()

            val cleanBase64 = if (base64Image.startsWith("data:image")) {
                base64Image.substringAfter("base64,")
            } else {
                base64Image
            }

            val payload = JSONObject().apply {
                put("model", DEFAULT_VISION_MODEL)
                put("messages", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", JSONArray().apply {
                            put(JSONObject().apply {
                                put("type", "text")
                                put("text", prompt)
                            })
                            put(JSONObject().apply {
                                put("type", "image_url")
                                put("image_url", JSONObject().apply {
                                    put("url", "data:image/jpeg;base64,$cleanBase64")
                                })
                            })
                        })
                    })
                })
                put("temperature", 0.2)
                put("max_tokens", 450)
            }

            conn.outputStream.use { os ->
                os.write(payload.toString().toByteArray(Charsets.UTF_8))
                os.flush()
            }

            val responseCode = conn.responseCode
            if (responseCode !in 200..299) {
                val errorStream = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                if (responseCode == 401) {
                    throw IllegalArgumentException("Invalid Groq API Key. Please check your key.")
                }
                throw IllegalStateException("Groq API error ($responseCode): $errorStream")
            }

            val responseBody = conn.inputStream.bufferedReader().use { it.readText() }
            val choices = JSONObject(responseBody).getJSONArray("choices")
            val content = choices.getJSONObject(0).getJSONObject("message").getString("content")

            // Parse JSON from LLM output
            val jsonMatch = Regex("""\{[\s\S]*\}""").find(content)?.value
            if (jsonMatch != null) {
                val parsed = JSONObject(jsonMatch)
                val title = parsed.optString("title", "").ifBlank { "Identified $status Item" }
                val description = parsed.optString("description", "").ifBlank { content }
                AiGeneratedPost(title = title, description = description)
            } else {
                // Fallback parsing if LLM didn't format strict JSON
                val lines = content.lines().filter { it.isNotBlank() }
                val title = lines.firstOrNull { it.contains("title", true) }
                    ?.substringAfter(":")?.trim()?.trim('"', '\'')
                    ?: lines.firstOrNull() ?: "$status Item"
                AiGeneratedPost(title = title.take(60), description = content)
            }
        }
    }
}
