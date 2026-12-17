package com.aihub.app.web

import android.webkit.WebView

data class BrowserTab(
    val id: Long,
    var url: String,
    var title: String = "Загрузка...",
    var isDesktopMode: Boolean = false,
    var isPinned: Boolean = false,
    var zoomPercent: Int = 100,
    var lastError: String? = null,
    var webView: WebView? = null
) {
    val isCatalog: Boolean
        get() = url.startsWith(CATALOG_ORIGIN)

    companion object {
        const val CATALOG_ORIGIN = "https://appassets.androidplatform.net"
        const val CATALOG_URL = "$CATALOG_ORIGIN/assets/catalog/index.html"
    }
}
