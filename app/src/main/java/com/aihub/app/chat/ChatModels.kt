package com.aihub.app.chat

import org.json.JSONArray
import org.json.JSONObject

enum class ProviderType(val displayName: String) {
    OPENROUTER("OpenRouter"),
    GROQ("Groq"),
    GEMINI("Google AI Studio"),
    CUSTOM("Custom OpenAI");

    companion object {
        fun fromName(name: String): ProviderType =
            values().firstOrNull { it.name.equals(name, ignoreCase = true) } ?: OPENROUTER
    }
}

data class FallbackSlot(
    val id: String,
    val provider: ProviderType,
    val model: String,
    var enabled: Boolean = true
) {
    val label: String
        get() = "${provider.displayName} · $model"

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("provider", provider.name)
        put("model", model)
        put("enabled", enabled)
    }

    companion object {
        fun fromJson(obj: JSONObject): FallbackSlot? {
            val model = obj.optString("model").trim()
            if (model.isEmpty()) return null
            val provider = ProviderType.fromName(obj.optString("provider"))
            val id = obj.optString("id").ifBlank { "${provider.name}_$model" }
            return FallbackSlot(id, provider, model, obj.optBoolean("enabled", true))
        }
    }
}

data class ChatMessage(
    val id: String,
    val role: String, // "user", "assistant", "notice"
    val content: String,
    val providerLabel: String = "",
    val modelId: String = "",
    val latencyMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("role", role)
        put("content", content)
        put("providerLabel", providerLabel)
        put("modelId", modelId)
        put("latencyMs", latencyMs)
        put("timestamp", timestamp)
    }

    companion object {
        fun fromJson(obj: JSONObject): ChatMessage? {
            val role = obj.optString("role")
            val content = obj.optString("content")
            if (role.isBlank()) return null
            return ChatMessage(
                id = obj.optString("id").ifBlank { "m_${System.nanoTime()}" },
                role = role,
                content = content,
                providerLabel = obj.optString("providerLabel"),
                modelId = obj.optString("modelId"),
                latencyMs = obj.optLong("latencyMs", 0L),
                timestamp = obj.optLong("timestamp", System.currentTimeMillis())
            )
        }
    }
}

data class ChatSession(
    val id: String,
    var title: String,
    val messages: MutableList<ChatMessage> = mutableListOf(),
    var updatedAt: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("updatedAt", updatedAt)
        val arr = JSONArray()
        messages.takeLast(120).forEach { arr.put(it.toJson()) }
        put("messages", arr)
    }

    companion object {
        fun fromJson(obj: JSONObject): ChatSession? {
            val id = obj.optString("id")
            if (id.isBlank()) return null
            val title = obj.optString("title", "Новый чат")
            val msgs = mutableListOf<ChatMessage>()
            val arr = obj.optJSONArray("messages")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { ChatMessage.fromJson(it)?.let(msgs::add) }
                }
            }
            return ChatSession(id, title, msgs, obj.optLong("updatedAt", System.currentTimeMillis()))
        }
    }
}
