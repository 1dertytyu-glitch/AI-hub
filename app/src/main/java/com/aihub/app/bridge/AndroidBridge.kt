package com.aihub.app.bridge

import android.webkit.JavascriptInterface

class AndroidBridge(
    private val onOpenInNewTab: (url: String, title: String) -> Unit,
    private val onOpenInChromeTab: (url: String) -> Unit,
    private val onSaveBase64File: (token: String, base64Data: String, mimeType: String, fileName: String) -> Unit,
    private val onCopyText: (text: String) -> Unit
) {
    @JavascriptInterface
    fun openInNewTab(url: String?, title: String?) {
        val safeUrl = url?.trim().orEmpty()
        if (safeUrl.startsWith("https://") || safeUrl.startsWith("http://")) {
            onOpenInNewTab(safeUrl, title?.trim().orEmpty().ifEmpty { safeUrl })
        }
    }

    @JavascriptInterface
    fun openInChromeTab(url: String?) {
        val safeUrl = url?.trim().orEmpty()
        if (safeUrl.startsWith("https://") || safeUrl.startsWith("http://")) {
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
}
