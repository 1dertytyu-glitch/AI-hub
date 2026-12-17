package com.aihub.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.net.http.SslError
import android.os.Bundle
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewFeature
import com.aihub.app.bridge.AndroidBridge
import com.aihub.app.databinding.ActivityMainBinding
import com.aihub.app.databinding.BottomSheetTabsBinding
import com.aihub.app.ui.TabsAdapter
import com.aihub.app.web.BrowserTab
import com.aihub.app.web.DownloadHandler
import com.google.android.material.bottomsheet.BottomSheetDialog
import java.util.concurrent.atomic.AtomicLong

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var assetLoader: WebViewAssetLoader
    private lateinit var defaultMobileUserAgent: String

    private val tabs = mutableListOf<BrowserTab>()
    private val tabIdSeq = AtomicLong(1L)
    private var activeTab: BrowserTab? = null

    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null
    private var pendingWebPermission: PermissionRequest? = null

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = pendingFileCallback
        pendingFileCallback = null
        if (callback == null) return@registerForActivityResult

        val uris = extractSelectedUris(result.resultCode, result.data)
        callback.onReceiveValue(uris)
    }

    private val runtimePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val req = pendingWebPermission
        pendingWebPermission = null
        if (req == null) return@registerForActivityResult

        val allowed = mutableListOf<String>()
        if (grants[Manifest.permission.RECORD_AUDIO] == true &&
            req.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
        ) {
            allowed.add(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
        }
        if (grants[Manifest.permission.CAMERA] == true &&
            req.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
        ) {
            allowed.add(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
        }
        if (allowed.isNotEmpty()) {
            req.grant(allowed.toTypedArray())
        } else {
            req.deny()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        defaultMobileUserAgent = WebSettings.getDefaultUserAgent(this).replace("; wv", "")

        setupTopBar()
        setupBackNavigation()

        openTab(BrowserTab.CATALOG_URL, getString(R.string.catalog_title))
    }

    private fun setupTopBar() {
        binding.btnHome.setOnClickListener {
            val catalogTab = tabs.firstOrNull { it.isCatalog }
            if (catalogTab != null) {
                switchToTab(catalogTab)
            } else {
                activeTab?.let {
                    it.lastError = null
                    it.webView.loadUrl(BrowserTab.CATALOG_URL)
                    updateUiForActiveTab()
                } ?: openTab(BrowserTab.CATALOG_URL, getString(R.string.catalog_title))
            }
        }

        binding.urlBarContainer.setOnClickListener { showDirectUrlDialog() }

        binding.btnReload.setOnClickListener {
            activeTab?.let { tab ->
                tab.lastError = null
                binding.errorOverlay.visibility = View.GONE
                tab.webView.reload()
            }
        }

        binding.btnTabs.setOnClickListener { showTabsBottomSheet() }
        binding.btnMenu.setOnClickListener { showOverflowMenu(it) }

        binding.btnRetry.setOnClickListener {
            activeTab?.let { tab ->
                tab.lastError = null
                binding.errorOverlay.visibility = View.GONE
                tab.webView.reload()
            }
        }

        binding.btnErrorChrome.setOnClickListener {
            activeTab?.url?.takeIf { it.startsWith("http") && !it.startsWith(BrowserTab.CATALOG_ORIGIN) }
                ?.let { openInChromeCustomTab(it) }
        }

        binding.btnErrorHome.setOnClickListener {
            activeTab?.let { tab ->
                tab.lastError = null
                binding.errorOverlay.visibility = View.GONE
                tab.webView.loadUrl(BrowserTab.CATALOG_URL)
            }
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val current = activeTab
                if (current != null && current.webView.canGoBack()) {
                    current.lastError = null
                    binding.errorOverlay.visibility = View.GONE
                    current.webView.goBack()
                } else if (tabs.size > 1 && current != null) {
                    closeTab(current)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun openTab(url: String, initialTitle: String = "Загрузка..."): BrowserTab {
        if (tabs.size >= MAX_TABS) {
            Toast.makeText(this, "Максимум $MAX_TABS вкладок. Закройте лишнюю.", Toast.LENGTH_SHORT).show()
            showTabsBottomSheet()
            return activeTab ?: tabs.first()
        }

        val webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(ContextCompat.getColor(this@MainActivity, R.color.bg_primary))
        }

        val tab = BrowserTab(
            id = tabIdSeq.getAndIncrement(),
            webView = webView,
            title = initialTitle,
            url = url
        )

        configureWebView(tab)
        tabs.add(tab)
        binding.webViewContainer.addView(webView)
        switchToTab(tab)
        webView.loadUrl(url)
        return tab
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView(tab: BrowserTab) {
        val wv = tab.webView
        with(wv.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            loadWithOverviewMode = true
            useWideViewPort = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = false
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = defaultMobileUserAgent
        }

        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(wv.settings, true)
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)

        wv.addJavascriptInterface(
            AndroidBridge(
                onOpenInNewTab = { targetUrl, title ->
                    runOnUiThread {
                        if (wv.url?.startsWith(BrowserTab.CATALOG_ORIGIN) == true) {
                            openTab(targetUrl, title)
                        }
                    }
                },
                onOpenInChromeTab = { targetUrl ->
                    runOnUiThread {
                        if (wv.url?.startsWith(BrowserTab.CATALOG_ORIGIN) == true) {
                            openInChromeCustomTab(targetUrl)
                        }
                    }
                },
                onSaveBase64File = { token, base64, mime, fileName ->
                    DownloadHandler.saveAuthorizedBase64File(this, token, base64, mime, fileName)
                },
                onCopyText = { text ->
                    runOnUiThread {
                        if (wv.url?.startsWith(BrowserTab.CATALOG_ORIGIN) == true) {
                            copyToClipboard(text)
                        }
                    }
                }
            ),
            "AndroidBridge"
        )

        wv.setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
            DownloadHandler.handleDownload(
                this, wv, downloadUrl, userAgent, contentDisposition, mimeType
            )
        }

        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                return assetLoader.shouldInterceptRequest(request.url)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val uri = request.url
                val scheme = uri.scheme?.lowercase().orEmpty()
                if (scheme == "http" || scheme == "https") {
                    if (isBlockedGoogleOAuth(uri)) {
                        Toast.makeText(
                            this@MainActivity,
                            "Google OAuth блокирует WebView. Открываю в Chrome Tab...",
                            Toast.LENGTH_LONG
                        ).show()
                        openInChromeCustomTab(uri.toString())
                        return true
                    }
                    return false
                }
                return handleExternalScheme(uri)
            }

            override fun onPageFinished(view: WebView, url: String) {
                tab.url = url
                if (!view.title.isNullOrBlank()) {
                    tab.title = view.title!!
                }
                if (tab == activeTab) {
                    binding.progressBar.visibility = View.GONE
                    updateUiForActiveTab()
                }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame) {
                    tab.lastError = "${error.description} (код ${error.errorCode})\n${request.url}"
                    if (tab == activeTab) {
                        showErrorOverlay(tab.lastError!!)
                    }
                }
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: SslError
            ) {
                handler.cancel()
                tab.lastError = "Ошибка SSL-сертификата (${error.primaryError}). Соединение заблокировано."
                if (tab == activeTab) {
                    showErrorOverlay(tab.lastError!!)
                }
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                if (tab == activeTab) {
                    if (newProgress in 1..99) {
                        binding.progressBar.visibility = View.VISIBLE
                        binding.progressBar.progress = newProgress
                    } else {
                        binding.progressBar.visibility = View.GONE
                    }
                }
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                if (!title.isNullOrBlank()) {
                    tab.title = title
                    if (tab == activeTab) {
                        updateUiForActiveTab()
                    }
                }
            }

            override fun onShowFileChooser(
                webView: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams
            ): Boolean {
                pendingFileCallback?.onReceiveValue(null)
                pendingFileCallback = filePathCallback

                val intent = try {
                    fileChooserParams.createIntent().apply {
                        if (fileChooserParams.mode == FileChooserParams.MODE_OPEN_MULTIPLE) {
                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                        }
                    }
                } catch (_: Exception) {
                    Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                }

                return try {
                    fileChooserLauncher.launch(intent)
                    true
                } catch (_: ActivityNotFoundException) {
                    pendingFileCallback = null
                    Toast.makeText(this@MainActivity, "Не найден файловый менеджер", Toast.LENGTH_SHORT).show()
                    false
                }
            }

            override fun onPermissionRequest(request: PermissionRequest) {
                val needed = mutableListOf<String>()
                if (request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE) &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    needed.add(Manifest.permission.RECORD_AUDIO)
                }
                if (request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE) &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    needed.add(Manifest.permission.CAMERA)
                }

                if (needed.isEmpty()) {
                    request.grant(request.resources)
                } else {
                    pendingWebPermission?.deny()
                    pendingWebPermission = request
                    runtimePermissionLauncher.launch(needed.toTypedArray())
                }
            }

            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val tempWebView = WebView(this@MainActivity)
                tempWebView.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        v: WebView,
                        req: WebResourceRequest
                    ): Boolean {
                        val uri = req.url
                        val target = uri.toString()
                        if (isBlockedGoogleOAuth(uri)) {
                            openInChromeCustomTab(target)
                        } else if (target.startsWith("http://") || target.startsWith("https://")) {
                            openTab(target, uri.host ?: target)
                        }
                        v.post { v.destroy() }
                        return true
                    }
                }
                transport.webView = tempWebView
                resultMsg.sendToTarget()
                return true
            }
        }
    }

    private fun isBlockedGoogleOAuth(uri: Uri): Boolean {
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path?.lowercase().orEmpty()
        return host == "accounts.google.com" && (path.contains("oauth") || path.contains("signin"))
    }

    private fun switchToTab(target: BrowserTab) {
        activeTab = target
        for (t in tabs) {
            t.webView.visibility = if (t.id == target.id) View.VISIBLE else View.GONE
        }
        if (target.lastError != null) {
            showErrorOverlay(target.lastError!!)
        } else {
            binding.errorOverlay.visibility = View.GONE
        }
        updateUiForActiveTab()
    }

    private fun closeTab(target: BrowserTab) {
        val index = tabs.indexOfFirst { it.id == target.id }
        if (index == -1) return
        tabs.removeAt(index)
        destroyTabWebView(target)

        if (tabs.isEmpty()) {
            openTab(BrowserTab.CATALOG_URL, getString(R.string.catalog_title))
        } else if (activeTab?.id == target.id) {
            val nextIndex = index.coerceAtMost(tabs.lastIndex)
            switchToTab(tabs[nextIndex])
        } else {
            updateUiForActiveTab()
        }
    }

    private fun closeAllTabs() {
        val snapshot = tabs.toList()
        tabs.clear()
        activeTab = null
        snapshot.forEach { destroyTabWebView(it) }
        openTab(BrowserTab.CATALOG_URL, getString(R.string.catalog_title))
    }

    private fun destroyTabWebView(target: BrowserTab) {
        binding.webViewContainer.removeView(target.webView)
        target.webView.apply {
            stopLoading()
            loadUrl("about:blank")
            clearHistory()
            destroy()
        }
    }

    private fun updateUiForActiveTab() {
        val tab = activeTab ?: return
        binding.btnTabs.text = tabs.size.toString()
        if (tab.isCatalog) {
            binding.tvTitle.text = getString(R.string.catalog_title)
            binding.tvSubtitle.visibility = View.GONE
        } else {
            binding.tvTitle.text = tab.title.ifBlank { tab.url }
            val host = runCatching { Uri.parse(tab.url).host }.getOrNull().orEmpty()
            val suffix = if (tab.isDesktopMode) " · ПК" else ""
            binding.tvSubtitle.text = "$host$suffix"
            binding.tvSubtitle.visibility = if (host.isNotEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun showErrorOverlay(details: String) {
        binding.tvErrorDetails.text = details
        binding.errorOverlay.visibility = View.VISIBLE
    }

    private fun showTabsBottomSheet() {
        val dialog = BottomSheetDialog(this)
        val sheetBinding = BottomSheetTabsBinding.inflate(layoutInflater)
        dialog.setContentView(sheetBinding.root)

        sheetBinding.rvTabs.layoutManager = LinearLayoutManager(this)

        fun refreshList() {
            sheetBinding.rvTabs.adapter = TabsAdapter(
                tabs = tabs.toList(),
                activeTabId = activeTab?.id ?: -1L,
                onSelect = { selected ->
                    switchToTab(selected)
                    dialog.dismiss()
                },
                onClose = { toClose ->
                    closeTab(toClose)
                    if (tabs.size == 1 && tabs.first().isCatalog) {
                        dialog.dismiss()
                    } else {
                        refreshList()
                    }
                }
            )
        }

        sheetBinding.btnNewTab.setOnClickListener {
            openTab(BrowserTab.CATALOG_URL, getString(R.string.catalog_title))
            dialog.dismiss()
        }

        sheetBinding.btnCloseAll.setOnClickListener {
            closeAllTabs()
            dialog.dismiss()
        }

        refreshList()
        dialog.show()
    }

    private fun showOverflowMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menuInflater.inflate(R.menu.menu_browser, popup.menu)
        val tab = activeTab
        popup.menu.findItem(R.id.action_back).isEnabled = tab?.webView?.canGoBack() == true
        popup.menu.findItem(R.id.action_forward).isEnabled = tab?.webView?.canGoForward() == true
        popup.menu.findItem(R.id.action_desktop).isChecked = tab?.isDesktopMode == true
        val isExternalPage = tab != null && !tab.isCatalog
        popup.menu.findItem(R.id.action_open_chrome).isEnabled = isExternalPage
        popup.menu.findItem(R.id.action_copy_url).isEnabled = isExternalPage

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_back -> {
                    tab?.webView?.takeIf { it.canGoBack() }?.goBack()
                    true
                }
                R.id.action_forward -> {
                    tab?.webView?.takeIf { it.canGoForward() }?.goForward()
                    true
                }
                R.id.action_reload -> {
                    tab?.let {
                        it.lastError = null
                        binding.errorOverlay.visibility = View.GONE
                        it.webView.reload()
                    }
                    true
                }
                R.id.action_desktop -> {
                    tab?.let { toggleDesktopMode(it) }
                    true
                }
                R.id.action_open_chrome -> {
                    tab?.url?.let { openInChromeCustomTab(it) }
                    true
                }
                R.id.action_copy_url -> {
                    tab?.url?.let { copyToClipboard(it) }
                    true
                }
                R.id.action_new_tab -> {
                    openTab(BrowserTab.CATALOG_URL, getString(R.string.catalog_title))
                    true
                }
                R.id.action_clear_data -> {
                    confirmClearBrowserData()
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun toggleDesktopMode(tab: BrowserTab) {
        tab.isDesktopMode = !tab.isDesktopMode
        tab.webView.settings.userAgentString = if (tab.isDesktopMode) {
            DESKTOP_USER_AGENT
        } else {
            defaultMobileUserAgent
        }
        tab.webView.reload()
        updateUiForActiveTab()
    }

    private fun showDirectUrlDialog() {
        val currentUrl = activeTab?.takeIf { !it.isCatalog }?.url.orEmpty()
        val input = EditText(this).apply {
            setText(currentUrl)
            hint = "https://..."
            setSingleLine(true)
            setPadding(48, 32, 48, 32)
        }
        AlertDialog.Builder(this)
            .setTitle("Перейти по ссылке")
            .setView(input)
            .setPositiveButton("Открыть") { _, _ ->
                var raw = input.text.toString().trim()
                if (raw.isNotEmpty()) {
                    if (!raw.startsWith("http://") && !raw.startsWith("https://")) {
                        raw = "https://$raw"
                    }
                    activeTab?.let {
                        it.lastError = null
                        binding.errorOverlay.visibility = View.GONE
                        it.webView.loadUrl(raw)
                    }
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun confirmClearBrowserData() {
        AlertDialog.Builder(this)
            .setTitle("Очистить кэш и куки?")
            .setMessage("Вы выйдете из аккаунтов нейросетей в WebView. Сохранённые в каталоге ссылки останутся, если не выбирать полный сброс.")
            .setPositiveButton("Очистить") { _, _ ->
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                tabs.forEach { it.webView.clearCache(true) }
                Toast.makeText(this, "Кэш и куки очищены", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Сбросить всё") { _, _ ->
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
                tabs.forEach { it.webView.clearCache(true) }
                Toast.makeText(this, "Все данные WebView сброшены", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun openInChromeCustomTab(url: String) {
        try {
            val darkParams = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(ContextCompat.getColor(this, R.color.bg_surface))
                .build()
            val intent = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(darkParams)
                .setShowTitle(true)
                .build()
            intent.launchUrl(this, Uri.parse(url))
        } catch (_: Exception) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, "Не найден браузер для открытия ссылки", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun handleExternalScheme(uri: Uri): Boolean {
        return try {
            val intent = if (uri.scheme == "intent") {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
            } else {
                Intent(Intent.ACTION_VIEW, uri)
            }
            startActivity(intent)
            true
        } catch (_: Exception) {
            true
        }
    }

    private fun copyToClipboard(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("AI Hub", text))
        Toast.makeText(this, "Скопировано в буфер", Toast.LENGTH_SHORT).show()
    }

    private fun extractSelectedUris(resultCode: Int, data: Intent?): Array<Uri>? {
        if (resultCode != Activity.RESULT_OK || data == null) return null
        val clip = data.clipData
        if (clip != null && clip.itemCount > 0) {
            return Array(clip.itemCount) { idx -> clip.getItemAt(idx).uri }
        }
        val single = data.data
        if (single != null) return arrayOf(single)
        return WebChromeClient.FileChooserParams.parseResult(resultCode, data)
    }

    override fun onDestroy() {
        pendingFileCallback?.onReceiveValue(null)
        pendingWebPermission?.deny()
        tabs.forEach { destroyTabWebView(it) }
        tabs.clear()
        super.onDestroy()
    }

    companion object {
        private const val MAX_TABS = 8
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
