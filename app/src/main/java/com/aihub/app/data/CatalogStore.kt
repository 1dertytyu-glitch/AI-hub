package com.aihub.app.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class PromptTemplate(
    val id: String,
    val title: String,
    val category: String,
    val body: String,
    val builtIn: Boolean = false
)

class CatalogStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun exportStateJson(themeMode: String): String {
        val raw = prefs.getString(KEY_CATALOG_STATE, null)
        val obj = runCatching { if (raw != null) JSONObject(raw) else JSONObject() }
            .getOrDefault(JSONObject())
        obj.put("theme", themeMode)
        return obj.toString()
    }

    fun hasSavedState(): Boolean = prefs.contains(KEY_CATALOG_STATE)

    fun saveStateFromJson(rawJson: String) {
        runCatching {
            val incoming = JSONObject(rawJson)
            val safe = JSONObject().apply {
                put("version", 2)
                put("custom", incoming.optJSONArray("custom") ?: JSONArray())
                put("favs", incoming.optJSONArray("favs") ?: JSONArray())
                put("recent", incoming.optJSONArray("recent") ?: JSONArray())
                put("notes", incoming.optJSONObject("notes") ?: JSONObject())
                put("stats", incoming.optJSONObject("stats") ?: JSONObject())
            }
            prefs.edit().putString(KEY_CATALOG_STATE, safe.toString()).apply()
        }
    }

    fun addCustomAI(name: String, url: String, cat: String, pricing: String, auth: String, desc: String) {
        val raw = prefs.getString(KEY_CATALOG_STATE, null)
        val obj = runCatching { if (raw != null) JSONObject(raw) else JSONObject() }
            .getOrDefault(JSONObject())
        val custom = obj.optJSONArray("custom") ?: JSONArray()

        val entry = JSONObject().apply {
            put("id", "custom_${System.currentTimeMillis()}")
            put("name", name.take(48))
            put("url", url)
            put("cat", cat)
            put("pricing", pricing)
            put("auth", auth)
            put("lang", "multi")
            put("device", "mobile")
            put("oss", false)
            put("freeNote", "Своя")
            put("desc", desc.take(90))
            put("tags", "своя добавлено")
        }

        val updated = JSONArray().apply { put(entry) }
        for (i in 0 until custom.length()) {
            updated.put(custom.opt(i))
        }
        obj.put("version", 2)
        obj.put("custom", updated)
        prefs.edit().putString(KEY_CATALOG_STATE, obj.toString()).apply()
    }

    // --- Prompt Library ---
    fun getPrompts(): List<PromptTemplate> {
        val custom = loadCustomPrompts()
        return custom + BUILT_IN_PROMPTS
    }

    fun addPrompt(title: String, category: String, body: String) {
        val list = loadCustomPrompts().toMutableList()
        list.add(
            0,
            PromptTemplate(
                id = "p_${System.currentTimeMillis()}",
                title = title.trim().take(50),
                category = category.trim().ifEmpty { "Общее" },
                body = body.trim(),
                builtIn = false
            )
        )
        saveCustomPrompts(list)
    }

    fun deletePrompt(id: String) {
        val filtered = loadCustomPrompts().filterNot { it.id == id }
        saveCustomPrompts(filtered)
    }

    private fun loadCustomPrompts(): List<PromptTemplate> {
        val raw = prefs.getString(KEY_PROMPTS, null) ?: return emptyList()
        val out = mutableListOf<PromptTemplate>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val title = o.optString("title")
                val body = o.optString("body")
                if (id.isNotBlank() && title.isNotBlank() && body.isNotBlank()) {
                    out.add(
                        PromptTemplate(
                            id = id,
                            title = title,
                            category = o.optString("category", "Общее"),
                            body = body,
                            builtIn = false
                        )
                    )
                }
            }
        }
        return out
    }

    private fun saveCustomPrompts(list: List<PromptTemplate>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("title", p.title)
                put("category", p.category)
                put("body", p.body)
            })
        }
        prefs.edit().putString(KEY_PROMPTS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "aihub_catalog_store_v2"
        private const val KEY_CATALOG_STATE = "catalog_state_json"
        private const val KEY_PROMPTS = "custom_prompts_json"

        val BUILT_IN_PROMPTS = listOf(
            PromptTemplate(
                id = "bi_summary",
                title = "Краткая выжимка",
                category = "Учёба",
                body = "Сделай краткую структурированную выжимку текста ниже: главная мысль (1 предложение), 5 ключевых тезисов и практический вывод.\n\n",
                builtIn = true
            ),
            PromptTemplate(
                id = "bi_explain",
                title = "Объясни простыми словами",
                category = "Учёба",
                body = "Объясни эту тему простыми словами, без воды и заумных терминов, с 1 понятным примером из жизни:\n\n",
                builtIn = true
            ),
            PromptTemplate(
                id = "bi_codereview",
                title = "Жёсткое ревью кода",
                category = "Код",
                body = "Проведи техническое ревью кода ниже. Найди баги, граничные случаи, проблемы безопасности/производительности и предложи исправленную версию без лишней воды:\n\n",
                builtIn = true
            ),
            PromptTemplate(
                id = "bi_rewrite",
                title = "Улучши текст (живой стиль)",
                category = "Текст",
                body = "Отредактируй текст ниже: убери канцелярит, воду и повторы, сделай его ясным и естественным, сохранив смысл и факты:\n\n",
                builtIn = true
            ),
            PromptTemplate(
                id = "bi_translate",
                title = "Естественный перевод",
                category = "Перевод",
                body = "Переведи текст ниже максимально естественно, сохраняя тон и технические термины (без дословной кальки):\n\n",
                builtIn = true
            ),
            PromptTemplate(
                id = "bi_imgprompt",
                title = "Промпт для генерации фото",
                category = "Картинки",
                body = "Напиши детальный промпт на английском языке для фотореалистичной генерации изображения (композиция, свет, объектив, фактуры, без клише): ",
                builtIn = true
            )
        )
    }
}
