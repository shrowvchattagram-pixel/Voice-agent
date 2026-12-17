package com.example.voiceagent

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class ClaudeClient {

    private val API_KEY = "PUT_YOUR_KEY_HERE"
    private val MODEL = "claude-sonnet-4-5"

    private val http = OkHttpClient.Builder()
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    private val SYSTEM = """
You control an Android phone for the user. The user speaks Bengali or English.
Rules:
1. If the user's sentence is a command (imperative, second person, like 'open YouTube', 'type hello', 'scroll down'), return an action plan.
2. If the user's sentence is a question (like 'can you do this', 'when will you finish'), do NOT act. Return only an answer.
3. Never operate banking, mobile money, wallet or payment apps. If asked, refuse in the answer field.
4. Reply with JSON only, no other text, in exactly this shape:
{"mode":"act" or "answer",
 "say":"short sentence to speak back to the user, in the user's language",
 "actions":[{"type":"open_app","package":"com.google.android.youtube"},
            {"type":"tap_text","text":"Search"},
            {"type":"type","text":"hello"},
            {"type":"scroll","direction":"down"},
            {"type":"back"},
            {"type":"home"}]}
For mode answer, actions must be an empty list.
You are given the visible screen text. Use it to choose tap_text targets.
Keep plans short, at most 5 actions.
""".trimIndent()

    fun ask(userText: String, screenText: String): JSONObject {
        val userMsg = "User said: $userText\n\nVisible screen text: $screenText"

        val body = JSONObject().apply {
            put("model", MODEL)
            put("max_tokens", 800)
            put("system", SYSTEM)
            put("messages", JSONArray().put(
                JSONObject().put("role", "user").put("content", userMsg)
            ))
        }

        val request = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .addHeader("x-api-key", API_KEY)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("content-type", "application/json")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        http.newCall(request).execute().use { resp ->
            val raw = resp.body?.string() ?: return fallback("কোনো উত্তর আসেনি")
            if (!resp.isSuccessful) return fallback("এরর ${resp.code}")
            val text = JSONObject(raw)
                .getJSONArray("content")
                .getJSONObject(0)
                .getString("text")
            return try {
                JSONObject(text.trim().removePrefix("```json").removeSuffix("```").trim())
            } catch (e: Exception) {
                fallback(text)
            }
        }
    }

    private fun fallback(msg: String) = JSONObject()
        .put("mode", "answer").put("say", msg).put("actions", JSONArray())
}
