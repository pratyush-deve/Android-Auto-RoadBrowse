package com.pratyush.roadbrowse.gameexp

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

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
    val identityManager = remember { DesktopIdentityManager(context) }

    var isHome by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf("") }
    var isFullscreen by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var errorBanner by remember { mutableStateOf<String?>(null) }
    var isDesktopMode by remember { mutableStateOf(identityManager.isDesktopIdentityEnabled()) }
    var identityDiagnostics by remember { mutableStateOf<BrowserIdentityDiagnostics?>(null) }
    var deviceEnv by remember { mutableStateOf<DeviceEnvironmentInfo?>(null) }
    var jsProbe by remember { mutableStateOf<JsEnvironmentProbe?>(null) }
    var configAudit by remember { mutableStateOf<WebViewConfigAudit?>(null) }
    var nativeDrm by remember { mutableStateOf<NativeDrmDiagnostics?>(null) }
    var nativeCodecs by remember { mutableStateOf<List<NativeCodecSupport>>(emptyList()) }
    var jsMedia by remember { mutableStateOf<JsMediaDiagnostics?>(null) }
    var recentIssues by remember { mutableStateOf<List<String>>(emptyList()) }
    var showDiagnostics by remember { mutableStateOf(false) }
    val hotstarTracker = remember { HotstarDiagnosticsTracker() }
    var hotstarDiagManual by remember { mutableStateOf(false) }
    val hotstarDiagActive = hotstarDiagManual || HotstarDiagnosticsTracker.isHotstarUrl(currentUrl)

    fun recordDiagnosticIssue(issue: String) {
        val cleaned = issue.trim().take(200)
        if (cleaned.isEmpty()) return
        recentIssues = (listOf(cleaned) + recentIssues.filterNot { it == cleaned }).take(20)
    }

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

    var defaultRequestedWithAllowList by remember { mutableStateOf<Set<String>?>(null) }

    fun applyHotstarRequestedWithPolicy(targetWebView: WebView, url: String?) {
        val supported = WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)
        if (!supported) {
            hotstarTracker.updateRequestedWithStatus(supported = false, suppressedForHotstar = false)
            return
        }
        val settings = targetWebView.settings
        if (defaultRequestedWithAllowList == null) {
            defaultRequestedWithAllowList = runCatching {
                WebSettingsCompat.getRequestedWithHeaderOriginAllowList(settings)
            }.getOrNull()
        }
        val isHotstar = HotstarDiagnosticsTracker.isHotstarUrl(url)
        if (isHotstar) {
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
            hotstarTracker.updateRequestedWithStatus(supported = true, suppressedForHotstar = true)
        } else {
            defaultRequestedWithAllowList?.let { defaultList ->
                WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, defaultList)
            }
            hotstarTracker.updateRequestedWithStatus(supported = true, suppressedForHotstar = false)
        }
    }

    val webView = remember {
        createSingleWebView(
            context = context,
            mainHandler = mainHandler,
            identityManager = identityManager,
            initialDesktopMode = isDesktopMode,
            onIdentityApplied = { diag ->
                identityDiagnostics = diag
            },
            onMediaProbeResult = { parsed ->
                jsMedia = parsed
            },
            onDiagnosticIssue = { issue ->
                recordDiagnosticIssue(issue)
            },
            hotstarTracker = hotstarTracker,
            isHotstarCaptureActive = { hotstarDiagManual || HotstarDiagnosticsTracker.isHotstarUrl(currentUrl) },
            onPrepareNavigationUrl = { targetWebView, navUrl -> applyHotstarRequestedWithPolicy(targetWebView, navUrl) },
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
        applyHotstarRequestedWithPolicy(webView, resolved)
        webView.onResume()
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

    fun goHome() {
        menuExpanded = false
        errorBanner = null
        webView.stopLoading()
        webView.evaluateJavascript(
            "document.querySelectorAll('video,audio').forEach(function(m){try{m.pause();}catch(_){}});",
            null
        )
        webView.onPause()
        isLoading = false
        isHome = true
    }

    fun refreshDiagnostics() {
        deviceEnv = MediaDiagnosticsManager.collectDeviceEnvironment(context, displayId, entryPointLabel)
        identityDiagnostics = identityManager.applyIdentity(webView, isDesktopMode)
        configAudit = MediaDiagnosticsManager.auditWebViewConfig(webView)
        nativeDrm = MediaDiagnosticsManager.probeNativeWidevineDrm()
        nativeCodecs = MediaDiagnosticsManager.probeNativeCodecs()
        if (!isHome) {
            identityManager.probeJsEnvironment(webView) { probe ->
                jsProbe = probe
            }
            webView.evaluateJavascript(
                MediaDiagnosticsManager.buildJsMediaProbeScript(MEDIA_DIAG_BRIDGE_NAME),
                null
            )
        } else {
            jsProbe = null
            jsMedia = null
        }
    }

    fun toggleDesktopIdentity() {
        val nextMode = !isDesktopMode
        isDesktopMode = nextMode
        identityManager.setDesktopIdentityEnabled(nextMode)
        identityDiagnostics = identityManager.applyIdentity(webView, nextMode)
        if (!isHome) {
            errorBanner = null
            isLoading = true
            webView.reload()
        }
    }

    BackHandler(enabled = customFullscreenView != null || showDiagnostics || menuExpanded || isFullscreen || (!isHome && canGoBack)) {
        when {
            customFullscreenView != null -> {
                customFullscreenCallback?.onCustomViewHidden()
                customFullscreenView = null
                customFullscreenCallback = null
            }
            showDiagnostics -> showDiagnostics = false
            menuExpanded -> menuExpanded = false
            isFullscreen -> isFullscreen = false
            else -> navigateBack()
        }
    }

    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (!isHome) webView.onResume()
                Lifecycle.Event.ON_PAUSE -> {
                    CookieManager.getInstance().flush()
                    webView.onPause()
                }
                Lifecycle.Event.ON_STOP -> CookieManager.getInstance().flush()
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
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            HorizontalMenuAction(
                                icon = Icons.Default.Home,
                                label = "Home",
                                enabled = !isHome,
                                onClick = { goHome() }
                            )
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
                            HorizontalMenuAction(
                                icon = if (isDesktopMode) Icons.Default.Computer else Icons.Default.PhoneAndroid,
                                label = if (isDesktopMode) "Desktop" else "Mobile",
                                enabled = true,
                                onClick = {
                                    menuExpanded = false
                                    toggleDesktopIdentity()
                                }
                            )
                            HorizontalMenuAction(
                                icon = Icons.Default.Info,
                                label = "Diag",
                                enabled = true,
                                onClick = {
                                    menuExpanded = false
                                    refreshDiagnostics()
                                    showDiagnostics = true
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

        if (showDiagnostics) {
            DesktopIdentityDiagnosticsOverlay(
                deviceEnv = deviceEnv,
                diagnostics = identityDiagnostics,
                jsProbe = jsProbe,
                configAudit = configAudit,
                nativeDrm = nativeDrm,
                nativeCodecs = nativeCodecs,
                jsMedia = jsMedia,
                recentIssues = recentIssues,
                hotstarDiagActive = hotstarDiagActive,
                hotstarSummary = hotstarTracker.formatSummary(),
                onToggleHotstarDiag = { hotstarDiagManual = !hotstarDiagManual },
                onClearHotstarDiag = { hotstarTracker.clear() },
                isHome = isHome,
                onRefresh = { refreshDiagnostics() },
                onToggleMode = {
                    toggleDesktopIdentity()
                    refreshDiagnostics()
                },
                onDismiss = { showDiagnostics = false }
            )
        }
    }
}

@Composable
private fun DesktopIdentityDiagnosticsOverlay(
    deviceEnv: DeviceEnvironmentInfo?,
    diagnostics: BrowserIdentityDiagnostics?,
    jsProbe: JsEnvironmentProbe?,
    configAudit: WebViewConfigAudit?,
    nativeDrm: NativeDrmDiagnostics?,
    nativeCodecs: List<NativeCodecSupport>,
    jsMedia: JsMediaDiagnostics?,
    recentIssues: List<String>,
    hotstarDiagActive: Boolean,
    hotstarSummary: String,
    onToggleHotstarDiag: () -> Unit,
    onClearHotstarDiag: () -> Unit,
    isHome: Boolean,
    onRefresh: () -> Unit,
    onToggleMode: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val warnings = remember(diagnostics, configAudit, nativeDrm, jsMedia, recentIssues) {
        MediaDiagnosticsManager.computeCompatibilityWarnings(
            identity = diagnostics,
            configAudit = configAudit,
            nativeDrm = nativeDrm,
            jsMedia = jsMedia,
            recentIssues = recentIssues
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MenuSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MenuBorder),
            modifier = Modifier
                .widthIn(max = 660.dp)
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Browser & Media Diagnostics",
                        color = TextLight,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onToggleMode) {
                        Text(
                            text = if (diagnostics?.isDesktopMode == true) "Switch Mobile" else "Switch Desktop",
                            color = AccentBlue,
                            fontSize = 12.sp
                        )
                    }
                    TextButton(onClick = onRefresh) {
                        Text("Refresh", color = AccentBlue, fontSize = 12.sp)
                    }
                    IconButton(
                        onClick = {
                            val report = MediaDiagnosticsManager.formatDiagnosticsReport(
                                deviceEnv = deviceEnv,
                                identity = diagnostics,
                                jsProbe = jsProbe,
                                configAudit = configAudit,
                                nativeDrm = nativeDrm,
                                nativeCodecs = nativeCodecs,
                                jsMedia = jsMedia,
                                warnings = warnings,
                                recentIssues = recentIssues
                            ) + "\n\n[Hotstar Capture Mode (active=$hotstarDiagActive)]\n$hotstarSummary"
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("RoadBrowse Diagnostics", report))
                            Toast.makeText(context, "Diagnostics copied", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy Diagnostics",
                            tint = AccentBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Diagnostics",
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DiagnosticSectionHeader("0. Device & Execution Environment")
                DiagnosticRow(
                    label = "Hardware / OS",
                    value = "${deviceEnv?.manufacturer ?: "?"} ${deviceEnv?.model ?: "?"} (product=${deviceEnv?.product ?: "?"}) — Android ${deviceEnv?.androidVersion ?: "?"} (API ${deviceEnv?.apiLevel ?: 0})"
                )
                DiagnosticRow(
                    label = "Display / Host",
                    value = "displayId=${deviceEnv?.displayId ?: -1} (${deviceEnv?.displayName ?: "?"}), res=${deviceEnv?.displayResolution ?: "?"} | ${deviceEnv?.executionEnvironment ?: "Unknown"}"
                )

                DiagnosticSectionHeader("1. Browser Identity")
                DiagnosticRow(
                    label = "Identity Mode",
                    value = if (diagnostics?.isDesktopMode == true) "Desktop (Windows 10/11)" else "Mobile (Android Default)"
                )
                DiagnosticRow(
                    label = "Applied User-Agent",
                    value = diagnostics?.appliedUserAgent ?: "N/A"
                )
                if (!isHome) {
                    DiagnosticRow(label = "JS navigator.userAgent", value = jsProbe?.userAgent ?: "Probing...")
                    DiagnosticRow(label = "JS navigator.platform", value = jsProbe?.platform ?: "Probing...")
                    DiagnosticRow(label = "JS maxTouchPoints", value = jsProbe?.maxTouchPoints ?: "Probing...")
                    DiagnosticRow(
                        label = "JS Viewport / Screen",
                        value = if (jsProbe != null) {
                            "${jsProbe.viewportWidth}x${jsProbe.viewportHeight} (screen ${jsProbe.screenWidth}x${jsProbe.screenHeight})"
                        } else {
                            "Probing..."
                        }
                    )
                }

                DiagnosticSectionHeader("2. Chromium / WebView")
                DiagnosticRow(
                    label = "OS & Device",
                    value = "Android ${configAudit?.androidVersion ?: "?"} (API ${configAudit?.apiLevel ?: 0}) — ${configAudit?.deviceModel ?: "?"}"
                )
                DiagnosticRow(
                    label = "WebView / Chromium",
                    value = "${diagnostics?.chromiumVersion ?: "Unknown"} (${diagnostics?.chromiumPackage ?: "unknown"})"
                )
                DiagnosticRow(
                    label = "Settings Audit",
                    value = if (configAudit != null) {
                        "js=${configAudit.javaScriptEnabled}, dom=${configAudit.domStorageEnabled}, db=${configAudit.databaseEnabled}, " +
                            "hwAccel=${configAudit.hardwareAccelerated}, gestureReq=${configAudit.mediaPlaybackRequiresUserGesture}, " +
                            "mixed=${configAudit.mixedContentMode}, cookies=${configAudit.acceptCookies}, 3pCookies=${configAudit.acceptThirdPartyCookies}"
                    } else {
                        "N/A"
                    }
                )

                DiagnosticSectionHeader("3. Client Hints")
                DiagnosticRow(
                    label = "USER_AGENT_METADATA",
                    value = if (diagnostics?.userAgentMetadataSupported == true) "Supported" else "Unsupported (UA fallback)"
                )
                DiagnosticRow(
                    label = "Configured Metadata",
                    value = diagnostics?.metadataSummary ?: "N/A"
                )
                if (!isHome) {
                    DiagnosticRow(
                        label = "JS userAgentData",
                        value = "platform=${jsProbe?.uaDataPlatform ?: "Probing..."}, mobile=${jsProbe?.uaDataMobile ?: "Probing..."}"
                    )
                }

                DiagnosticSectionHeader("4. EME / Widevine")
                if (isHome) {
                    Text(
                        text = "Open an HTTPS webpage to probe live EME, Widevine, and MediaCapabilities.",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                } else {
                    DiagnosticRow(
                        label = "EME APIs",
                        value = if (jsMedia != null) {
                            "secureContext=${jsMedia.isSecureContext}, EME=${jsMedia.emeAvailable}, " +
                                "mediaCapabilities=${jsMedia.mediaCapabilitiesAvailable}, mediaDevices=${jsMedia.mediaDevicesAvailable}"
                        } else {
                            "Probing..."
                        }
                    )
                    DiagnosticRow(
                        label = "com.widevine.alpha",
                        value = if (jsMedia != null) {
                            "available=${jsMedia.widevineKeySystemAvailable}, granted=${jsMedia.widevineAccessGranted}, " +
                                "robustness=${jsMedia.supportedRobustnessLevels.joinToString().ifEmpty { "None" }}" +
                                (jsMedia.widevineError?.let { " | err=$it" } ?: "")
                        } else {
                            "Probing..."
                        }
                    )
                    if (!jsMedia?.robustnessResults.isNullOrEmpty()) {
                        DiagnosticRow(
                            label = "Per-Robustness EME Probe",
                            value = jsMedia?.robustnessResults?.joinToString("\n") { r ->
                                "${r.level}: ${if (r.granted) "GRANTED" else "REJECTED (${r.error ?: "unknown"})"}"
                            } ?: ""
                        )
                    }
                    if (!jsMedia?.supportedVideoCapabilities.isNullOrEmpty()) {
                        DiagnosticRow(
                            label = "Widevine Video Caps",
                            value = jsMedia?.supportedVideoCapabilities?.joinToString("; ") ?: ""
                        )
                    }
                    if (!jsMedia?.supportedAudioCapabilities.isNullOrEmpty()) {
                        DiagnosticRow(
                            label = "Widevine Audio Caps",
                            value = jsMedia?.supportedAudioCapabilities?.joinToString("; ") ?: ""
                        )
                    }
                }

                DiagnosticSectionHeader("5. Native DRM")
                DiagnosticRow(
                    label = "Widevine MediaDrm",
                    value = if (nativeDrm != null) {
                        "supported=${nativeDrm.widevineSupported} (mp4=${nativeDrm.mp4SchemeSupported}), level=${nativeDrm.securityLevel} (max=${nativeDrm.maxSecurityLevel}), sessions=${nativeDrm.maxSessionCount}, " +
                            "vendor=${nativeDrm.vendor}, version=${nativeDrm.version}, " +
                            "hdcp=${nativeDrm.hdcpLevel} (max ${nativeDrm.maxHdcpLevel}), systemId=${nativeDrm.systemId}" +
                            (nativeDrm.error?.let { " | $it" } ?: "")
                    } else {
                        "N/A"
                    }
                )

                DiagnosticSectionHeader("6. Video Codecs (Native MediaCodec ALL_CODECS)")
                nativeCodecs.forEach { codec ->
                    DiagnosticRow(
                        label = "${codec.label} (${codec.mimeType})",
                        value = "decoder=${codec.decoderAvailable}, hwAccel=${codec.hardwareAccelerated}, secure=${codec.secureDecoderAvailable}\n" +
                            "normal=[${codec.regularDecoders.joinToString().ifEmpty { "none" }}]\n" +
                            "secure=[${codec.secureDecoders.joinToString().ifEmpty { "none" }}]"
                    )
                }

                DiagnosticSectionHeader("7. Media Capabilities (JS MSE & decodingInfo)")
                if (isHome) {
                    Text(
                        text = "Open a webpage to probe MediaSource.isTypeSupported() and decodingInfo().",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                } else if (jsMedia?.codecs.isNullOrEmpty()) {
                    DiagnosticRow(label = "JS Codec Probe", value = jsMedia?.probeError ?: "Probing...")
                } else {
                    jsMedia?.codecs?.forEach { c ->
                        DiagnosticRow(
                            label = c.label,
                            value = "MSE=${c.mseSupported}, mcSupported=${c.mcSupported}, smooth=${c.smooth}, powerEfficient=${c.powerEfficient}"
                        )
                    }
                }

                DiagnosticSectionHeader("8. Compatibility Warnings")
                warnings.forEach { w ->
                    Text(
                        text = "• $w",
                        color = Color(0xFFFDE68A),
                        fontSize = 12.sp
                    )
                }
                if (recentIssues.isNotEmpty()) {
                    DiagnosticRow(
                        label = "Captured Console / HTTP Logs",
                        value = recentIssues.joinToString("\n")
                    )
                }

                DiagnosticSectionHeader("Hotstar Diagnostic Capture Mode")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (hotstarDiagActive) "Status: ACTIVE (auto on Hotstar or manual)" else "Status: INACTIVE",
                        color = if (hotstarDiagActive) AccentBlue else TextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onToggleHotstarDiag) {
                        Text(
                            text = if (hotstarDiagActive) "Force Off/Auto" else "Force On",
                            color = AccentBlue,
                            fontSize = 12.sp
                        )
                    }
                    TextButton(onClick = onClearHotstarDiag) {
                        Text("Clear", color = TextMuted, fontSize = 12.sp)
                    }
                }
                DiagnosticRow(
                    label = "Hotstar Trace (Sanitized)",
                    value = hotstarSummary
                )
            }
        }
    }
}

@Composable
private fun DiagnosticSectionHeader(title: String) {
    Column(modifier = Modifier.padding(top = 4.dp)) {
        HorizontalDivider(color = MenuBorder)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            color = TextLight,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            color = AccentBlue,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            color = TextLight,
            fontSize = 12.sp
        )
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

private const val MEDIA_DIAG_BRIDGE_NAME = "RoadBrowseMediaDiagBridge"
private const val HOTSTAR_DIAG_BRIDGE_NAME = "RoadBrowseHotstarDiagBridge"

private class RoadBrowseMediaBridge(
    private val mainHandler: Handler,
    private val onResult: (JsMediaDiagnostics) -> Unit
) {
    @JavascriptInterface
    fun onMediaProbeResult(json: String) {
        val parsed = MediaDiagnosticsManager.parseJsMediaProbe(json)
        mainHandler.post { onResult(parsed) }
    }
}

private class RoadBrowseHotstarBridge(
    private val tracker: HotstarDiagnosticsTracker
) {
    @JavascriptInterface
    fun onHotstarEvent(json: String) {
        tracker.ingestPassiveBridgeEvent(json)
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createSingleWebView(
    context: Context,
    mainHandler: Handler,
    identityManager: DesktopIdentityManager,
    initialDesktopMode: Boolean,
    onIdentityApplied: (BrowserIdentityDiagnostics) -> Unit,
    onMediaProbeResult: (JsMediaDiagnostics) -> Unit,
    onDiagnosticIssue: (String) -> Unit,
    hotstarTracker: HotstarDiagnosticsTracker,
    isHotstarCaptureActive: () -> Boolean,
    onPrepareNavigationUrl: (WebView, String?) -> Unit,
    onProgress: (progress: Int, canGoBack: Boolean, canGoForward: Boolean, url: String?) -> Unit,
    onStarted: (canGoBack: Boolean, canGoForward: Boolean, url: String?) -> Unit,
    onHistoryUpdated: (canGoBack: Boolean, canGoForward: Boolean, url: String?) -> Unit,
    onFinished: (canGoBack: Boolean, canGoForward: Boolean, url: String?) -> Unit,
    onError: (message: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onShowCustomView: (View?, WebChromeClient.CustomViewCallback?) -> Unit,
    onHideCustomView: () -> Unit
): WebView {
    val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    if (isDebuggable) {
        WebView.setWebContentsDebuggingEnabled(true)
    }
    return WebView(context).apply {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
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
        val webViewInstance = this
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webViewInstance, true)
        }
        addJavascriptInterface(
            RoadBrowseMediaBridge(mainHandler, onMediaProbeResult),
            MEDIA_DIAG_BRIDGE_NAME
        )
        addJavascriptInterface(
            RoadBrowseHotstarBridge(hotstarTracker),
            HOTSTAR_DIAG_BRIDGE_NAME
        )
        val initialDiagnostics = identityManager.applyIdentity(this, initialDesktopMode)
        hotstarTracker.updateRequestedWithStatus(
            supported = WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST),
            suppressedForHotstar = false
        )
        mainHandler.post { onIdentityApplied(initialDiagnostics) }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                val back = view?.canGoBack() == true
                val fwd = view?.canGoForward() == true
                val current = view?.url
                mainHandler.post { onProgress(newProgress, back, fwd, current) }
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                val isHttps = request.origin?.scheme.equals("https", ignoreCase = true)
                val wantsProtectedMedia = PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID in request.resources
                if (isHttps && wantsProtectedMedia) {
                    request.grant(arrayOf(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID))
                } else {
                    mainHandler.post {
                        onDiagnosticIssue(
                            "Denied permission request (${request.resources.joinToString()}) from ${request.origin?.host ?: "unknown"}"
                        )
                    }
                    request.deny()
                }
            }

            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                val msg = consoleMessage ?: return false
                if (msg.messageLevel() == ConsoleMessage.MessageLevel.ERROR ||
                    msg.messageLevel() == ConsoleMessage.MessageLevel.WARNING
                ) {
                    val src = msg.sourceId()?.substringAfterLast('/')?.substringBefore('?') ?: "js"
                    if (msg.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                        mainHandler.post {
                            onDiagnosticIssue("[Console ERROR] ${msg.message()} ($src:${msg.lineNumber()})")
                        }
                    }
                    if (isHotstarCaptureActive()) {
                        hotstarTracker.recordJsOrPlayerEvent(
                            category = "console.${msg.messageLevel().name.lowercase()}",
                            rawMessage = "${msg.message()} ($src:${msg.lineNumber()})"
                        )
                    }
                }
                return super.onConsoleMessage(consoleMessage)
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                mainHandler.post { onShowCustomView(view, callback) }
            }

            override fun onHideCustomView() {
                mainHandler.post { onHideCustomView() }
            }
        }

        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                if (request != null && isHotstarCaptureActive()) {
                    hotstarTracker.recordRequest(
                        method = request.method ?: "GET",
                        rawUrl = request.url.toString(),
                        isForMainFrame = request.isForMainFrame
                    )
                }
                return null
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return true
                if (request.isForMainFrame && view != null) {
                    onPrepareNavigationUrl(view, uri.toString())
                }
                return when (val action = ExternalUriHandler.handleUri(context, view, uri)) {
                    ExternalUriAction.AllowInWebView -> false
                    is ExternalUriAction.LoadFallbackUrl -> {
                        val back = view?.canGoBack() == true
                        val fwd = view?.canGoForward() == true
                        mainHandler.post { onStarted(back, fwd, action.url) }
                        true
                    }
                    is ExternalUriAction.LaunchedExternalApp -> true
                    is ExternalUriAction.BlockedOrUnavailable -> {
                        val back = view?.canGoBack() == true
                        val fwd = view?.canGoForward() == true
                        mainHandler.post { onError(action.message, back, fwd) }
                        true
                    }
                }
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                val back = view?.canGoBack() == true
                val fwd = view?.canGoForward() == true
                mainHandler.post { onHistoryUpdated(back, fwd, url) }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (view != null) {
                    onPrepareNavigationUrl(view, url)
                }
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
                CookieManager.getInstance().flush()
                if (HotstarDiagnosticsTracker.isHotstarUrl(url)) {
                    view?.evaluateJavascript(
                        HotstarDiagnosticsTracker.buildPassiveObserverScript(HOTSTAR_DIAG_BRIDGE_NAME),
                        null
                    )
                    view?.evaluateJavascript(
                        HotstarDiagnosticsTracker.buildHotstarStageLayoutFixScript(),
                        null
                    )
                }
                val back = view?.canGoBack() == true
                val fwd = view?.canGoForward() == true
                mainHandler.post { onFinished(back, fwd, url) }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request != null && isHotstarCaptureActive()) {
                    hotstarTracker.recordNetworkFailure(
                        method = request.method ?: "GET",
                        rawUrl = request.url.toString(),
                        errorCode = error?.errorCode ?: -1,
                        description = error?.description?.toString(),
                        isForMainFrame = request.isForMainFrame
                    )
                }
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
                val status = errorResponse?.statusCode ?: 0
                val hostPath = request?.url?.let { "${it.host ?: ""}${it.path ?: ""}" } ?: "unknown"
                if (status >= 400) {
                    if (isHotstarCaptureActive() && request != null) {
                        hotstarTracker.recordHttpError(
                            method = request.method ?: "GET",
                            rawUrl = request.url.toString(),
                            statusCode = status,
                            isForMainFrame = request.isForMainFrame,
                            reasonPhrase = errorResponse?.reasonPhrase
                        )
                    }
                    mainHandler.post {
                        onDiagnosticIssue("[HTTP $status] $hostPath (mainFrame=${request?.isForMainFrame == true})")
                    }
                }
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
