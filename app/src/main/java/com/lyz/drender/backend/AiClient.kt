package com.lyz.drender.backend

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object AiClient {
    data class Config(
        val baseUrl: String,
        val apiKey: String,
        val model: String
    )

    fun callChat(cfg: Config, systemPrompt: String, userPrompt: String, timeoutMs: Int = 90_000): String {
        var base = cfg.baseUrl.trim().trimEnd('/')
        if (base.endsWith("/chat/completions", ignoreCase = true)) {
            base = base.removeSuffix("/chat/completions").trimEnd('/')
        }
        if (base.contains(":11434") && !base.endsWith("/v1", ignoreCase = true)) {
            base = "$base/v1"
        }
        val endpoint = "$base/chat/completions"
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", systemPrompt))
            .put(JSONObject().put("role", "user").put("content", userPrompt))

        val body = JSONObject()
            .put("model", cfg.model.trim())
            .put("messages", messages)
            .put("temperature", 0.6)
            .toString()

        var lastErr: Exception? = null
        val waits = listOf(0L, 2500L, 5000L)
        for ((idx, wait) in waits.withIndex()) {
            if (wait > 0L) Thread.sleep(wait)
            try {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20_000
                    readTimeout = timeoutMs
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    if (cfg.apiKey.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer ${cfg.apiKey.trim()}")
                    }
                }
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code in 200..299) {
                    val json = JSONObject(raw)
                    return json.getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .optString("content", "")
                }
                lastErr = RuntimeException("HTTP $code: ${raw.take(400)}")
                if (code !in listOf(429, 500, 502, 503, 504) || idx == waits.lastIndex) {
                    throw lastErr
                }
            } catch (e: Exception) {
                lastErr = e
                if (idx == waits.lastIndex) throw e
            }
        }
        throw lastErr ?: RuntimeException("Gagal menghubungi API AI.")
    }

    fun extractHtml(raw: String): String {
        val fenced = Regex("""```html\s*([\s\S]*?)```""", RegexOption.IGNORE_CASE).find(raw)
        if (fenced != null) return fenced.groupValues[1].trim()
        val anyFence = Regex("""```\s*(<!doctype[\s\S]*?</html>)```""", RegexOption.IGNORE_CASE).find(raw)
        if (anyFence != null) return anyFence.groupValues[1].trim()
        val direct = Regex("""(<!doctype\s+html[\s\S]*?</html>|<html[\s\S]*?</html>)""", RegexOption.IGNORE_CASE).find(raw)
        if (direct != null) return direct.groupValues[1].trim()
        return raw.trim()
    }
}
