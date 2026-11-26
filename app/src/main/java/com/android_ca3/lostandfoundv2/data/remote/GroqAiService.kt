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
    private const val KEY_API_KEY = "ai_vision_api_key"

    // Endpoints
    private const val GROQ_URL = "https://api.groq.com/openai/v1/chat/completions"
    private const val GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent"
    private const val GEMINI_BACKUP_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent"

    const val DEFAULT_GROQ_MODEL = "llama-3.2-11b-vision-preview"

    // 👉 Optional default API keys (can be pasted here or entered via app UI):
    // Gemini key starts with "AIzaSy..." (free at aistudio.google.com/apikey)
    // Groq key starts with "gsk_..."
    const val DEFAULT_API_KEY = ""
    const val DEFAULT_GEMINI_KEY = ""

    fun getApiKey(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_API_KEY, "") ?: ""
        if (saved.isNotBlank()) return saved
        if (DEFAULT_GEMINI_KEY.isNotBlank()) return DEFAULT_GEMINI_KEY
        return DEFAULT_API_KEY
    }

    fun saveApiKey(context: Context, apiKey: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_API_KEY, apiKey.trim()).apply()
    }

    fun isGeminiKey(key: String): Boolean {
        return key.startsWith("AIzaSy") || !key.startsWith("gsk_")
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
                    throw IllegalStateException("API_KEY_REQUIRED")
                }

            val cleanBase64 = if (base64Image.startsWith("data:image")) {
                base64Image.substringAfter("base64,")
            } else {
                base64Image
            }

            // Route to Gemini Vision or Groq Vision based on key type
            if (isGeminiKey(key)) {
                callGeminiVision(key, cleanBase64, status)
            } else {
                callGroqVision(key, cleanBase64, status)
            }
        }
    }

    /**
     * Google Gemini 1.5/2.0 Flash Vision API call
     */
    private fun callGeminiVision(
        apiKey: String,
        cleanBase64: String,
        status: String
    ): AiGeneratedPost {
        val primaryUrl = "$GEMINI_URL?key=$apiKey"
        return try {
            executeGeminiRequest(primaryUrl, cleanBase64, status)
        } catch (e: Exception) {
            // Fallback to gemini-2.0-flash if 1.5 encounters an issue
            val backupUrl = "$GEMINI_BACKUP_URL?key=$apiKey"
            executeGeminiRequest(backupUrl, cleanBase64, status)
        }
    }

    private fun executeGeminiRequest(
        endpointUrl: String,
        cleanBase64: String,
        status: String
    ): AiGeneratedPost {
        val url = URL(endpointUrl)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", "Findly-Android-App")
            doOutput = true
            connectTimeout = 20000
            readTimeout = 30000
        }

        val prompt = """
            You are an AI assistant for a campus Lost & Found app (Findly).
            The user is posting a '$status' item with this photo.
            Analyze the image carefully to extract identifying features:
            1. Item name, brand, model, and primary color.
            2. Distinctive physical marks (scratches, stickers, dents, keychains, engravings, zipper colors).
            3. Condition and approximate size.

            Respond ONLY with a valid JSON object in this exact schema:
            {
              "title": "<Concise 3-7 word title with brand and color, e.g. Black Hydro Flask Water Bottle>",
              "description": "<2-4 sentences describing distinctive features, brand logos, condition, and stickers to help identify the item>"
            }
        """.trimIndent()

        val payload = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", prompt)
                        })
                        put(JSONObject().apply {
                            put("inlineData", JSONObject().apply {
                                put("mimeType", "image/jpeg")
                                put("data", cleanBase64)
                            })
                        })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.2)
                put("maxOutputTokens", 450)
            })
        }

        conn.outputStream.use { os ->
            os.write(payload.toString().toByteArray(Charsets.UTF_8))
            os.flush()
        }

        val code = conn.responseCode
        if (code !in 200..299) {
            val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code == 400 || code == 403) {
                if (err.contains("API_KEY_INVALID") || err.contains("PERMISSION_DENIED")) {
                    throw IllegalArgumentException("Invalid Gemini API Key. Please get a free key from aistudio.google.com/apikey")
                }
            }
            throw IllegalStateException("Gemini Vision API error ($code): $err")
        }

        val responseBody = conn.inputStream.bufferedReader().use { it.readText() }
        val candidates = JSONObject(responseBody).getJSONArray("candidates")
        val text = candidates.getJSONObject(0)
            .getJSONObject("content")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")

        return parseAiResponse(text, status)
    }

    /**
     * Groq Vision API call with model deprecation detection
     */
    private fun callGroqVision(
        apiKey: String,
        cleanBase64: String,
        status: String
    ): AiGeneratedPost {
        val url = URL(GROQ_URL)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", "Findly-Android-App")
            doOutput = true
            connectTimeout = 20000
            readTimeout = 30000
        }

        val prompt = """
            Analyze this campus lost/found item photo.
            Extract key identifying features (item type, color, brand, distinct scratches, stickers, condition).
            Respond strictly in valid JSON:
            {"title": "<concise 3-7 word title>", "description": "<detailed 2-4 sentence description>"}
        """.trimIndent()

        val payload = JSONObject().apply {
            put("model", DEFAULT_GROQ_MODEL)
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

        val code = conn.responseCode
        if (code !in 200..299) {
            val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            if (err.contains("model_decommissioned") || err.contains("decommissioned")) {
                throw IllegalStateException(
                    "Groq decommissioned 'llama-3.2-11b-vision-preview'. Please use a Google Gemini API Key (starts with AIzaSy..., free at aistudio.google.com/apikey) for instant image recognition!"
                )
            }
            if (code == 401) {
                throw IllegalArgumentException("Invalid Groq API Key.")
            }
            throw IllegalStateException("Groq API error ($code): $err")
        }

        val responseBody = conn.inputStream.bufferedReader().use { it.readText() }
        val choices = JSONObject(responseBody).getJSONArray("choices")
        val content = choices.getJSONObject(0).getJSONObject("message").getString("content")

        return parseAiResponse(content, status)
    }

    private fun parseAiResponse(content: String, status: String): AiGeneratedPost {
        // Strip markdown code fences if present (```json ... ```)
        val cleaned = content.replace(Regex("""^```[a-zA-Z]*\s*""", RegexOption.MULTILINE), "")
            .replace("```", "")
            .trim()

        val jsonMatch = Regex("""\{[\s\S]*\}""").find(cleaned)?.value
        if (jsonMatch != null) {
            val parsed = JSONObject(jsonMatch)
            val title = parsed.optString("title", "").ifBlank { "Identified $status Item" }
            val description = parsed.optString("description", "").ifBlank { cleaned }
            return AiGeneratedPost(title = title, description = description)
        }

        val lines = cleaned.lines().filter { it.isNotBlank() }
        val title = lines.firstOrNull { it.contains("title", true) }
            ?.substringAfter(":")?.trim()?.trim('"', '\'')
            ?: lines.firstOrNull() ?: "$status Item"
        return AiGeneratedPost(title = title.take(60), description = cleaned)
    }
}
