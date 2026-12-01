package com.pratyush.roadbrowse.gameexp

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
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
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private val BgCharcoal = Color(0xFF0D1015)
private val MenuSurface = Color(0xFF1A202B)
private val MenuBorder = Color(0xFF2B3444)
private val AccentBlue = Color(0xFF38BDF8)
private val TextLight = Color(0xFFF1F5F9)
private val TextMuted = Color(0xFF94A3B8)

/**
 * Phase 1.3 Minimal Single-Tab Browser:
 * - Google-inspired Home screen (RoadBrowse + one search/address bar)
 * - Single active WebView instance occupying maximum screen area
 * - Horizontal expanding navigation bar with 4 actions: Back, Forward, Refresh/Stop, Fullscreen
 * - Synchronized WebView history state across standard loads, redirects, and SPA navigation
 */
@Composable
fun AutomotiveBrowserScreen(
    entryPointLabel: String,
    displayId: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var isHome by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf("") }
    var isFullscreen by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var errorBanner by remember { mutableStateOf<String?>(null) }

    val prefs = remember {
        context.getSharedPreferences("roadbrowse_search_history", Context.MODE_PRIVATE)
    }
    var previousSearches by remember {
        mutableStateOf(
            (prefs.getString("queries", "") ?: "")
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        )
    }

    fun saveSearchHistory(updated: List<String>) {
        previousSearches = updated
        prefs.edit().putString("queries", updated.joinToString("\n")).apply()
    }

    fun recordSearch(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val updated = (listOf(trimmed) + previousSearches.filterNot { it.equals(trimmed, ignoreCase = true) }).take(8)
        saveSearchHistory(updated)
    }

    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customFullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val webView = remember {
        createSingleWebView(
            context = context,
            mainHandler = mainHandler,
            onProgress = { pct, back, fwd, url ->
                canGoBack = back
                canGoForward = fwd
                if (!url.isNullOrBlank()) currentUrl = url
                if (pct >= 100) {
                    isLoading = false
                }
            },
            onStarted = { back, fwd, url ->
                isLoading = true
                errorBanner = null
                canGoBack = back
                canGoForward = fwd
                if (!url.isNullOrBlank()) currentUrl = url
            },
            onHistoryUpdated = { back, fwd, url ->
                canGoBack = back
                canGoForward = fwd
                if (!url.isNullOrBlank()) currentUrl = url
            },
            onFinished = { back, fwd, url ->
                isLoading = false
                canGoBack = back
                canGoForward = fwd
                if (!url.isNullOrBlank()) currentUrl = url
            },
            onError = { msg, back, fwd ->
                isLoading = false
                canGoBack = back
                canGoForward = fwd
                errorBanner = msg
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
    }

    fun syncHistoryFromWebView() {
        canGoBack = webView.canGoBack()
        canGoForward = webView.canGoForward()
        webView.url?.let { if (it.isNotBlank()) currentUrl = it }
    }

    fun navigateTo(rawInput: String) {
        val resolved = UrlNavigator.resolveInput(rawInput)
        if (resolved == null) {
            errorBanner = "Blocked unsupported URI scheme. Only http:// and https:// are allowed."
            return
        }
        errorBanner = null
        recordSearch(rawInput)
        isHome = false
        isLoading = true
        currentUrl = resolved
        webView.loadUrl(resolved)
    }

    fun navigateBack(): Boolean {
        if (!isHome && webView.canGoBack()) {
            webView.goBack()
            syncHistoryFromWebView()
            return true
        }
        return false
    }

    fun navigateForward(): Boolean {
        if (!isHome && webView.canGoForward()) {
            webView.goForward()
            syncHistoryFromWebView()
            return true
        }
        return false
    }

    BackHandler(enabled = customFullscreenView != null || menuExpanded || isFullscreen || (!isHome && canGoBack)) {
        when {
            customFullscreenView != null -> {
                customFullscreenCallback?.onCustomViewHidden()
                customFullscreenView = null
                customFullscreenCallback = null
            }
            menuExpanded -> menuExpanded = false
            isFullscreen -> isFullscreen = false
            else -> navigateBack()
        }
    }

    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> webView.onResume()
                Lifecycle.Event.ON_PAUSE -> webView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            webView.stopLoading()
            webView.destroy()
        }
    }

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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BgCharcoal)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            errorBanner?.let { message ->
                Surface(
                    color = Color(0xFF3B1519),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = message,
                            color = Color(0xFFFECACA),
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isHome) {
                            TextButton(
                                onClick = {
                                    errorBanner = null
                                    isLoading = true
                                    webView.reload()
                                }
                            ) {
                                Text("Retry", color = AccentBlue, fontSize = 12.sp)
                            }
                        }
                        TextButton(onClick = { errorBanner = null }) {
                            Text("Dismiss", color = Color(0xFFFECACA), fontSize = 12.sp)
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                if (isHome) {
                    BrowserHomeScreen(
                        previousSearches = previousSearches,
                        onSubmitQueryOrUrl = { navigateTo(it) },
                        onRemoveSearch = { item ->
                            saveSearchHistory(previousSearches.filterNot { it == item })
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AndroidView(
                        factory = { webView },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Centered webpage loading overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isHome && isLoading,
                    enter = fadeIn(animationSpec = tween(180)),
                    exit = fadeOut(animationSpec = tween(180)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Surface(
                        color = MenuSurface.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MenuBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = AccentBlue,
                                trackColor = MenuBorder,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Loading...",
                                color = TextLight,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Transparent outside-tap scrim to collapse horizontal menu
        if (menuExpanded && !isFullscreen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { menuExpanded = false }
                    }
            )
        }

        // Floating Hamburger + Horizontal Expanding Toolbar (4 equally spaced actions)
        AnimatedVisibility(
            visible = !isFullscreen,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(180)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MenuSurface.copy(alpha = 0.92f),
                    shape = CircleShape,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (menuExpanded) AccentBlue else MenuBorder
                    )
                ) {
                    IconButton(
                        onClick = {
                            syncHistoryFromWebView()
                            menuExpanded = !menuExpanded
                        },
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = if (menuExpanded) Icons.Default.Close else Icons.Default.Menu,
                            contentDescription = "Navigation Menu",
                            tint = if (menuExpanded) AccentBlue else TextLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = menuExpanded,
                    enter = expandHorizontally(animationSpec = tween(220)) +
                        fadeIn(animationSpec = tween(200)) +
                        scaleIn(initialScale = 0.92f, animationSpec = tween(220)),
                    exit = shrinkHorizontally(animationSpec = tween(180)) +
                        fadeOut(animationSpec = tween(150)) +
                        scaleOut(targetScale = 0.92f, animationSpec = tween(180))
                ) {
                    Surface(
                        color = MenuSurface.copy(alpha = 0.95f),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, MenuBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            HorizontalMenuAction(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                label = "Back",
                                enabled = !isHome && canGoBack,
                                onClick = {
                                    menuExpanded = false
                                    navigateBack()
                                }
                            )
                            HorizontalMenuAction(
                                icon = Icons.AutoMirrored.Filled.ArrowForward,
                                label = "Forward",
                                enabled = !isHome && canGoForward,
                                onClick = {
                                    menuExpanded = false
                                    navigateForward()
                                }
                            )
                            HorizontalMenuAction(
                                icon = if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                                label = if (isLoading) "Stop" else "Refresh",
                                enabled = !isHome,
                                onClick = {
                                    menuExpanded = false
                                    if (isLoading) {
                                        webView.stopLoading()
                                        isLoading = false
                                    } else {
                                        errorBanner = null
                                        isLoading = true
                                        webView.reload()
                                    }
                                    syncHistoryFromWebView()
                                }
                            )
                            HorizontalMenuAction(
                                icon = Icons.Default.Fullscreen,
                                label = "Fullscreen",
                                enabled = true,
                                onClick = {
                                    menuExpanded = false
                                    isFullscreen = true
                                }
                            )
                        }
                    }
                }
            }
        }

        // Minimal exit-fullscreen control when in fullscreen mode
        AnimatedVisibility(
            visible = isFullscreen,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(180)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            Surface(
                color = MenuSurface.copy(alpha = 0.72f),
                shape = CircleShape,
                border = BorderStroke(1.dp, MenuBorder)
            ) {
                IconButton(
                    onClick = { isFullscreen = false },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FullscreenExit,
                        contentDescription = "Exit Fullscreen",
                        tint = TextLight,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HorizontalMenuAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) AccentBlue else TextMuted.copy(alpha = 0.45f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            color = if (enabled) TextLight else TextMuted.copy(alpha = 0.45f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createSingleWebView(
    context: Context,
    mainHandler: Handler,
    onProgress: (progress: Int, canGoBack: Boolean, canGoForward: Boolean, url: String?) -> Unit,
    onStarted: (canGoBack: Boolean, canGoForward: Boolean, url: String?) -> Unit,
    onHistoryUpdated: (canGoBack: Boolean, canGoForward: Boolean, url: String?) -> Unit,
    onFinished: (canGoBack: Boolean, canGoForward: Boolean, url: String?) -> Unit,
    onError: (message: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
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
                val back = view?.canGoBack() == true
                val fwd = view?.canGoForward() == true
                val current = view?.url
                mainHandler.post { onProgress(newProgress, back, fwd, current) }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                mainHandler.post { onShowCustomView(view, callback) }
            }

            override fun onHideCustomView() {
                mainHandler.post { onHideCustomView() }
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
                    val back = view?.canGoBack() == true
                    val fwd = view?.canGoForward() == true
                    mainHandler.post {
                        onError("Blocked unsupported URI scheme: ${uri.scheme ?: "unknown"}", back, fwd)
                    }
                    true
                }
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                val back = view?.canGoBack() == true
                val fwd = view?.canGoForward() == true
                mainHandler.post { onHistoryUpdated(back, fwd, url) }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                val back = view?.canGoBack() == true
                val fwd = view?.canGoForward() == true
                mainHandler.post { onStarted(back, fwd, url) }
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                val back = view?.canGoBack() == true
                val fwd = view?.canGoForward() == true
                mainHandler.post { onHistoryUpdated(back, fwd, url) }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val back = view?.canGoBack() == true
                val fwd = view?.canGoForward() == true
                mainHandler.post { onFinished(back, fwd, url) }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    val back = view?.canGoBack() == true
                    val fwd = view?.canGoForward() == true
                    val msg = "Page error (${error?.errorCode}): ${error?.description}"
                    mainHandler.post { onError(msg, back, fwd) }
                }
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                if (request?.isForMainFrame == true) {
                    val back = view?.canGoBack() == true
                    val fwd = view?.canGoForward() == true
                    val msg = "HTTP ${errorResponse?.statusCode}: ${errorResponse?.reasonPhrase}"
                    mainHandler.post { onError(msg, back, fwd) }
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                handler?.cancel()
                val back = view?.canGoBack() == true
                val fwd = view?.canGoForward() == true
                val msg = "SSL certificate error (${error?.primaryError}); connection cancelled."
                mainHandler.post { onError(msg, back, fwd) }
            }
        }
    }
}
