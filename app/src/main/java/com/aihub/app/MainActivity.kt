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
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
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
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.PopupMenu
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewFeature
import com.aihub.app.bridge.AndroidBridge
import com.aihub.app.chat.ChatViewController
import com.aihub.app.data.AppSettings
import com.aihub.app.data.CatalogStore
import com.aihub.app.data.SavedTabState
import com.aihub.app.databinding.ActivityMainBinding
import com.aihub.app.databinding.BottomSheetPromptsBinding
import com.aihub.app.databinding.BottomSheetSettingsBinding
import com.aihub.app.databinding.BottomSheetTabsBinding
import com.aihub.app.ui.PromptsAdapter
import com.aihub.app.ui.TabsAdapter
import com.aihub.app.web.BrowserTab
import com.aihub.app.web.DownloadHandler
import com.google.android.material.bottomsheet.BottomSheetDialog
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var settings: AppSettings
    private lateinit var catalogStore: CatalogStore
    private lateinit var assetLoader: WebViewAssetLoader
    private lateinit var defaultMobileUserAgent: String
    private lateinit var chatController: ChatViewController

    private var catalogWebView: WebView? = null
    private val browserTabs = mutableListOf<BrowserTab>()
    private val tabIdSeq = AtomicLong(1L)
    private var activeTab: BrowserTab? = null
    private var currentSection = SECTION_CATALOG
    private var suppressNavListener = false

    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null
    private var pendingWebPermission: PermissionRequest? = null

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = pendingFileCallback
        pendingFileCallback = null
        if (callback == null) return@registerForActivityResult
        callback.onReceiveValue(extractSelectedUris(result.resultCode, result.data))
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
        if (allowed.isNotEmpty()) req.grant(allowed.toTypedArray()) else req.deny()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        settings = AppSettings(this)
        applyNightModePreference()
        super.onCreate(savedInstanceState)

        val isLight = settings.themeMode == AppSettings.THEME_LIGHT
        enableEdgeToEdge(
            statusBarStyle = if (isLight) {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            } else {
                SystemBarStyle.dark(Color.TRANSPARENT)
            },
            navigationBarStyle = if (isLight) {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            } else {
                SystemBarStyle.dark(Color.TRANSPARENT)
            }
        )

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        catalogStore = CatalogStore(this)
        assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
        defaultMobileUserAgent = WebSettings.getDefaultUserAgent(this).replace("; wv", "")

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            binding.bottomNav.visibility = if (imeVisible) View.GONE else View.VISIBLE
            binding.bottomNavDivider.visibility = if (imeVisible) View.GONE else View.VISIBLE
            insets
        }

        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = isLight
            isAppearanceLightNavigationBars = isLight
        }

        applyKeepScreenOn()
        setupCatalogWebView()
        setupBrowserControls()
        setupFindBar()
        setupBottomNav()
        setupBackNavigation()

        chatController = ChatViewController(
            context = this,
            binding = binding.chatSection,
            settings = settings,
            onOpenPrompts = { showPromptsSheet(targetChat = true) }
        )
        chatController.init()

        applyOledOverridesIfNeeded()
        restoreBrowserTabsLazily()
        switchSection(SECTION_CATALOG)
    }

    private fun applyNightModePreference() {
        val targetMode = if (this@MainActivity.settings.themeMode == AppSettings.THEME_LIGHT) {
            AppCompatDelegate.MODE_NIGHT_NO
        } else {
            AppCompatDelegate.MODE_NIGHT_YES
        }
        if (AppCompatDelegate.getDefaultNightMode() != targetMode) {
            AppCompatDelegate.setDefaultNightMode(targetMode)
        }
    }

    private fun applyKeepScreenOn() {
        if (settings.keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun applyOledOverridesIfNeeded() {
        val isOled = settings.themeMode == AppSettings.THEME_OLED
        val bg = if (isOled) Color.BLACK else ContextCompat.getColor(this, R.color.bg_primary)
        val surface = if (isOled) Color.parseColor("#0A0A0A") else ContextCompat.getColor(this, R.color.bg_surface)
        binding.root.setBackgroundColor(bg)
        binding.browserTopBar.setBackgroundColor(surface)
        binding.bottomNav.setBackgroundColor(surface)
        binding.chatSection.root.setBackgroundColor(bg)
        binding.browserEmptyState.setBackgroundColor(bg)
        binding.errorOverlay.setBackgroundColor(bg)
    }

    // -----------------------------------------------------------------------
    // Dedicated Persistent Catalog WebView
    // -----------------------------------------------------------------------
    @SuppressLint("SetJavaScriptEnabled")
    private fun setupCatalogWebView() {
        val wv = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(
                if (this@MainActivity.settings.themeMode == AppSettings.THEME_OLED) Color.BLACK
                else ContextCompat.getColor(this@MainActivity, R.color.bg_primary)
            )
        }
        with(wv.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            loadWithOverviewMode = true
            useWideViewPort = true
            setSupportZoom(false)
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }

        wv.addJavascriptInterface(
            AndroidBridge(
                onOpenInNewTab = { targetUrl, title, desktopMode ->
                    runOnUiThread {
                        if (wv.url?.startsWith(BrowserTab.CATALOG_ORIGIN) == true) {
                            openOrReuseBrowserTab(targetUrl, title, desktopMode)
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
                },
                onSaveCatalogState = { json ->
                    runOnUiThread {
                        if (wv.url?.startsWith(BrowserTab.CATALOG_ORIGIN) == true) {
                            catalogStore.saveStateFromJson(json)
                        }
                    }
                },
                onOpenSettings = {
                    runOnUiThread {
                        if (wv.url?.startsWith(BrowserTab.CATALOG_ORIGIN) == true) {
                            showAppSettingsSheet()
                        }
                    }
                },
                onOpenUnifiedChat = {
                    runOnUiThread {
                        if (wv.url?.startsWith(BrowserTab.CATALOG_ORIGIN) == true) {
                            switchSection(SECTION_CHAT)
                        }
                    }
                },
                onOpenPrompts = {
                    runOnUiThread {
                        if (wv.url?.startsWith(BrowserTab.CATALOG_ORIGIN) == true) {
                            showPromptsSheet(targetChat = false)
                        }
                    }
                }
            ),
            "AndroidBridge"
        )

        wv.webChromeClient = WebChromeClient()
        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val uri = request.url
                if (uri.toString().startsWith(BrowserTab.CATALOG_ORIGIN)) return false
                val scheme = uri.scheme?.lowercase().orEmpty()
                if (scheme == "http" || scheme == "https") {
                    openOrReuseBrowserTab(uri.toString(), uri.host ?: uri.toString(), false)
                    return true
                }
                return handleExternalScheme(uri)
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (url.startsWith(BrowserTab.CATALOG_ORIGIN)) {
                    syncCatalogStateToWebView()
                }
            }
        }

        catalogWebView = wv
        binding.catalogContainer.addView(wv)
        wv.loadUrl(BrowserTab.CATALOG_URL)
    }

    private fun syncCatalogStateToWebView() {
        val wv = catalogWebView ?: return
        val stateJson = catalogStore.exportStateJson(settings.themeMode)
        val hasNative = catalogStore.hasSavedState()
        val quoted = JSONObject.quote(stateJson)
        wv.evaluateJavascript("window.aiHubSyncFromNative && window.aiHubSyncFromNative($quoted, $hasNative);", null)
    }

    // -----------------------------------------------------------------------
    // Multi-Tab Browser (Lazy Restoration + Pinning + Find + Zoom)
    // -----------------------------------------------------------------------
    private fun setupBrowserControls() {
        binding.btnHome.setOnClickListener { switchSection(SECTION_CATALOG) }
        binding.btnEmptyToCatalog.setOnClickListener { switchSection(SECTION_CATALOG) }
        binding.urlBarContainer.setOnClickListener { showDirectUrlDialog() }
        binding.btnBrowserPrompts.setOnClickListener { showPromptsSheet(targetChat = false) }
        binding.btnReload.setOnClickListener {
            activeTab?.let { tab ->
                tab.lastError = null
                binding.errorOverlay.visibility = View.GONE
                ensureTabWebView(tab).reload()
            }
        }
        binding.btnTabs.setOnClickListener { showTabsBottomSheet() }
        binding.btnMenu.setOnClickListener { showBrowserOverflowMenu(it) }

        binding.btnRetry.setOnClickListener {
            activeTab?.let { tab ->
                tab.lastError = null
                binding.errorOverlay.visibility = View.GONE
                ensureTabWebView(tab).reload()
            }
        }
        binding.btnErrorChrome.setOnClickListener {
            activeTab?.url?.takeIf { it.startsWith("http") }?.let { openInChromeCustomTab(it) }
        }
        binding.btnErrorHome.setOnClickListener { switchSection(SECTION_CATALOG) }
    }

    private fun setupFindBar() {
        binding.etFindQuery.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val q = s?.toString().orEmpty()
                val wv = activeTab?.webView ?: return
                if (q.isEmpty()) {
                    wv.clearMatches()
                    binding.tvFindCount.text = ""
                } else {
                    wv.findAllAsync(q)
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        binding.etFindQuery.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                activeTab?.webView?.findNext(true)
                true
            } else false
        }
        binding.btnFindNext.setOnClickListener { activeTab?.webView?.findNext(true) }
        binding.btnFindPrev.setOnClickListener { activeTab?.webView?.findNext(false) }
        binding.btnFindClose.setOnClickListener { closeFindBar() }
    }

    private fun closeFindBar() {
        binding.findBar.visibility = View.GONE
        binding.etFindQuery.setText("")
        binding.tvFindCount.text = ""
        activeTab?.webView?.clearMatches()
    }

    private fun setupBottomNav() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            if (suppressNavListener) return@setOnItemSelectedListener true
            when (item.itemId) {
                R.id.navCatalog -> {
                    switchSection(SECTION_CATALOG)
                    true
                }
                R.id.navBrowser -> {
                    switchSection(SECTION_BROWSER)
                    true
                }
                R.id.navChat -> {
                    switchSection(SECTION_CHAT)
                    true
                }
                else -> false
            }
        }
    }

    private fun switchSection(section: Int) {
        currentSection = section
        closeFindBar()
        binding.catalogContainer.visibility = if (section == SECTION_CATALOG) View.VISIBLE else View.GONE
        binding.browserSection.visibility = if (section == SECTION_BROWSER) View.VISIBLE else View.GONE
        binding.browserTopBar.visibility = if (section == SECTION_BROWSER) View.VISIBLE else View.GONE
        binding.chatSection.root.visibility = if (section == SECTION_CHAT) View.VISIBLE else View.GONE
        binding.progressBar.visibility = View.GONE

        suppressNavListener = true
        binding.bottomNav.selectedItemId = when (section) {
            SECTION_BROWSER -> R.id.navBrowser
            SECTION_CHAT -> R.id.navChat
            else -> R.id.navCatalog
        }
        suppressNavListener = false

        if (section == SECTION_BROWSER) {
            activeTab?.let { showBrowserTab(it) } ?: updateBrowserUi()
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (binding.findBar.visibility == View.VISIBLE) {
                    closeFindBar()
                    return
                }
                when (currentSection) {
                    SECTION_BROWSER -> {
                        val wv = activeTab?.webView
                        if (wv != null && wv.canGoBack()) {
                            activeTab?.lastError = null
                            binding.errorOverlay.visibility = View.GONE
                            wv.goBack()
                        } else {
                            switchSection(SECTION_CATALOG)
                        }
                    }
                    SECTION_CHAT -> switchSection(SECTION_CATALOG)
                    else -> {
                        val catWv = catalogWebView
                        if (catWv != null) {
                            catWv.evaluateJavascript("window.aiHubCloseTopModal ? window.aiHubCloseTopModal() : false") { res ->
                                if (res != "true") {
                                    isEnabled = false
                                    onBackPressedDispatcher.onBackPressed()
                                }
                            }
                        } else {
                            isEnabled = false
                            onBackPressedDispatcher.onBackPressed()
                        }
                    }
                }
            }
        })
    }

    private fun restoreBrowserTabsLazily() {
        if (!settings.restoreTabsOnStart) return
        val (saved, activeIdx) = settings.loadTabs()
        browserTabs.clear()
        saved.forEach { st ->
            browserTabs.add(
                BrowserTab(
                    id = tabIdSeq.getAndIncrement(),
                    url = st.url,
                    title = st.title,
                    isDesktopMode = st.isDesktopMode,
                    isPinned = st.isPinned,
                    zoomPercent = st.zoomPercent,
                    webView = null
                )
            )
        }
        if (browserTabs.isNotEmpty()) {
            activeTab = browserTabs[activeIdx.coerceIn(0, browserTabs.lastIndex)]
        }
        updateBrowserUi()
    }

    private fun persistBrowserTabs() {
        val list = browserTabs.map {
            SavedTabState(it.url, it.title, it.isDesktopMode, it.isPinned, it.zoomPercent)
        }
        val activeIdx = browserTabs.indexOfFirst { it.id == activeTab?.id }.coerceAtLeast(0)
        settings.saveTabs(list, activeIdx)
    }

    private fun openOrReuseBrowserTab(url: String, initialTitle: String, desktopMode: Boolean) {
        if (settings.reuseTabByHost && !desktopMode) {
            val targetHost = normalizedHost(url)
            val existing = browserTabs.firstOrNull { normalizedHost(it.url) == targetHost && targetHost.isNotEmpty() }
            if (existing != null) {
                activeTab = existing
                switchSection(SECTION_BROWSER)
                val wv = ensureTabWebView(existing)
                if (existing.url != url) {
                    existing.url = url
                    wv.loadUrl(url)
                }
                showBrowserTab(existing)
                return
            }
        }

        if (browserTabs.size >= MAX_TABS) {
            Toast.makeText(this, "Максимум $MAX_TABS вкладок. Закрой лишнюю.", Toast.LENGTH_SHORT).show()
            switchSection(SECTION_BROWSER)
            showTabsBottomSheet()
            return
        }

        val tab = BrowserTab(
            id = tabIdSeq.getAndIncrement(),
            url = url,
            title = initialTitle.ifBlank { url },
            isDesktopMode = desktopMode,
            zoomPercent = settings.defaultZoomPercent
        )
        browserTabs.add(tab)
        activeTab = tab
        persistBrowserTabs()
        switchSection(SECTION_BROWSER)
        showBrowserTab(tab)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun ensureTabWebView(tab: BrowserTab): WebView {
        tab.webView?.let { return it }

        val wv = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(
                if (this@MainActivity.settings.themeMode == AppSettings.THEME_OLED) Color.BLACK
                else ContextCompat.getColor(this@MainActivity, R.color.bg_primary)
            )
        }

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
            textZoom = tab.zoomPercent
            mediaPlaybackRequiresUserGesture = false
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = if (tab.isDesktopMode) DESKTOP_USER_AGENT else defaultMobileUserAgent
        }

        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            val darkOn = settings.themeMode != AppSettings.THEME_LIGHT
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(wv.settings, darkOn)
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)

        // Restricted bridge for external pages: ONLY tokenized blob downloads are permitted
        wv.addJavascriptInterface(
            AndroidBridge(
                onOpenInNewTab = { _, _, _ -> },
                onOpenInChromeTab = { },
                onSaveBase64File = { token, base64, mime, fileName ->
                    DownloadHandler.saveAuthorizedBase64File(this, token, base64, mime, fileName)
                },
                onCopyText = { },
                onSaveCatalogState = { },
                onOpenSettings = { },
                onOpenUnifiedChat = { },
                onOpenPrompts = { }
            ),
            "AndroidBridge"
        )

        wv.setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
            DownloadHandler.handleDownload(this, wv, downloadUrl, userAgent, contentDisposition, mimeType)
        }

        wv.setFindListener { activeOrdinal, numberOfMatches, isDoneCounting ->
            if (isDoneCounting && tab == activeTab && binding.findBar.visibility == View.VISIBLE) {
                binding.tvFindCount.text = if (numberOfMatches > 0) "${activeOrdinal + 1}/$numberOfMatches" else "0/0"
            }
        }

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                val scheme = uri.scheme?.lowercase().orEmpty()
                if (scheme == "http" || scheme == "https") {
                    if (settings.autoOpenOAuthChrome && isBlockedGoogleOAuth(uri)) {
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
                if (!view.title.isNullOrBlank()) tab.title = view.title!!
                if (tab == activeTab && currentSection == SECTION_BROWSER) {
                    binding.progressBar.visibility = View.GONE
                    updateBrowserUi()
                }
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) {
                    tab.lastError = "${error.description} (код ${error.errorCode})\n${request.url}"
                    if (tab == activeTab && currentSection == SECTION_BROWSER) {
                        showErrorOverlay(tab.lastError!!)
                    }
                }
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                handler.cancel()
                tab.lastError = "Ошибка SSL-сертификата (${error.primaryError}). Соединение заблокировано."
                if (tab == activeTab && currentSection == SECTION_BROWSER) {
                    showErrorOverlay(tab.lastError!!)
                }
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                if (tab == activeTab && currentSection == SECTION_BROWSER) {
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
                    if (tab == activeTab && currentSection == SECTION_BROWSER) updateBrowserUi()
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
                ) needed.add(Manifest.permission.RECORD_AUDIO)

                if (request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE) &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED
                ) needed.add(Manifest.permission.CAMERA)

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
                val temp = WebView(this@MainActivity)
                temp.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(v: WebView, req: WebResourceRequest): Boolean {
                        val uri = req.url
                        val target = uri.toString()
                        if (settings.autoOpenOAuthChrome && isBlockedGoogleOAuth(uri)) {
                            openInChromeCustomTab(target)
                        } else if (target.startsWith("http://") || target.startsWith("https://")) {
                            openOrReuseBrowserTab(target, uri.host ?: target, false)
                        }
                        v.post { v.destroy() }
                        return true
                    }
                }
                transport.webView = temp
                resultMsg.sendToTarget()
                return true
            }
        }

        tab.webView = wv
        binding.browserWebViewContainer.addView(wv)
        wv.loadUrl(tab.url)
        return wv
    }

    private fun showBrowserTab(target: BrowserTab) {
        activeTab = target
        ensureTabWebView(target)
        for (t in browserTabs) {
            t.webView?.visibility = if (t.id == target.id) View.VISIBLE else View.GONE
        }
        binding.errorOverlay.visibility = if (target.lastError != null) View.VISIBLE else View.GONE
        if (target.lastError != null) binding.tvErrorDetails.text = target.lastError
        updateBrowserUi()
    }

    private fun closeTab(target: BrowserTab) {
        val index = browserTabs.indexOfFirst { it.id == target.id }
        if (index == -1) return
        browserTabs.removeAt(index)
        destroyWebView(target.webView)
        target.webView = null

        if (browserTabs.isEmpty()) {
            activeTab = null
        } else if (activeTab?.id == target.id) {
            val nextIdx = index.coerceAtMost(browserTabs.lastIndex)
            activeTab = browserTabs[nextIdx]
            if (currentSection == SECTION_BROWSER) showBrowserTab(activeTab!!)
        }
        persistBrowserTabs()
        updateBrowserUi()
    }

    private fun closeUnpinnedTabs() {
        val toClose = browserTabs.filterNot { it.isPinned }
        toClose.forEach {
            browserTabs.remove(it)
            destroyWebView(it.webView)
            it.webView = null
        }
        activeTab = browserTabs.firstOrNull()
        if (activeTab != null && currentSection == SECTION_BROWSER) {
            showBrowserTab(activeTab!!)
        }
        persistBrowserTabs()
        updateBrowserUi()
    }

    private fun destroyWebView(wv: WebView?) {
        if (wv == null) return
        binding.browserWebViewContainer.removeView(wv)
        wv.apply {
            stopLoading()
            loadUrl("about:blank")
            clearHistory()
            destroy()
        }
    }

    private fun updateBrowserUi() {
        val tab = activeTab
        binding.btnTabs.text = browserTabs.size.toString()
        if (tab == null) {
            binding.browserEmptyState.visibility = View.VISIBLE
            binding.errorOverlay.visibility = View.GONE
            binding.tvTitle.text = "Браузер ИИ"
            binding.tvSubtitle.visibility = View.GONE
            return
        }
        binding.browserEmptyState.visibility = View.GONE
        val pinPrefix = if (tab.isPinned) "📌 " else ""
        binding.tvTitle.text = "$pinPrefix${tab.title.ifBlank { tab.url }}"
        val host = normalizedHost(tab.url)
        val extra = buildString {
            if (tab.isDesktopMode) append(" · ПК")
            if (tab.zoomPercent != 100) append(" · ${tab.zoomPercent}%")
        }
        binding.tvSubtitle.text = "$host$extra"
        binding.tvSubtitle.visibility = if (host.isNotEmpty()) View.VISIBLE else View.GONE
    }

    private fun showErrorOverlay(details: String) {
        binding.tvErrorDetails.text = details
        binding.errorOverlay.visibility = View.VISIBLE
    }

    // -----------------------------------------------------------------------
    // Menus, Bottom Sheets & Utility Dialogs
    // -----------------------------------------------------------------------
    private fun showTabsBottomSheet() {
        val dialog = BottomSheetDialog(this)
        val sheet = BottomSheetTabsBinding.inflate(layoutInflater)
        dialog.setContentView(sheet.root)
        sheet.rvTabs.layoutManager = LinearLayoutManager(this)

        fun refresh() {
            sheet.rvTabs.adapter = TabsAdapter(
                tabs = browserTabs.toList(),
                activeTabId = activeTab?.id ?: -1L,
                onSelect = { selected ->
                    activeTab = selected
                    switchSection(SECTION_BROWSER)
                    showBrowserTab(selected)
                    dialog.dismiss()
                },
                onPinToggle = { tab ->
                    tab.isPinned = !tab.isPinned
                    persistBrowserTabs()
                    updateBrowserUi()
                    refresh()
                },
                onClose = { toClose ->
                    closeTab(toClose)
                    if (browserTabs.isEmpty()) dialog.dismiss() else refresh()
                }
            )
        }

        sheet.btnNewTab.setOnClickListener {
            dialog.dismiss()
            showDirectUrlDialog(createNewTab = true)
        }
        sheet.btnCloseAll.setOnClickListener {
            closeUnpinnedTabs()
            if (browserTabs.isEmpty()) dialog.dismiss() else refresh()
        }

        refresh()
        dialog.show()
    }

    private fun showBrowserOverflowMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menuInflater.inflate(R.menu.menu_browser, popup.menu)
        val tab = activeTab
        val wv = tab?.webView
        popup.menu.findItem(R.id.action_back).isEnabled = wv?.canGoBack() == true
        popup.menu.findItem(R.id.action_forward).isEnabled = wv?.canGoForward() == true
        popup.menu.findItem(R.id.action_find).isEnabled = wv != null
        popup.menu.findItem(R.id.action_desktop).isEnabled = tab != null
        popup.menu.findItem(R.id.action_desktop).isChecked = tab?.isDesktopMode == true
        popup.menu.findItem(R.id.action_pin_tab).isEnabled = tab != null
        popup.menu.findItem(R.id.action_pin_tab).isChecked = tab?.isPinned == true
        popup.menu.findItem(R.id.action_zoom).isEnabled = tab != null
        popup.menu.findItem(R.id.action_add_catalog).isEnabled = tab != null
        popup.menu.findItem(R.id.action_open_chrome).isEnabled = tab != null
        popup.menu.findItem(R.id.action_copy_url).isEnabled = tab != null

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_back -> { wv?.takeIf { it.canGoBack() }?.goBack(); true }
                R.id.action_forward -> { wv?.takeIf { it.canGoForward() }?.goForward(); true }
                R.id.action_reload -> {
                    tab?.let {
                        it.lastError = null
                        binding.errorOverlay.visibility = View.GONE
                        ensureTabWebView(it).reload()
                    }
                    true
                }
                R.id.action_find -> {
                    binding.findBar.visibility = View.VISIBLE
                    binding.etFindQuery.requestFocus()
                    true
                }
                R.id.action_desktop -> { tab?.let { toggleDesktopMode(it) }; true }
                R.id.action_pin_tab -> {
                    tab?.let {
                        it.isPinned = !it.isPinned
                        persistBrowserTabs()
                        updateBrowserUi()
                    }
                    true
                }
                R.id.action_zoom -> { tab?.let { showZoomDialog(it) }; true }
                R.id.action_prompts -> { showPromptsSheet(targetChat = false); true }
                R.id.action_add_catalog -> { tab?.let { showAddCurrentPageToCatalogDialog(it) }; true }
                R.id.action_open_chrome -> { tab?.url?.let { openInChromeCustomTab(it) }; true }
                R.id.action_copy_url -> { tab?.url?.let { copyToClipboard(it) }; true }
                R.id.action_new_tab -> { showDirectUrlDialog(createNewTab = true); true }
                R.id.action_app_settings -> { showAppSettingsSheet(); true }
                R.id.action_clear_data -> { confirmClearBrowserData(); true }
                else -> false
            }
        }
        popup.show()
    }

    private fun toggleDesktopMode(tab: BrowserTab) {
        tab.isDesktopMode = !tab.isDesktopMode
        tab.webView?.apply {
            settings.userAgentString = if (tab.isDesktopMode) DESKTOP_USER_AGENT else defaultMobileUserAgent
            reload()
        }
        persistBrowserTabs()
        updateBrowserUi()
    }

    private fun showZoomDialog(tab: BrowserTab) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(52, 28, 52, 16)
        }
        val tv = TextView(this).apply { text = "Масштаб текста: ${tab.zoomPercent}%" }
        val seek = SeekBar(this).apply {
            max = 150
            progress = (tab.zoomPercent - 50).coerceIn(0, 150)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val pct = 50 + progress
                    tv.text = "Масштаб текста: $pct%"
                    tab.zoomPercent = pct
                    tab.webView?.settings?.textZoom = pct
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    persistBrowserTabs()
                    updateBrowserUi()
                }
            })
        }
        box.addView(tv)
        box.addView(seek)

        AlertDialog.Builder(this)
            .setTitle("Масштаб страницы")
            .setView(box)
            .setPositiveButton("Готово", null)
            .setNeutralButton("Сброс 100%") { _, _ ->
                tab.zoomPercent = 100
                tab.webView?.settings?.textZoom = 100
                persistBrowserTabs()
                updateBrowserUi()
            }
            .show()
    }

    private fun showDirectUrlDialog(createNewTab: Boolean = false) {
        val initial = if (createNewTab) "" else activeTab?.url.orEmpty()
        val input = EditText(this).apply {
            setText(initial)
            hint = "https://..."
            setSingleLine(true)
            setPadding(48, 32, 48, 32)
        }
        AlertDialog.Builder(this)
            .setTitle(if (createNewTab) "Новая вкладка" else "Перейти по ссылке")
            .setView(input)
            .setPositiveButton("Открыть") { _, _ ->
                var raw = input.text.toString().trim()
                if (raw.isNotEmpty()) {
                    if (!raw.startsWith("http://") && !raw.startsWith("https://")) raw = "https://$raw"
                    if (createNewTab || activeTab == null) {
                        openOrReuseBrowserTab(raw, normalizedHost(raw).ifEmpty { raw }, false)
                    } else {
                        activeTab?.let {
                            it.url = raw
                            it.lastError = null
                            binding.errorOverlay.visibility = View.GONE
                            ensureTabWebView(it).loadUrl(raw)
                            persistBrowserTabs()
                            updateBrowserUi()
                        }
                    }
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showAddCurrentPageToCatalogDialog(tab: BrowserTab) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 20, 48, 8)
        }
        val etName = EditText(this).apply { setText(tab.title.take(40)); hint = "Название" }
        val etDesc = EditText(this).apply { hint = "Краткое описание (необязательно)" }
        val cats = arrayOf("Чат и LLM", "Поиск и учёба", "Картинки", "Видео", "Музыка и голос", "Код и веб", "3D и дизайн", "Агенты и API")
        val spCat = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, cats)
        }
        val prices = arrayOf("free" to "Бесплатно", "freemium" to "Условно-беспл.", "paid" to "Платно / Триал")
        val spPrice = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, prices.map { it.second })
            setSelection(1)
        }
        val auths = arrayOf("none" to "Без регистрации", "required" to "С регистрацией", "oauth" to "Google OAuth (↗)")
        val spAuth = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, auths.map { it.second })
            setSelection(1)
        }
        box.addView(etName); box.addView(etDesc); box.addView(spCat); box.addView(spPrice); box.addView(spAuth)

        AlertDialog.Builder(this)
            .setTitle("Добавить в каталог ИИ")
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                val name = etName.text.toString().trim().ifEmpty { normalizedHost(tab.url) }
                catalogStore.addCustomAI(
                    name = name,
                    url = tab.url,
                    cat = cats[spCat.selectedItemPosition],
                    pricing = prices[spPrice.selectedItemPosition].first,
                    auth = auths[spAuth.selectedItemPosition].first,
                    desc = etDesc.text.toString().trim().ifEmpty { normalizedHost(tab.url) }
                )
                syncCatalogStateToWebView()
                Toast.makeText(this, "Добавлено в каталог: $name", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showPromptsSheet(targetChat: Boolean) {
        val dialog = BottomSheetDialog(this)
        val sheet = BottomSheetPromptsBinding.inflate(layoutInflater)
        dialog.setContentView(sheet.root)
        sheet.rvPrompts.layoutManager = LinearLayoutManager(this)

        fun refresh() {
            sheet.rvPrompts.adapter = PromptsAdapter(
                prompts = catalogStore.getPrompts(),
                onSelect = { prompt ->
                    if (targetChat || currentSection == SECTION_CHAT) {
                        chatController.insertPromptText(prompt.body)
                        switchSection(SECTION_CHAT)
                    } else if (currentSection == SECTION_BROWSER && activeTab?.webView != null) {
                        insertTextIntoActiveWebView(prompt.body)
                    } else {
                        copyToClipboard(prompt.body)
                    }
                    dialog.dismiss()
                },
                onDelete = { prompt ->
                    catalogStore.deletePrompt(prompt.id)
                    refresh()
                }
            )
        }

        sheet.btnAddPrompt.setOnClickListener {
            showAddPromptDialog {
                refresh()
            }
        }

        refresh()
        dialog.show()
    }

    private fun showAddPromptDialog(onSaved: () -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 20, 48, 8)
        }
        val etTitle = EditText(this).apply { hint = "Название шаблона" }
        val etCat = EditText(this).apply { hint = "Категория (Код / Учёба / Текст)" }
        val etBody = EditText(this).apply { hint = "Текст промпта..."; minLines = 3 }
        box.addView(etTitle); box.addView(etCat); box.addView(etBody)

        AlertDialog.Builder(this)
            .setTitle("Новый промпт")
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                val t = etTitle.text.toString().trim()
                val b = etBody.text.toString().trim()
                if (t.isNotEmpty() && b.isNotEmpty()) {
                    catalogStore.addPrompt(t, etCat.text.toString(), b)
                    onSaved()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun insertTextIntoActiveWebView(text: String) {
        copyToClipboard(text)
        val wv = activeTab?.webView ?: return
        val quoted = JSONObject.quote(text)
        val js = """
            (function() {
                var txt = $quoted;
                var el = document.activeElement;
                if (!el || (el.tagName !== 'TEXTAREA' && el.tagName !== 'INPUT' && !el.isContentEditable)) {
                    el = document.querySelector('textarea, [contenteditable="true"], input[type="text"]');
                }
                if (!el) return false;
                el.focus();
                if (el.isContentEditable) {
                    el.innerText = (el.innerText ? el.innerText + '\n' : '') + txt;
                } else {
                    el.value = (el.value ? el.value + '\n' : '') + txt;
                }
                el.dispatchEvent(new Event('input', { bubbles: true }));
                return true;
            })();
        """.trimIndent()
        wv.evaluateJavascript(js) { res ->
            val msg = if (res == "true") "Промпт вставлен (и в буфере)" else "Промпт скопирован в буфер"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showAppSettingsSheet() {
        val dialog = BottomSheetDialog(this)
        val sheet = BottomSheetSettingsBinding.inflate(layoutInflater)
        dialog.setContentView(sheet.root)

        when (settings.themeMode) {
            AppSettings.THEME_OLED -> sheet.rbThemeOled.isChecked = true
            AppSettings.THEME_LIGHT -> sheet.rbThemeLight.isChecked = true
            else -> sheet.rbThemeNavy.isChecked = true
        }
        sheet.cbReuseTab.isChecked = settings.reuseTabByHost
        sheet.cbRestoreTabs.isChecked = settings.restoreTabsOnStart
        sheet.cbAutoOAuthChrome.isChecked = settings.autoOpenOAuthChrome
        sheet.cbKeepScreenOn.isChecked = settings.keepScreenOn

        sheet.rgTheme.setOnCheckedChangeListener { _, checkedId ->
            val prevLight = settings.themeMode == AppSettings.THEME_LIGHT
            val next = when (checkedId) {
                R.id.rbThemeOled -> AppSettings.THEME_OLED
                R.id.rbThemeLight -> AppSettings.THEME_LIGHT
                else -> AppSettings.THEME_NAVY
            }
            settings.themeMode = next
            val nextLight = next == AppSettings.THEME_LIGHT
            if (prevLight != nextLight) {
                persistBrowserTabs()
                dialog.dismiss()
                AppCompatDelegate.setDefaultNightMode(
                    if (nextLight) AppCompatDelegate.MODE_NIGHT_NO else AppCompatDelegate.MODE_NIGHT_YES
                )
            } else {
                applyOledOverridesIfNeeded()
                syncCatalogStateToWebView()
            }
        }

        sheet.cbReuseTab.setOnCheckedChangeListener { _, isChecked -> settings.reuseTabByHost = isChecked }
        sheet.cbRestoreTabs.setOnCheckedChangeListener { _, isChecked -> settings.restoreTabsOnStart = isChecked }
        sheet.cbAutoOAuthChrome.setOnCheckedChangeListener { _, isChecked -> settings.autoOpenOAuthChrome = isChecked }
        sheet.cbKeepScreenOn.setOnCheckedChangeListener { _, isChecked ->
            settings.keepScreenOn = isChecked
            applyKeepScreenOn()
        }

        sheet.btnSettingsClearWeb.setOnClickListener { confirmClearBrowserData() }
        sheet.btnSettingsClose.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun confirmClearBrowserData() {
        AlertDialog.Builder(this)
            .setTitle("Очистить кэш и куки WebView?")
            .setMessage("Вы выйдете из аккаунтов нейросетей в браузере. Каталог (свои ИИ, избранное, заметки, промпты) и ключи чата сохранятся.")
            .setPositiveButton("Очистить кэш и куки") { _, _ ->
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                browserTabs.forEach { it.webView?.clearCache(true) }
                Toast.makeText(this, "Кэш и куки очищены", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Сбросить WebStorage") { _, _ ->
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
                browserTabs.forEach { it.webView?.clearCache(true) }
                Toast.makeText(this, "Данные сайтов сброшены (каталог сохранён)", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun isBlockedGoogleOAuth(uri: Uri): Boolean {
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path?.lowercase().orEmpty()
        return host == "accounts.google.com" && (path.contains("oauth") || path.contains("signin"))
    }

    private fun normalizedHost(url: String): String {
        return runCatching { Uri.parse(url).host?.lowercase()?.removePrefix("www.") }.getOrNull().orEmpty()
    }

    private fun openInChromeCustomTab(url: String) {
        try {
            val toolbarColor = ContextCompat.getColor(this, R.color.bg_surface)
            val params = CustomTabColorSchemeParams.Builder().setToolbarColor(toolbarColor).build()
            CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(params)
                .setShowTitle(true)
                .build()
                .launchUrl(this, Uri.parse(url))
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

    override fun onStop() {
        persistBrowserTabs()
        super.onStop()
    }

    override fun onDestroy() {
        pendingFileCallback?.onReceiveValue(null)
        pendingWebPermission?.deny()
        chatController.destroy()
        browserTabs.forEach { destroyWebView(it.webView); it.webView = null }
        catalogWebView?.let {
            binding.catalogContainer.removeView(it)
            it.destroy()
        }
        catalogWebView = null
        super.onDestroy()
    }

    companion object {
        private const val SECTION_CATALOG = 0
        private const val SECTION_BROWSER = 1
        private const val SECTION_CHAT = 2
        private const val MAX_TABS = 10
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
