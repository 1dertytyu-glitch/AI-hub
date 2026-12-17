package com.aihub.app.web

import android.webkit.WebView

data class BrowserTab(
    val id: Long,
    val webView: WebView,
    var title: String = "Каталог ИИ",
    var url: String = CATALOG_URL,
    var isDesktopMode: Boolean = false,
    var lastError: String? = null
) {
    val isCatalog: Boolean
        get() = url.startsWith(CATALOG_ORIGIN)

    companion object {
        const val CATALOG_ORIGIN = "https://appassets.androidplatform.net"
        const val CATALOG_URL = "$CATALOG_ORIGIN/assets/catalog/index.html"
    }
}
