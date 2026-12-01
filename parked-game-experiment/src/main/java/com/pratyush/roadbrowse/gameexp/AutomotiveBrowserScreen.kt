package com.pratyush.roadbrowse.gameexp

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.http.SslError
import android.view.View
import android.view.ViewGroup
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private val BgCharcoal = Color(0xFF0D1015)
private val SurfaceCharcoal = Color(0xFF141820)
private val ElevatedCharcoal = Color(0xFF1D232E)
private val BorderCharcoal = Color(0xFF2B3444)
private val AccentBlue = Color(0xFF38BDF8)
private val SecureTeal = Color(0xFF2DD4BF)
private val TextLight = Color(0xFFF1F5F9)
private val TextMuted = Color(0xFF94A3B8)

private const val MAX_TABS = 4

/**
 * Phase 1 Premium Automotive Browser UI.
 * Optimized for 800x400 Android Auto DHU and landscape head-unit displays
 * while preserving single-Activity WebView rendering.
 */
@Composable
fun AutomotiveBrowserScreen(
    entryPointLabel: String,
    displayId: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current

    var nextTabId by remember { mutableLongStateOf(2L) }
    val tabs = remember { mutableStateListOf(BrowserTab(id = 1L)) }
    var activeTabId by remember { mutableLongStateOf(1L) }
    val webViews = remember { mutableStateMapOf<Long, WebView>() }

    val bookmarks = remember {
        mutableStateListOf<BookmarkItem>().apply {
            addAll(AutomotiveBrowserDefaults.initialBookmarks)
        }
    }
    val recentSites = remember { mutableStateListOf<RecentSite>() }

    var addressInput by remember { mutableStateOf("") }
    var addressFocused by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showTabsBar by remember { mutableStateOf(false) }
    var errorBanner by remember { mutableStateOf<String?>(null) }

    // HTML5 fullscreen custom view state
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customFullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    val activeWebView = webViews[activeTab.id]

    LaunchedEffect(activeTab.id, activeTab.url, activeTab.isHome, addressFocused) {
        if (!addressFocused) {
            addressInput = if (activeTab.isHome) "" else activeTab.url
        }
    }

    fun updateTab(tabId: Long, transform: (BrowserTab) -> BrowserTab) {
        val idx = tabs.indexOfFirst { it.id == tabId }
        if (idx >= 0) {
            tabs[idx] = transform(tabs[idx])
        }
    }

    fun recordRecentSite(url: String, title: String) {
        if (!UrlNavigator.isSupportedScheme(url.substringBefore(":"))) return
        recentSites.removeAll { it.url == url }
        recentSites.add(0, RecentSite(title = title.ifBlank { UrlNavigator.extractTitleOrHost(url) }, url = url, visitedAtMs = System.currentTimeMillis()))
        if (recentSites.size > 10) {
            recentSites.removeAt(recentSites.lastIndex)
        }
    }

    fun getOrCreateWebView(tabId: Long): WebView {
        webViews[tabId]?.let { return it }
        val created = createSecureWebView(
            context = context,
            onProgress = { pct -> updateTab(tabId) { it.copy(progress = pct) } },
            onTitle = { title -> updateTab(tabId) { it.copy(title = title) } },
            onStarted = { url, back, fwd ->
                errorBanner = null
                updateTab(tabId) {
                    it.copy(
                        url = url ?: it.url,
                        isHome = false,
                        isLoading = true,
                        canGoBack = back,
                        canGoForward = fwd
                    )
                }
            },
            onFinished = { url, title, back, fwd ->
                val finalUrl = url ?: tabs.firstOrNull { it.id == tabId }?.url.orEmpty()
                updateTab(tabId) {
                    it.copy(
                        url = finalUrl,
                        title = title?.takeIf { t -> t.isNotBlank() } ?: UrlNavigator.extractTitleOrHost(finalUrl),
                        isLoading = false,
                        canGoBack = back,
                        canGoForward = fwd
                    )
                }
                if (finalUrl.startsWith("http")) {
                    recordRecentSite(finalUrl, title ?: UrlNavigator.extractTitleOrHost(finalUrl))
                }
            },
            onError = { msg ->
                errorBanner = msg
                updateTab(tabId) { it.copy(isLoading = false) }
            },
            onShowCustomView = { view, callback ->
                customFullscreenView = view
                customFullscreenCallback = callback
            },
            onHideCustomView = {
                customFullscreenView = null
                customFullscreenCallback = null
            }
        )
        webViews[tabId] = created
        return created
    }

    fun navigateInActiveTab(rawInput: String) {
        focusManager.clearFocus()
        val resolved = UrlNavigator.resolveInput(rawInput)
        if (resolved == null) {
            errorBanner = "Blocked unsupported URI scheme. Only http:// and https:// are allowed."
            return
        }
        errorBanner = null
        val targetId = activeTab.id
        updateTab(targetId) { it.copy(url = resolved, isHome = false, isLoading = true) }
        addressInput = resolved
        getOrCreateWebView(targetId).loadUrl(resolved)
    }

    fun openNewTab() {
        focusManager.clearFocus()
        if (tabs.size >= MAX_TABS) {
            // Reuse oldest non-active or switch to home cleanly
            val targetId = activeTab.id
            updateTab(targetId) {
                it.copy(title = "New Tab", url = UrlNavigator.HOME_SENTINEL, isHome = true, isLoading = false)
            }
            addressInput = ""
            return
        }
        val newId = nextTabId++
        tabs.add(BrowserTab(id = newId))
        activeTabId = newId
        addressInput = ""
    }

    fun closeTab(tabId: Long) {
        if (tabs.size <= 1) {
            updateTab(tabId) {
                it.copy(title = "New Tab", url = UrlNavigator.HOME_SENTINEL, isHome = true, isLoading = false)
            }
            webViews.remove(tabId)?.apply {
                stopLoading()
                destroy()
            }
            return
        }
        val index = tabs.indexOfFirst { it.id == tabId }
        tabs.removeAll { it.id == tabId }
        webViews.remove(tabId)?.apply {
            stopLoading()
            destroy()
        }
        if (activeTabId == tabId) {
            val fallback = tabs[(index - 1).coerceAtLeast(0)]
            activeTabId = fallback.id
        }
    }

    // Handle HTML5 custom fullscreen view or WebView back history first
    BackHandler(enabled = customFullscreenView != null || isFullscreen || (!activeTab.isHome && activeTab.canGoBack)) {
        when {
            customFullscreenView != null -> {
                customFullscreenCallback?.onCustomViewHidden()
                customFullscreenView = null
                customFullscreenCallback = null
            }
            isFullscreen -> isFullscreen = false
            !activeTab.isHome && activeWebView?.canGoBack() == true -> activeWebView.goBack()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> webViews.values.forEach { it.onResume() }
                Lifecycle.Event.ON_PAUSE -> webViews.values.forEach { it.onPause() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            webViews.values.forEach { wv ->
                wv.stopLoading()
                wv.destroy()
            }
            webViews.clear()
        }
    }

    // If a website requested HTML5 fullscreen (e.g. video), render it full-bleed inside the same Activity
    if (customFullscreenView != null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { container ->
                    container.removeAllViews()
                    customFullscreenView?.let { view ->
                        (view.parent as? ViewGroup)?.removeView(view)
                        container.addView(
                            view,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val isBookmarked = !activeTab.isHome && bookmarks.any { it.url == activeTab.url }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgCharcoal)
    ) {
        // Compact 50dp horizontal automotive toolbar (hidden in fullscreen mode)
        AnimatedVisibility(visible = !isFullscreen) {
            Surface(
                color = SurfaceCharcoal,
                border = BorderStroke(1.dp, BorderCharcoal)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ToolbarIconButton(
                            onClick = { activeWebView?.goBack() },
                            enabled = !activeTab.isHome && activeTab.canGoBack,
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            description = "Back"
                        )
                        ToolbarIconButton(
                            onClick = { activeWebView?.goForward() },
                            enabled = !activeTab.isHome && activeTab.canGoForward,
                            icon = Icons.AutoMirrored.Filled.ArrowForward,
                            description = "Forward"
                        )
                        ToolbarIconButton(
                            onClick = {
                                if (activeTab.isHome) {
                                    navigateInActiveTab(UrlNavigator.HOME_URL)
                                } else if (activeTab.isLoading) {
                                    activeWebView?.stopLoading()
                                } else {
                                    activeWebView?.reload()
                                }
                            },
                            enabled = true,
                            icon = if (activeTab.isLoading) Icons.Default.Close else Icons.Default.Refresh,
                            description = if (activeTab.isLoading) "Stop" else "Reload"
                        )

                        // Rounded Address & Search Field
                        Surface(
                            color = ElevatedCharcoal,
                            shape = RoundedCornerShape(19.dp),
                            border = BorderStroke(
                                width = if (addressFocused) 1.5.dp else 1.dp,
                                color = if (addressFocused) AccentBlue else BorderCharcoal
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val httpsActive = !activeTab.isHome && UrlNavigator.isHttps(activeTab.url)
                                Icon(
                                    imageVector = if (httpsActive) Icons.Default.Lock else Icons.Default.Public,
                                    contentDescription = if (httpsActive) "HTTPS Secure" else "Web",
                                    tint = if (httpsActive) SecureTeal else TextMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (addressInput.isEmpty()) {
                                        Text(
                                            text = "Search or enter URL",
                                            color = TextMuted,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = addressInput,
                                        onValueChange = { addressInput = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = TextLight, fontSize = 13.sp),
                                        cursorBrush = SolidColor(AccentBlue),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                        keyboardActions = KeyboardActions(
                                            onGo = { navigateInActiveTab(addressInput) }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { addressFocused = it.isFocused }
                                    )
                                }
                                if (addressFocused && addressInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = { addressInput = "" },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear",
                                            tint = TextMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Compact Go button
                        Surface(
                            color = AccentBlue,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(38.dp)
                                .clickable { navigateInActiveTab(addressInput) }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = "Go",
                                    color = BgCharcoal,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        // New Tab button
                        ToolbarIconButton(
                            onClick = { openNewTab() },
                            enabled = true,
                            icon = Icons.Default.Add,
                            description = "New Tab"
                        )

                        // More Options menu
                        Box {
                            ToolbarIconButton(
                                onClick = { showMoreMenu = true },
                                enabled = true,
                                icon = Icons.Default.MoreVert,
                                description = "More Options"
                            )
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                                containerColor = ElevatedCharcoal
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Home", color = TextLight) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Home, contentDescription = null, tint = AccentBlue)
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        updateTab(activeTab.id) {
                                            it.copy(title = "New Tab", url = UrlNavigator.HOME_SENTINEL, isHome = true, isLoading = false)
                                        }
                                        addressInput = ""
                                    }
                                )
                                if (!activeTab.isHome) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (isBookmarked) "Remove Bookmark" else "Bookmark Page",
                                                color = TextLight
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                contentDescription = null,
                                                tint = AccentBlue
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            if (isBookmarked) {
                                                bookmarks.removeAll { it.url == activeTab.url }
                                            } else {
                                                bookmarks.add(0, BookmarkItem(activeTab.title, activeTab.url))
                                            }
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Fullscreen", color = TextLight) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Fullscreen, contentDescription = null, tint = AccentBlue)
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        isFullscreen = true
                                    }
                                )
                                if (tabs.size > 1) {
                                    DropdownMenuItem(
                                        text = { Text(if (showTabsBar) "Hide Tabs" else "Show Tabs (${tabs.size})", color = TextLight) },
                                        onClick = {
                                            showMoreMenu = false
                                            showTabsBar = !showTabsBar
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Optional compact tab strip (only shown if multiple tabs exist and toggled or >1 tab)
                    AnimatedVisibility(visible = tabs.size > 1 && showTabsBar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BgCharcoal)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            tabs.forEach { tab ->
                                val selected = tab.id == activeTab.id
                                Surface(
                                    color = if (selected) ElevatedCharcoal else SurfaceCharcoal,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (selected) AccentBlue else BorderCharcoal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(30.dp)
                                        .clickable { activeTabId = tab.id }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = tab.title,
                                            color = if (selected) TextLight else TextMuted,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Close tab",
                                            tint = TextMuted,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { closeTab(tab.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Subtle 2dp progress indicator inside toolbar
                    if (activeTab.isLoading) {
                        LinearProgressIndicator(
                            progress = { (activeTab.progress / 100f).coerceIn(0f, 1f) },
                            color = AccentBlue,
                            trackColor = ElevatedCharcoal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        )
                    }
                }
            }
        }

        // Dismissible error banner
        errorBanner?.let { message ->
            Surface(
                color = Color(0xFF3B1519),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFECACA),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { errorBanner = null }) {
                        Text("Dismiss", color = Color(0xFFFECACA))
                    }
                }
            }
        }

        // Main content area: fills all remaining space
        Box(modifier = Modifier.weight(1f)) {
            if (activeTab.isHome) {
                BrowserHomeScreen(
                    shortcuts = AutomotiveBrowserDefaults.shortcuts,
                    bookmarks = bookmarks,
                    recentSites = recentSites,
                    onNavigate = { input -> navigateInActiveTab(input) },
                    onRemoveBookmark = { bm -> bookmarks.removeAll { it.url == bm.url } },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val wv = getOrCreateWebView(activeTab.id)
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { container ->
                        if (container.childCount != 1 || container.getChildAt(0) !== wv) {
                            container.removeAllViews()
                            (wv.parent as? ViewGroup)?.removeView(wv)
                            container.addView(
                                wv,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isFullscreen) {
                Surface(
                    color = SurfaceCharcoal.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, BorderCharcoal),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    IconButton(
                        onClick = { isFullscreen = false },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FullscreenExit,
                            contentDescription = "Exit Fullscreen",
                            tint = TextLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolbarIconButton(
    onClick: () -> Unit,
    enabled: Boolean,
    icon: ImageVector,
    description: String
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(40.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) TextLight else TextMuted.copy(alpha = 0.35f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createSecureWebView(
    context: Context,
    onProgress: (Int) -> Unit,
    onTitle: (String) -> Unit,
    onStarted: (url: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onFinished: (url: String?, title: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onError: (String) -> Unit,
    onShowCustomView: (View?, WebChromeClient.CustomViewCallback?) -> Unit,
    onHideCustomView: () -> Unit
): WebView {
    return WebView(context).apply {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onProgress(newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    onTitle(title)
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                onShowCustomView(view, callback)
            }

            override fun onHideCustomView() {
                onHideCustomView()
            }
        }

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return true
                return if (UrlNavigator.isSupportedScheme(uri.scheme)) {
                    false
                } else {
                    onError("Blocked unsupported URI scheme: ${uri.scheme ?: "unknown"}")
                    true
                }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                onStarted(url, view?.canGoBack() == true, view?.canGoForward() == true)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                onFinished(url, view?.title, view?.canGoBack() == true, view?.canGoForward() == true)
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    onError("Page error (${error?.errorCode}): ${error?.description}")
                }
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                if (request?.isForMainFrame == true) {
                    onError("HTTP ${errorResponse?.statusCode}: ${errorResponse?.reasonPhrase}")
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                handler?.cancel()
                onError("SSL certificate error (${error?.primaryError}); connection cancelled.")
            }
        }
    }
}
