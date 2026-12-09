package com.taha.jarvis

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

object AiClient {
    private val client = okhttp3.OkHttpClient.Builder()
        .callTimeout(java.time.Duration.ofSeconds(50))
        .build()

    suspend fun ask(
        context: android.content.Context,
        question: String,
        image: Bitmap? = null
    ): String =
        withContext(Dispatchers.IO) {
            val provider = TahaPrefs.get(context, "provider", "gemini")
            val key = TahaPrefs.get(context, "key")
            val model = TahaPrefs.get(
                context,
                "model",
                if (provider == "gemini") "gemini-2.5-flash" else "gpt-4o-mini"
            )

            require(key.isNotBlank()) {
                "Settings mein apni API key add karein."
            }
            require(model.isNotBlank()) {
                "Model name enter karein."
            }

            if (provider == "gemini") {
                gemini(key, model, question, image)
            } else {
                openAi(context, key, model, question, image)
            }
        }

    private fun gemini(
        key: String,
        model: String,
        question: String,
        image: Bitmap?
    ): String {
        val parts = JSONArray().put(
            JSONObject().put("text", question)
        )

        if (image != null) {
            val bytes = ByteArrayOutputStream()
                .also {
                    image.compress(Bitmap.CompressFormat.JPEG, 82, it)
                }
                .toByteArray()

            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put(
                            "data",
                            Base64.encodeToString(bytes, Base64.NO_WRAP)
                        )
                )
            )
        }

        val bodyJson = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(
                        JSONObject().put(
                            "text",
                            "You are TAHA AI, a concise multilingual assistant. " +
                                "Understand Urdu, Roman Urdu, Hindi and English. " +
                                "Be accurate. Never claim to perform phone actions " +
                                "unless actually available."
                        )
                    )
                )
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", parts)
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.65)
                    .put("maxOutputTokens", 1800)
            )

        val url =
            "https://generativelanguage.googleapis.com/v1beta/models/" +
                "$model:generateContent?key=$key"

        val request = okhttp3.Request.Builder()
            .url(url)
            .post(
                bodyJson.toString().toRequestBody(
                    "application/json; charset=utf-8".toMediaType()
                )
            )
            .build()

        return client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                error("Gemini HTTP ${response.code}: ${apiError(raw)}")
            }

            val root = JSONObject(raw)

            root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.let { array ->
                    (0 until array.length())
                        .mapNotNull {
                            array.optJSONObject(it)?.optString("text")
                        }
                        .joinToString("\n")
                }
                ?.takeIf { it.isNotBlank() }
                ?: "Gemini ne text response nahi diya. Model ya API access check karein."
        }
    }

    private fun openAi(
        context: android.content.Context,
        key: String,
        model: String,
        question: String,
        image: Bitmap?
    ): String {
        val base = TahaPrefs
            .get(context, "base", "https://api.openai.com/v1")
            .trim()
            .trimEnd('/')

        require(base.startsWith("https://")) {
            "API base URL HTTPS hona chahiye."
        }

        val userContent: Any = if (image == null) {
            question
        } else {
            val bytes = ByteArrayOutputStream()
                .also {
                    image.compress(Bitmap.CompressFormat.JPEG, 82, it)
                }
                .toByteArray()

            val data = Base64.encodeToString(bytes, Base64.NO_WRAP)

            JSONArray()
                .put(
                    JSONObject()
                        .put("type", "text")
                        .put("text", question)
                )
                .put(
                    JSONObject()
                        .put("type", "image_url")
                        .put(
                            "image_url",
                            JSONObject().put(
                                "url",
                                "data:image/jpeg;base64,$data"
                            )
                        )
                )
        }

        val messages = JSONArray()
            .put(
                JSONObject()
                    .put("role", "system")
                    .put(
                        "content",
                        "You are TAHA AI. Understand Urdu, Roman Urdu, Hindi and English. " +
                            "Be useful, accurate and safe."
                    )
            )
            .put(
                JSONObject()
                    .put("role", "user")
                    .put("content", userContent)
            )

        val body = JSONObject()
            .put("model", model)
            .put("messages", messages)

        val request = okhttp3.Request.Builder()
            .url("$base/chat/completions")
            .header("Authorization", "Bearer $key")
            .post(
                body.toString().toRequestBody(
                    "application/json; charset=utf-8".toMediaType()
                )
            )
            .build()

        return client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                error("API HTTP ${response.code}: ${apiError(raw)}")
            }

            JSONObject(raw)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
        }
    }

    private fun apiError(raw: String): String =
        runCatching {
            JSONObject(raw)
                .optJSONObject("error")
                ?.optString("message")
        }
            .getOrNull()
            ?.take(400)
            ?: raw.take(300)
}
