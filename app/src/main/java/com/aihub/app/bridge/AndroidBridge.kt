package com.aihub.app.bridge

import android.webkit.JavascriptInterface

class AndroidBridge(
    private val onOpenInNewTab: (url: String, title: String, desktopMode: Boolean) -> Unit,
    private val onOpenInChromeTab: (url: String) -> Unit,
    private val onSaveBase64File: (token: String, base64Data: String, mimeType: String, fileName: String) -> Unit,
    private val onCopyText: (text: String) -> Unit,
    private val onSaveCatalogState: (json: String) -> Unit,
    private val onOpenSettings: () -> Unit,
    private val onOpenUnifiedChat: () -> Unit,
    private val onOpenPrompts: () -> Unit
) {
    @JavascriptInterface
    fun openInNewTab(url: String?, title: String?) {
        val safeUrl = url?.trim().orEmpty()
        if (isHttpUrl(safeUrl)) {
            onOpenInNewTab(safeUrl, title?.trim().orEmpty().ifEmpty { safeUrl }, false)
        }
    }

    @JavascriptInterface
    fun openInDesktopTab(url: String?, title: String?) {
        val safeUrl = url?.trim().orEmpty()
        if (isHttpUrl(safeUrl)) {
            onOpenInNewTab(safeUrl, title?.trim().orEmpty().ifEmpty { safeUrl }, true)
        }
    }

    @JavascriptInterface
    fun openInChromeTab(url: String?) {
        val safeUrl = url?.trim().orEmpty()
        if (isHttpUrl(safeUrl)) {
            onOpenInChromeTab(safeUrl)
        }
    }

    @JavascriptInterface
    fun saveBase64File(token: String?, base64Data: String?, mimeType: String?, fileName: String?) {
        val t = token ?: return
        val data = base64Data ?: return
        val mime = mimeType?.ifBlank { "application/octet-stream" } ?: "application/octet-stream"
        val name = fileName?.ifBlank { "ai_download" } ?: "ai_download"
        onSaveBase64File(t, data, mime, name)
    }

    @JavascriptInterface
    fun copyText(text: String?) {
        if (!text.isNullOrEmpty()) {
            onCopyText(text)
        }
    }

    @JavascriptInterface
    fun saveCatalogState(json: String?) {
        if (!json.isNullOrEmpty() && json.length < MAX_CATALOG_JSON_CHARS) {
            onSaveCatalogState(json)
        }
    }

    @JavascriptInterface
    fun openSettings() {
        onOpenSettings()
    }

    @JavascriptInterface
    fun openUnifiedChat() {
        onOpenUnifiedChat()
    }

    @JavascriptInterface
    fun openPrompts() {
        onOpenPrompts()
    }

    private fun isHttpUrl(url: String): Boolean =
        url.startsWith("https://") || url.startsWith("http://")

    companion object {
        private const val MAX_CATALOG_JSON_CHARS = 512_000
    }
}
