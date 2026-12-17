package com.aihub.app.chat

import android.os.Handler
import android.os.Looper
import com.aihub.app.data.AppSettings
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class ChatFallbackEngine(private val settings: AppSettings) {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val activeConnection = AtomicReference<HttpURLConnection?>(null)
    private val cancelled = AtomicBoolean(false)

    interface Callback {
        fun onAttempting(slot: FallbackSlot, attemptIndex: Int, total: Int)
        fun onFallbackSwitch(fromSlot: FallbackSlot, toSlot: FallbackSlot, reason: String)
        fun onSuccess(slot: FallbackSlot, text: String, latencyMs: Long)
        fun onAllFailed(errorsSummary: String)
        fun onCancelled()
    }

    data class ModelFetchResult(
        val slots: List<FallbackSlot>,
        val report: String
    )

    fun cancel() {
        cancelled.set(true)
        runCatching { activeConnection.getAndSet(null)?.disconnect() }
    }

    fun sendWithFallback(
        history: List<ChatMessage>,
        orderedSlots: List<FallbackSlot>,
        systemPrompt: String,
        callback: Callback
    ) {
        cancelled.set(false)
        executor.execute {
            if (orderedSlots.isEmpty()) {
                mainHandler.post { callback.onAllFailed("Цепочка моделей пуста. Добавь модели в настройках чата (⚙).") }
                return@execute
            }

            val errors = mutableListOf<String>()
            var previousSlot: FallbackSlot? = null

            for ((idx, slot) in orderedSlots.withIndex()) {
                if (cancelled.get()) {
                    mainHandler.post { callback.onCancelled() }
                    return@execute
                }

                val apiKey = settings.getApiKey(slot.provider)
                if (slot.provider != ProviderType.CUSTOM && apiKey.isEmpty()) {
                    val reason = "нет API-ключа"
                    errors.add("${slot.label}: $reason")
                    if (previousSlot != null) {
                        val prev = previousSlot
                        mainHandler.post { callback.onFallbackSwitch(prev, slot, reason) }
                    }
                    previousSlot = slot
                    continue
                }

                if (idx > 0 && previousSlot != null && errors.isNotEmpty()) {
                    val lastReason = errors.last().substringAfter(": ")
                    val prev = previousSlot
                    mainHandler.post { callback.onFallbackSwitch(prev, slot, lastReason) }
                }

                mainHandler.post { callback.onAttempting(slot, idx + 1, orderedSlots.size) }

                val effectiveSystem = if (idx > 0) {
                    val handoff = "Примечание: предыдущая модель не смогла ответить из-за лимита или ошибки. " +
                        "Ты продолжаешь тот же самый диалог, видя всю историю переписки. Отвечай естественно и по контексту."
                    if (systemPrompt.isNotBlank()) "$systemPrompt\n\n$handoff" else handoff
                } else {
                    systemPrompt
                }

                val start = System.currentTimeMillis()
                try {
                    val reply = when (slot.provider) {
                        ProviderType.OPENROUTER -> callOpenAiCompatible(
                            endpoint = "https://openrouter.ai/api/v1/chat/completions",
                            apiKey = apiKey,
                            model = slot.model,
                            systemPrompt = effectiveSystem,
                            history = history,
                            extraHeaders = mapOf(
                                "HTTP-Referer" to "https://github.com/1dertytyu-glitch/AI-hub",
                                "X-Title" to "AI Hub Android"
                            )
                        )
                        ProviderType.GROQ -> callOpenAiCompatible(
                            endpoint = "https://api.groq.com/openai/v1/chat/completions",
                            apiKey = apiKey,
                            model = slot.model,
                            systemPrompt = effectiveSystem,
                            history = history
                        )
                        ProviderType.GEMINI -> callGemini(
                            apiKey = apiKey,
                            model = slot.model,
                            systemPrompt = effectiveSystem,
                            history = history
                        )
                        ProviderType.CUSTOM -> {
                            val base = normalizeBaseUrl(settings.customBaseUrl)
                            if (base.isEmpty()) throw IllegalStateException("не задан URL сервера")
                            if (base.startsWith("http://")) {
                                throw IllegalStateException("cleartext HTTP отключён (нужен https://)")
                            }
                            callOpenAiCompatible(
                                endpoint = "$base/chat/completions",
                                apiKey = apiKey,
                                model = slot.model,
                                systemPrompt = effectiveSystem,
                                history = history
                            )
                        }
                    }

                    if (cancelled.get()) {
                        mainHandler.post { callback.onCancelled() }
                        return@execute
                    }

                    val elapsed = System.currentTimeMillis() - start
                    mainHandler.post { callback.onSuccess(slot, reply, elapsed) }
                    return@execute
                } catch (e: Exception) {
                    if (cancelled.get()) {
                        mainHandler.post { callback.onCancelled() }
                        return@execute
                    }
                    val reason = when (e) {
                        is SocketTimeoutException -> "таймаут ожидания ответа"
                        else -> e.message?.take(140) ?: e.javaClass.simpleName
                    }
                    errors.add("${slot.label}: $reason")
                    previousSlot = slot
                }
            }

            val summary = errors.joinToString("\n• ", prefix = "• ")
            mainHandler.post { callback.onAllFailed(summary) }
        }
    }

    fun fetchAvailableModels(onResult: (ModelFetchResult) -> Unit) {
        executor.execute {
            val found = mutableListOf<FallbackSlot>()
            val lines = mutableListOf<String>()

            // 1. OpenRouter (supports listing free models even with key validation)
            val orKey = settings.getApiKey(ProviderType.OPENROUTER)
            if (orKey.isNotEmpty()) {
                runCatching {
                    val body = httpGet("https://openrouter.ai/api/v1/models", mapOf("Authorization" to "Bearer $orKey"))
                    val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
                    val freeIds = mutableListOf<String>()
                    for (i in 0 until data.length()) {
                        val m = data.optJSONObject(i) ?: continue
                        val id = m.optString("id")
                        val pricing = m.optJSONObject("pricing")
                        val promptFree = pricing?.optString("prompt") == "0" || pricing?.optDouble("prompt", 1.0) == 0.0
                        val compFree = pricing?.optString("completion") == "0" || pricing?.optDouble("completion", 1.0) == 0.0
                        if (id.endsWith(":free") || (promptFree && compFree)) {
                            freeIds.add(id)
                        }
                    }
                    // Prioritize strong versatile free families when present
                    val priority = listOf("deepseek", "qwen", "llama", "gemini", "mistral", "gemma")
                    val sorted = freeIds.sortedBy { id ->
                        val lower = id.lowercase()
                        val idx = priority.indexOfFirst { lower.contains(it) }
                        if (idx == -1) 99 else idx
                    }.take(6)

                    sorted.forEachIndexed { idx, id ->
                        found.add(FallbackSlot("or_$idx", ProviderType.OPENROUTER, id, true))
                    }
                    lines.add("OpenRouter: OK (найдено ${freeIds.size} free, добавлено ${sorted.size})")
                }.onFailure { e ->
                    lines.add("OpenRouter: ошибка (${e.message?.take(80)})")
                }
            } else {
                lines.add("OpenRouter: ключ не указан")
            }

            // 2. Groq
            val groqKey = settings.getApiKey(ProviderType.GROQ)
            if (groqKey.isNotEmpty()) {
                runCatching {
                    val body = httpGet("https://api.groq.com/openai/v1/models", mapOf("Authorization" to "Bearer $groqKey"))
                    val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
                    val ids = mutableListOf<String>()
                    for (i in 0 until data.length()) {
                        val m = data.optJSONObject(i) ?: continue
                        val id = m.optString("id")
                        val lower = id.lowercase()
                        // Skip audio/whisper/guard/tts models
                        if (id.isNotBlank() &&
                            !lower.contains("whisper") &&
                            !lower.contains("tts") &&
                            !lower.contains("guard") &&
                            !lower.contains("orpheus") &&
                            !lower.contains("embed")
                        ) {
                            ids.add(id)
                        }
                    }
                    val pick = ids.sortedBy { id ->
                        when {
                            id.contains("70b") -> 0
                            id.contains("qwen") -> 1
                            id.contains("llama") -> 2
                            id.contains("gemma") -> 3
                            else -> 4
                        }
                    }.take(4)
                    pick.forEachIndexed { idx, id ->
                        found.add(FallbackSlot("groq_$idx", ProviderType.GROQ, id, true))
                    }
                    lines.add("Groq: OK (добавлено ${pick.size} из ${ids.size})")
                }.onFailure { e ->
                    lines.add("Groq: ошибка (${e.message?.take(80)})")
                }
            } else {
                lines.add("Groq: ключ не указан")
            }

            // 3. Google AI Studio (Gemini)
            val gemKey = settings.getApiKey(ProviderType.GEMINI)
            if (gemKey.isNotEmpty()) {
                runCatching {
                    val encoded = URLEncoder.encode(gemKey, "UTF-8")
                    val body = httpGet("https://generativelanguage.googleapis.com/v1beta/models?key=$encoded")
                    val arr = JSONObject(body).optJSONArray("models") ?: JSONArray()
                    val ids = mutableListOf<String>()
                    for (i in 0 until arr.length()) {
                        val m = arr.optJSONObject(i) ?: continue
                        val methods = m.optJSONArray("supportedGenerationMethods") ?: continue
                        var canGenerate = false
                        for (j in 0 until methods.length()) {
                            if (methods.optString(j) == "generateContent") canGenerate = true
                        }
                        if (!canGenerate) continue
                        val name = m.optString("name").removePrefix("models/")
                        val lower = name.lowercase()
                        if (lower.contains("gemini") &&
                            !lower.contains("embedding") &&
                            !lower.contains("tts") &&
                            !lower.contains("image") &&
                            !lower.contains("aqa")
                        ) {
                            ids.add(name)
                        }
                    }
                    val pick = ids.sortedBy { id ->
                        when {
                            id.contains("flash") && !id.contains("8b") -> 0
                            id.contains("pro") -> 1
                            else -> 2
                        }
                    }.take(3)
                    pick.forEachIndexed { idx, id ->
                        found.add(FallbackSlot("gem_$idx", ProviderType.GEMINI, id, true))
                    }
                    lines.add("Gemini API: OK (добавлено ${pick.size} из ${ids.size})")
                }.onFailure { e ->
                    lines.add("Gemini API: ошибка (${e.message?.take(80)})")
                }
            } else {
                lines.add("Gemini API: ключ не указан")
            }

            // 4. Custom OpenAI endpoint
            val customBase = normalizeBaseUrl(settings.customBaseUrl)
            if (customBase.startsWith("https://")) {
                runCatching {
                    val headers = mutableMapOf<String, String>()
                    val cKey = settings.getApiKey(ProviderType.CUSTOM)
                    if (cKey.isNotEmpty()) headers["Authorization"] = "Bearer $cKey"
                    val body = httpGet("$customBase/models", headers)
                    val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
                    val takeCount = data.length().coerceAtMost(2)
                    for (i in 0 until takeCount) {
                        val id = data.optJSONObject(i)?.optString("id").orEmpty()
                        if (id.isNotBlank()) found.add(FallbackSlot("custom_$i", ProviderType.CUSTOM, id, true))
                    }
                    lines.add("Custom API: OK (добавлено $takeCount)")
                }.onFailure { e ->
                    lines.add("Custom API: ошибка (${e.message?.take(80)})")
                }
            }

            mainHandler.post { onResult(ModelFetchResult(found, lines.joinToString("\n"))) }
        }
    }

    private fun callOpenAiCompatible(
        endpoint: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        extraHeaders: Map<String, String> = emptyMap()
    ): String {
        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        val trimmed = history.filter { it.role == "user" || it.role == "assistant" }.takeLast(MAX_CONTEXT_MESSAGES)
        trimmed.forEach { msg ->
            messages.put(JSONObject().put("role", msg.role).put("content", msg.content))
        }

        val body = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", 0.7)
        }

        val headers = mutableMapOf("Content-Type" to "application/json")
        if (apiKey.isNotEmpty()) headers["Authorization"] = "Bearer $apiKey"
        headers.putAll(extraHeaders)

        val responseText = httpPost(endpoint, body.toString(), headers)
        val json = JSONObject(responseText)
        val errObj = json.optJSONObject("error")
        if (errObj != null) {
            throw IllegalStateException(errObj.optString("message", "API error"))
        }
        val choices = json.optJSONArray("choices")
            ?: throw IllegalStateException("пустой ответ (нет choices)")
        if (choices.length() == 0) throw IllegalStateException("пустой список choices")
        val content = choices.getJSONObject(0).optJSONObject("message")?.optString("content").orEmpty().trim()
        if (content.isEmpty()) throw IllegalStateException("пустой текст ответа")
        return content
    }

    private fun callGemini(
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessage>
    ): String {
        val cleanModel = model.removePrefix("models/").trim()
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$encodedKey"

        // Merge consecutive same-role messages so Gemini REST API accepts strict alternation
        val merged = mutableListOf<Pair<String, String>>()
        val trimmed = history.filter { it.role == "user" || it.role == "assistant" }.takeLast(MAX_CONTEXT_MESSAGES)
        for (msg in trimmed) {
            val gRole = if (msg.role == "assistant") "model" else "user"
            if (merged.isNotEmpty() && merged.last().first == gRole) {
                val prev = merged.removeAt(merged.lastIndex)
                merged.add(gRole to (prev.second + "\n\n" + msg.content))
            } else {
                merged.add(gRole to msg.content)
            }
        }
        // Gemini requires the first content item to be "user"
        while (merged.isNotEmpty() && merged.first().first != "user") {
            merged.removeAt(0)
        }

        val contents = JSONArray()
        for ((role, text) in merged) {
            contents.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", text)))
            )
        }

        val body = JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put(
                    "system_instruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                )
            }
            put("contents", contents)
            put("generationConfig", JSONObject().put("temperature", 0.7))
        }

        val responseText = httpPost(endpoint, body.toString(), mapOf("Content-Type" to "application/json"))
        val json = JSONObject(responseText)
        val candidates = json.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val block = json.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            throw IllegalStateException(if (block.isNotEmpty()) "блокировка: $block" else "нет candidates")
        }
        val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
            ?: throw IllegalStateException("нет текста в ответе")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val t = parts.optJSONObject(i)?.optString("text").orEmpty()
            if (t.isNotEmpty()) {
                if (sb.isNotEmpty()) sb.append("\n")
                sb.append(t)
            }
        }
        val result = sb.toString().trim()
        if (result.isEmpty()) throw IllegalStateException("пустой ответ модели")
        return result
    }

    private fun httpGet(urlStr: String, headers: Map<String, String> = emptyMap()): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException(formatHttpError(code, body))
            }
            body
        } finally {
            conn.disconnect()
        }
    }

    private fun httpPost(urlStr: String, jsonBody: String, headers: Map<String, String>): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        activeConnection.set(conn)
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(jsonBody)
                writer.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException(formatHttpError(code, body))
            }
            body
        } finally {
            activeConnection.compareAndSet(conn, null)
            conn.disconnect()
        }
    }

    private fun formatHttpError(code: Int, body: String): String {
        val shortMsg = runCatching {
            val json = JSONObject(body)
            val err = json.optJSONObject("error")
            err?.optString("message")?.ifBlank { null }
                ?: json.optString("message").ifBlank { null }
        }.getOrNull() ?: ""

        val human = when (code) {
            401 -> "неверный ключ (401)"
            402 -> "исчерпан баланс (402)"
            403 -> "нет доступа (403)"
            404 -> "модель не найдена (404)"
            429 -> "лимит запросов (429)"
            in 500..599 -> "ошибка сервера ($code)"
            else -> "HTTP $code"
        }
        return if (shortMsg.isNotBlank()) "$human: ${shortMsg.take(80)}" else human
    }

    private fun normalizeBaseUrl(raw: String): String = raw.trim().trimEnd('/')

    fun shutdown() {
        cancel()
        executor.shutdownNow()
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 45_000
        private const val MAX_CONTEXT_MESSAGES = 24
    }
}
