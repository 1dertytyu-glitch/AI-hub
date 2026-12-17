package com.aihub.app.data

import android.content.Context
import android.content.SharedPreferences
import com.aihub.app.chat.ChatSession
import com.aihub.app.chat.FallbackSlot
import com.aihub.app.chat.ProviderType
import org.json.JSONArray
import org.json.JSONObject

data class SavedTabState(
    val url: String,
    val title: String,
    val isDesktopMode: Boolean,
    val isPinned: Boolean,
    val zoomPercent: Int
)

class AppSettings(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // --- General UI & Browser settings ---
    var themeMode: String
        get() = prefs.getString(KEY_THEME, THEME_NAVY) ?: THEME_NAVY
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    var reuseTabByHost: Boolean
        get() = prefs.getBoolean(KEY_REUSE_TAB, true)
        set(value) = prefs.edit().putBoolean(KEY_REUSE_TAB, value).apply()

    var restoreTabsOnStart: Boolean
        get() = prefs.getBoolean(KEY_RESTORE_TABS, true)
        set(value) = prefs.edit().putBoolean(KEY_RESTORE_TABS, value).apply()

    var autoOpenOAuthChrome: Boolean
        get() = prefs.getBoolean(KEY_AUTO_OAUTH, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_OAUTH, value).apply()

    var keepScreenOn: Boolean
        get() = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, value).apply()

    var defaultZoomPercent: Int
        get() = prefs.getInt(KEY_DEFAULT_ZOOM, 100).coerceIn(50, 200)
        set(value) = prefs.edit().putInt(KEY_DEFAULT_ZOOM, value.coerceIn(50, 200)).apply()

    // --- Browser tabs persistence ---
    fun saveTabs(tabs: List<SavedTabState>, activeIndex: Int) {
        val arr = JSONArray()
        tabs.forEach { t ->
            arr.put(JSONObject().apply {
                put("url", t.url)
                put("title", t.title)
                put("desktop", t.isDesktopMode)
                put("pinned", t.isPinned)
                put("zoom", t.zoomPercent)
            })
        }
        prefs.edit()
            .putString(KEY_SAVED_TABS, arr.toString())
            .putInt(KEY_ACTIVE_TAB_IDX, activeIndex)
            .apply()
    }

    fun loadTabs(): Pair<List<SavedTabState>, Int> {
        val raw = prefs.getString(KEY_SAVED_TABS, null) ?: return emptyList<SavedTabState>() to 0
        val out = mutableListOf<SavedTabState>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val url = o.optString("url").trim()
                if (!url.startsWith("http://") && !url.startsWith("https://")) continue
                out.add(
                    SavedTabState(
                        url = url,
                        title = o.optString("title", url),
                        isDesktopMode = o.optBoolean("desktop", false),
                        isPinned = o.optBoolean("pinned", false),
                        zoomPercent = o.optInt("zoom", 100).coerceIn(50, 200)
                    )
                )
            }
        }
        val idx = prefs.getInt(KEY_ACTIVE_TAB_IDX, 0).coerceIn(0, (out.size - 1).coerceAtLeast(0))
        return out to idx
    }

    // --- Unified Chat API keys (never exposed to WebView/JS) ---
    fun getApiKey(provider: ProviderType): String = when (provider) {
        ProviderType.OPENROUTER -> prefs.getString(KEY_API_OPENROUTER, "").orEmpty().trim()
        ProviderType.GROQ -> prefs.getString(KEY_API_GROQ, "").orEmpty().trim()
        ProviderType.GEMINI -> prefs.getString(KEY_API_GEMINI, "").orEmpty().trim()
        ProviderType.CUSTOM -> prefs.getString(KEY_API_CUSTOM, "").orEmpty().trim()
    }

    fun setApiKey(provider: ProviderType, key: String) {
        val prefKey = when (provider) {
            ProviderType.OPENROUTER -> KEY_API_OPENROUTER
            ProviderType.GROQ -> KEY_API_GROQ
            ProviderType.GEMINI -> KEY_API_GEMINI
            ProviderType.CUSTOM -> KEY_API_CUSTOM
        }
        prefs.edit().putString(prefKey, key.trim()).apply()
    }

    var customBaseUrl: String
        get() = prefs.getString(KEY_CUSTOM_BASE_URL, "").orEmpty().trim()
        set(value) = prefs.edit().putString(KEY_CUSTOM_BASE_URL, value.trim()).apply()

    var chatSystemPrompt: String
        get() = prefs.getString(
            KEY_CHAT_SYSTEM_PROMPT,
            "Отвечай понятно, точно и по делу на русском языке, если не попросили иначе."
        ).orEmpty()
        set(value) = prefs.edit().putString(KEY_CHAT_SYSTEM_PROMPT, value.trim()).apply()

    var warnOnFallback: Boolean
        get() = prefs.getBoolean(KEY_WARN_FALLBACK, true)
        set(value) = prefs.edit().putBoolean(KEY_WARN_FALLBACK, value).apply()

    fun saveFallbackChain(slots: List<FallbackSlot>) {
        val arr = JSONArray()
        slots.forEach { s -> arr.put(s.toJson()) }
        prefs.edit().putString(KEY_FALLBACK_CHAIN, arr.toString()).apply()
    }

    fun loadFallbackChain(): List<FallbackSlot> {
        val raw = prefs.getString(KEY_FALLBACK_CHAIN, null) ?: return emptyList()
        val out = mutableListOf<FallbackSlot>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                FallbackSlot.fromJson(obj)?.let { out.add(it) }
            }
        }
        return out
    }

    fun saveChatSessions(sessions: List<ChatSession>) {
        val arr = JSONArray()
        // Keep last 40 sessions to avoid unbounded SharedPreferences growth
        sessions.take(40).forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_CHAT_SESSIONS, arr.toString()).apply()
    }

    fun loadChatSessions(): List<ChatSession> {
        val raw = prefs.getString(KEY_CHAT_SESSIONS, null) ?: return emptyList()
        val out = mutableListOf<ChatSession>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                ChatSession.fromJson(obj)?.let { out.add(it) }
            }
        }
        return out
    }

    var activeChatId: String
        get() = prefs.getString(KEY_ACTIVE_CHAT_ID, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_ACTIVE_CHAT_ID, value).apply()

    companion object {
        private const val PREFS_NAME = "aihub_settings_v2"
        const val THEME_NAVY = "navy"
        const val THEME_OLED = "oled"
        const val THEME_LIGHT = "light"

        private const val KEY_THEME = "theme_mode"
        private const val KEY_REUSE_TAB = "reuse_tab"
        private const val KEY_RESTORE_TABS = "restore_tabs"
        private const val KEY_AUTO_OAUTH = "auto_oauth"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_DEFAULT_ZOOM = "default_zoom"
        private const val KEY_SAVED_TABS = "saved_tabs"
        private const val KEY_ACTIVE_TAB_IDX = "active_tab_idx"

        private const val KEY_API_OPENROUTER = "api_openrouter"
        private const val KEY_API_GROQ = "api_groq"
        private const val KEY_API_GEMINI = "api_gemini"
        private const val KEY_API_CUSTOM = "api_custom"
        private const val KEY_CUSTOM_BASE_URL = "custom_base_url"
        private const val KEY_CHAT_SYSTEM_PROMPT = "chat_system_prompt"
        private const val KEY_WARN_FALLBACK = "warn_fallback"
        private const val KEY_FALLBACK_CHAIN = "fallback_chain"
        private const val KEY_CHAT_SESSIONS = "chat_sessions"
        private const val KEY_ACTIVE_CHAT_ID = "active_chat_id"
    }
}
