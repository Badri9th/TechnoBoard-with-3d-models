package com.techno.whiteboard.search

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.View
import android.view.Window
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.cardview.widget.CardView
import com.google.android.material.button.MaterialButton
import com.techno.whiteboard.R
import com.techno.whiteboard.ui.FloatingWindowBoundsHelper
import com.techno.whiteboard.ui.TooltipHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.net.URLEncoder

class FloatingBrowserView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val scope = CoroutineScope(Dispatchers.Main + Job())

    private val webView: WebView
    private val etUrl: EditText
    private val btnGo: ImageButton
    private val btnInsertHighRes: ImageButton
    private var detectedHighResUrl: String? = null
    private var detectedHighResFallbackUrl: String? = null
    private val btnBack: ImageButton
    private val btnRefresh: ImageButton
    private val btnClose: ImageButton
    private val btnToggleResize: ImageButton
    private val btnToggleMaximize: ImageButton
    private val headerLayout: View
    private val flSelectionOverlay: FrameLayout
    private val vBrowserSelectionBorder: View
    private val flResizeHandle: FrameLayout
    private val flResizeHandleBottomLeft: FrameLayout
    private val flResizeHandleBottomCenter: FrameLayout
    private val flResizeHandleMiddleRight: FrameLayout
    private val flResizeHandleMiddleLeft: FrameLayout
    private val ivBrowserIcon: ImageView
    private val tvBrowserTitle: TextView

    private val btnHeaderDesktopMode: ImageButton
    private val btnBrowserIncognito: ImageButton
    private val btnZoomOut: ImageButton
    private val btnZoomIn: ImageButton
    private val tvZoomLevel: TextView
    private val btnHeaderCapture: ImageButton
    private val btnHeaderCrop: ImageButton
    private val btnHeaderCancelCrop: ImageButton
    private val btnBrowserOverflow: ImageButton
    private val ivBrowserCornerGrip: ImageView
    private val chipQuickImages: TextView
    private val chipQuickYoutube: TextView
    private val chipQuickWiki: TextView
    private val chipQuickColor: TextView

    private val snipOverlay: SnipOverlayView

    var onCaptureImage: ((Bitmap) -> Unit)? = null
    var onCloseListener: (() -> Unit)? = null

    // Content zoom state (Default 67%)
    private var contentZoomPercent: Int = 67
    private var isUserManualZoom: Boolean = false

    // Incognito & Desktop Mode state
    private var isIncognito: Boolean = false
    private var isDesktopMode: Boolean = false
    private var defaultUserAgent: String? = null
    private var targetZoneLabel: String = ""
    var targetZoneIndex: Int = -1
        private set

    fun getResolvedZoneIndex(fallback: Int = 0): Int {
        if (targetZoneIndex >= 0) return targetZoneIndex
        return targetZoneLabel.removePrefix("Zone ").trim().toIntOrNull()?.minus(1)
            ?.takeIf { it >= 0 } ?: fallback
    }

    private fun resolveZoneIndexForBounds(): Int? {
        if (targetZoneIndex >= 0) return targetZoneIndex
        return targetZoneLabel.removePrefix("Zone ").trim().toIntOrNull()?.minus(1)
            ?.takeIf { it >= 0 }
    }

    private fun getZoneInnerMaxWidthPx(screenW: Int): Int {
        val zIdx = resolveZoneIndexForBounds() ?: return (screenW * 0.90f).toInt()
        val sb = rootView?.findViewById<com.techno.whiteboard.ui.SplitBoardContainer>(R.id.splitBoardContainer)
        if (sb != null && sb.splitMode != com.techno.whiteboard.model.SplitMode.FULL_SCREEN) {
            val pad = (8f * resources.displayMetrics.density).toInt()
            val minAllowed = (140 * resources.displayMetrics.density).toInt()
            val zb = sb.getZoneBounds(zIdx)
            if (zb.width() > 0f && zb.width() < screenW) {
                return (zb.width().toInt() - pad).coerceAtLeast(minAllowed)
            }
            val count = sb.getVisibleZoneCount().coerceAtLeast(1)
            return ((screenW / count) - pad).coerceAtLeast(minAllowed)
        }
        return (screenW * 0.90f).toInt()
    }

    // Resize mode state
    private var isResizeModeActive: Boolean = false

    // Maximize / Fullscreen state
    var isMaximized: Boolean = false
        private set
    private var restoreX: Float = 0f
    private var restoreY: Float = 0f
    private var restoreWidth: Int = -1
    private var restoreHeight: Int = -1

    var onMaximizeBoundsProvider: (() -> android.graphics.RectF)? = null
    var onMaximizeStateChanged: ((Boolean) -> Unit)? = null

    // Window size state for adjustable window
    private var windowWidth: Int = -1
    private var windowHeight: Int = -1

    // Drag tracking for moving window
    private var dragStartX = 0f
    private var dragStartY = 0f

    // Resize tracking for resizing window
    private var resizeTouchStartX = 0f
    private var resizeTouchStartY = 0f
    private var resizeInitialW = 0
    private var resizeInitialH = 0

    init {
        LayoutInflater.from(context).inflate(R.layout.view_floating_browser, this, true)

        webView = findViewById(R.id.webView)
        etUrl = findViewById(R.id.etBrowserUrl)
        etUrl.setSelectAllOnFocus(true)
        btnGo = findViewById(R.id.btnBrowserGo)
        btnInsertHighRes = findViewById(R.id.btnBrowserInsertHighRes)
        btnBack = findViewById(R.id.btnBrowserBack)
        btnRefresh = findViewById(R.id.btnBrowserRefresh)
        btnClose = findViewById(R.id.btnCloseBrowser)
        btnToggleResize = findViewById(R.id.btnToggleResize)
        btnToggleMaximize = findViewById(R.id.btnToggleMaximize)
        headerLayout = findViewById(R.id.llBrowserHeader)
        flSelectionOverlay = findViewById(R.id.flSelectionOverlay)
        vBrowserSelectionBorder = findViewById(R.id.vBrowserSelectionBorder)
        flResizeHandle = findViewById(R.id.flResizeHandle)
        flResizeHandleBottomLeft = findViewById(R.id.flResizeHandleBottomLeft)
        flResizeHandleBottomCenter = findViewById(R.id.flResizeHandleBottomCenter)
        flResizeHandleMiddleRight = findViewById(R.id.flResizeHandleMiddleRight)
        flResizeHandleMiddleLeft = findViewById(R.id.flResizeHandleMiddleLeft)
        ivBrowserIcon = findViewById(R.id.ivBrowserIcon)
        tvBrowserTitle = findViewById(R.id.tvBrowserTitle)

        btnHeaderDesktopMode = findViewById(R.id.btnHeaderDesktopMode)
        btnBrowserIncognito = findViewById(R.id.btnBrowserIncognito)
        btnZoomOut = findViewById(R.id.btnBrowserZoomOut)
        btnZoomIn = findViewById(R.id.btnBrowserZoomIn)
        tvZoomLevel = findViewById(R.id.tvBrowserZoomLevel)
        btnHeaderCapture = findViewById(R.id.btnHeaderCapture)
        btnHeaderCrop = findViewById(R.id.btnHeaderCrop)
        btnHeaderCancelCrop = findViewById(R.id.btnHeaderCancelCrop)
        btnBrowserOverflow = findViewById(R.id.btnBrowserOverflow)
        ivBrowserCornerGrip = findViewById(R.id.ivBrowserCornerGrip)
        chipQuickImages = findViewById(R.id.chipQuickImages)
        chipQuickYoutube = findViewById(R.id.chipQuickYoutube)
        chipQuickWiki = findViewById(R.id.chipQuickWiki)
        chipQuickColor = findViewById(R.id.chipQuickColor)

        snipOverlay = findViewById(R.id.snipOverlay)

        // Clip WebView container bottom corners cleanly to match the 16dp glass shell border
        (webView.parent as? View)?.let { webContainer ->
            val cornerRadiusPx = 15f * resources.displayMetrics.density
            webContainer.outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    // Shift top edge up by cornerRadiusPx so only the bottom corners are rounded
                    outline.setRoundRect(
                        0,
                        (-cornerRadiusPx).toInt(),
                        view.width,
                        view.height,
                        cornerRadiusPx
                    )
                }
            }
            webContainer.clipToOutline = true
        }

        val prefs = context.getSharedPreferences("techno_whiteboard_prefs", Context.MODE_PRIVATE)
        contentZoomPercent = prefs.getInt("floating_browser_default_scale", 67)
        isDesktopMode = prefs.getBoolean("floating_browser_default_desktop_mode", false)

        setupWebView()
        setupListeners()
        setupTooltips()
        tvZoomLevel.text = "$contentZoomPercent%"
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val dm = resources.displayMetrics
        val screenW = dm.widthPixels
        val screenH = dm.heightPixels

        val zoneCapW = getZoneInnerMaxWidthPx(screenW)
        val maxAvailableW = if (isMaximized) zoneCapW else minOf((screenW * 0.90f).toInt(), zoneCapW)
        val bottomToolbar = rootView?.findViewById<View>(R.id.llUnifiedBottomToolbar)
        val tbBottomTop = if (bottomToolbar != null && bottomToolbar.y > 0) bottomToolbar.y else (screenH - 72f * dm.density)
        val maxAvailableH = if (isMaximized) screenH else (tbBottomTop - 12f * dm.density).toInt().coerceAtLeast((220 * dm.density).toInt())

        val minAllowedW = minOf((220 * dm.density).toInt(), maxAvailableW)
        val minAllowedH = (180 * dm.density).toInt()

        // Initialize default size if not yet set (increased height stopping cleanly above bottom toolbar)
        if (windowWidth <= 0 || windowHeight <= 0) {
            val defaultW = (screenW * 0.32f).toInt().coerceIn(minAllowedW, (460 * dm.density).toInt())
            val defaultH = (maxAvailableH * 0.96f).toInt().coerceIn(minAllowedH, maxAvailableH)
            windowWidth = minOf(maxAvailableW, defaultW)
            windowHeight = minOf(maxAvailableH, defaultH)
        } else {
            val maxW = if (isMaximized) screenW else maxAvailableW
            val maxH = if (isMaximized) screenH else maxAvailableH
            windowWidth = windowWidth.coerceIn(minAllowedW, maxW)
            windowHeight = windowHeight.coerceIn(minAllowedH, maxH)
        }

        val wSpec = MeasureSpec.makeMeasureSpec(windowWidth, MeasureSpec.EXACTLY)
        val hSpec = MeasureSpec.makeMeasureSpec(windowHeight, MeasureSpec.EXACTLY)
        super.onMeasure(wSpec, hSpec)
    }

    fun toggleMaximize() {
        if (isMaximized) {
            // Restore window to previous floating state
            isMaximized = false
            x = restoreX
            y = restoreY
            windowWidth = restoreWidth
            windowHeight = restoreHeight
            layoutParams?.let {
                it.width = windowWidth
                it.height = windowHeight
                layoutParams = it
            }
            btnToggleMaximize.setImageResource(R.drawable.ic_maximize)
            btnToggleMaximize.contentDescription = "Maximize Window"
            btnToggleResize.visibility = View.VISIBLE
            onMaximizeStateChanged?.invoke(false)
            requestLayout()
        } else {
            // Maximize window to cover full canvas/zone
            restoreX = x
            restoreY = y
            restoreWidth = if (windowWidth > 0) windowWidth else width
            restoreHeight = if (windowHeight > 0) windowHeight else height

            val maxBounds = onMaximizeBoundsProvider?.invoke()
            if (maxBounds != null) {
                x = maxBounds.left
                y = maxBounds.top
                windowWidth = (maxBounds.right - maxBounds.left).toInt()
                windowHeight = (maxBounds.bottom - maxBounds.top).toInt()
            }
            layoutParams?.let {
                it.width = windowWidth
                it.height = windowHeight
                layoutParams = it
            }
            isMaximized = true
            btnToggleMaximize.setImageResource(R.drawable.ic_restore)
            btnToggleMaximize.contentDescription = "Restore Window"
            btnToggleResize.visibility = View.GONE
            hideResizeMode()
            onMaximizeStateChanged?.invoke(true)
            requestLayout()
        }
    }

    fun toggleResizeMode() {
        if (isResizeModeActive) {
            hideResizeMode()
        } else {
            showResizeMode()
        }
    }

    fun showResizeMode() {
        isResizeModeActive = true
        flSelectionOverlay.visibility = View.VISIBLE
        btnToggleResize.imageTintList = ColorStateList.valueOf(Color.parseColor("#38BDF8"))
    }

    fun hideResizeMode() {
        isResizeModeActive = false
        flSelectionOverlay.visibility = View.GONE
        btnToggleResize.imageTintList = ColorStateList.valueOf(Color.parseColor("#94A3B8"))
    }

    inner class BrowserJsBridge {
        @android.webkit.JavascriptInterface
        fun onImageClicked(imageUrl: String) {
            post {
                handleImageClicked(imageUrl)
            }
        }

        @android.webkit.JavascriptInterface
        fun onImageClickedWithFallback(imageUrl: String, fallbackUrl: String) {
            post {
                handleImageClicked(imageUrl, fallbackUrl)
            }
        }

        @android.webkit.JavascriptInterface
        fun onImageLongClicked(imageUrl: String) {
            post {
                showInsertImagePrompt(imageUrl)
            }
        }

        @android.webkit.JavascriptInterface
        fun onImageLongClickedWithFallback(imageUrl: String, fallbackUrl: String) {
            post {
                showInsertImagePrompt(imageUrl, fallbackUrl)
            }
        }

        @android.webkit.JavascriptInterface
        fun onHighResImageDetected(imageUrl: String, fallbackUrl: String) {
            post {
                if (imageUrl.isNotEmpty() || fallbackUrl.isNotEmpty()) {
                    detectedHighResUrl = imageUrl.ifEmpty { fallbackUrl }
                    detectedHighResFallbackUrl = fallbackUrl.ifEmpty { null }
                    btnInsertHighRes.visibility = View.VISIBLE
                } else {
                    detectedHighResUrl = null
                    detectedHighResFallbackUrl = null
                    btnInsertHighRes.visibility = View.GONE
                }
            }
        }

        @android.webkit.JavascriptInterface
        fun onHighResImageCleared() {
            post {
                detectedHighResUrl = null
                detectedHighResFallbackUrl = null
                btnInsertHighRes.visibility = View.GONE
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        try {
            WebView.setWebContentsDebuggingEnabled(true)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        // Disable built-in double-tap and gesture zoom so rapid tapping/coloring never triggers zooming
        settings.setSupportZoom(false)
        settings.builtInZoomControls = false
        settings.displayZoomControls = false
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        settings.mediaPlaybackRequiresUserGesture = false
        settings.setSupportMultipleWindows(false)
        defaultUserAgent = settings.userAgentString
        applyDesktopModeSettings(isDesktopMode)
        settings.javaScriptCanOpenWindowsAutomatically = true
        val rawUa = settings.userAgentString
        settings.userAgentString = rawUa.replace("; wv", "")
        webView.setInitialScale(contentZoomPercent)
        settings.textZoom = 100

        webView.addJavascriptInterface(BrowserJsBridge(), "AndroidBridge")

        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                injectDoubleTapPrevention()
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase() ?: ""
                if (scheme == "http" || scheme == "https") {
                    return handleUrlNavigation(uri.toString())
                }
                return true
            }

            @Suppress("DEPRECATION")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (url == null) return false
                if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
                    return handleUrlNavigation(url)
                }
                return true
            }

            override fun onReceivedSslError(view: WebView?, handler: android.webkit.SslErrorHandler?, error: android.net.http.SslError?) {
                handler?.proceed()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (url != null && !etUrl.hasFocus()) {
                    etUrl.setText(url)
                }
                injectDoubleTapPrevention()
                injectImageClickScript()
                applyContentZoom(contentZoomPercent, fromUser = false, forceReflow = isDesktopMode)
                if (isDesktopMode) {
                    // Desktop pages frequently rewrite viewport/layout after onPageFinished;
                    // re-apply the saved zoom briefly after layout settles so it doesn't stick at 100%.
                    postDelayed({ applyContentZoom(contentZoomPercent, fromUser = false, forceReflow = true) }, 200L)
                    postDelayed({ applyContentZoom(contentZoomPercent, fromUser = false, forceReflow = false) }, 550L)
                }
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                if (newProgress > 50) {
                    injectImageClickScript()
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message?
            ): Boolean {
                val hitResult = view?.hitTestResult
                val targetUrl = hitResult?.extra
                if (!targetUrl.isNullOrEmpty() &&
                    (targetUrl.startsWith("http://", ignoreCase = true) ||
                        targetUrl.startsWith("https://", ignoreCase = true))
                ) {
                    if (!handleUrlNavigation(targetUrl)) {
                        view.loadUrl(targetUrl)
                    }
                    return false
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val tempWebView = WebView(context)
                tempWebView.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        v: WebView?,
                        request: android.webkit.WebResourceRequest?
                    ): Boolean {
                        val nextUrl = request?.url?.toString() ?: return true
                        if (!handleUrlNavigation(nextUrl)) {
                            view?.loadUrl(nextUrl)
                        }
                        tempWebView.destroy()
                        return true
                    }
                }
                transport.webView = tempWebView
                resultMsg.sendToTarget()
                return true
            }
        }

        // Long press on ANY image on the web page to show minimal insert option dialog
        webView.setOnLongClickListener {
            val result = webView.hitTestResult
            if (result.type == WebView.HitTestResult.IMAGE_TYPE || result.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
                val imageUrl = result.extra
                if (!imageUrl.isNullOrEmpty()) {
                    showInsertImagePrompt(imageUrl)
                    return@setOnLongClickListener true
                }
            }
            false
        }

        // Default to Google Images
        loadUrlOrSearch("https://images.google.com")
    }

    private fun handleUrlNavigation(url: String): Boolean {
        val lower = url.lowercase()
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") ||
            lower.endsWith(".webp") || lower.endsWith(".svg") || lower.endsWith(".gif") ||
            lower.contains(".jpg?") || lower.contains(".jpeg?") || lower.contains(".png?") ||
            lower.contains(".webp?") || lower.contains(".svg?") || lower.contains(".gif?")
        ) {
            handleImageClicked(url)
            return true
        }
        if (url.contains("/imgres?")) {
            try {
                val uri = android.net.Uri.parse(url)
                val imgUrl = uri.getQueryParameter("imgurl")
                if (!imgUrl.isNullOrEmpty()) {
                    handleImageClicked(imgUrl)
                    return true
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return false // Allow all normal web browsing!
    }

    private fun injectDoubleTapPrevention() {
        val js = """
            javascript:(function() {
                try {
                    if (!document.getElementById('wb-no-double-tap')) {
                        var s = document.createElement('style');
                        s.id = 'wb-no-double-tap';
                        s.textContent = '*, html, body, canvas, div, a, button { touch-action: manipulation !important; }';
                        var head = document.head || document.getElementsByTagName('head')[0] || document.documentElement;
                        if (head) head.appendChild(s);
                    }
                    if (!window.__wb_dblclick_disabled) {
                        window.__wb_dblclick_disabled = true;
                        document.addEventListener('dblclick', function(e) {
                            e.preventDefault();
                            e.stopPropagation();
                        }, true);
                    }
                } catch(e) {}
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private fun injectImageClickScript() {
        val js = """
            javascript:(function() {
                if (window.__wb_img_injected) {
                    if (window.__wb_update_btn) window.__wb_update_btn();
                    return;
                }
                window.__wb_img_injected = true;

                // Prevent Google carousel slide bleeding and stabilize preview container
                try {
                    var style = document.createElement('style');
                    style.id = 'wb-fix-styles';
                    style.textContent = 'div[jsname="dTDiAc"] { overflow: hidden !important; } div[jsname="figiqf"] { overflow: hidden !important; max-width: 100vw !important; } div[jsname="ujKaBc"] { overflow: hidden !important; }';
                    if (document.head) document.head.appendChild(style);
                } catch(e) {}

                var lastTappedImg = null;
                var lastTappedLink = null;

                document.addEventListener('click', function(ev) {
                    var t = ev.target;
                    if (!t) return;
                    if (t.id === 'wb-global-insert-btn' || (t.closest && t.closest('#wb-global-insert-btn'))) return;
                    if (t.tagName === 'IMG') {
                        lastTappedImg = t;
                    } else if (t.querySelector && t.querySelector('img')) {
                        lastTappedImg = t.querySelector('img');
                    } else if (t.closest) {
                        lastTappedImg = t.closest('img') || (t.closest('a') ? t.closest('a').querySelector('img') : null);
                    }
                    var a = t.closest ? t.closest('a') : null;
                    if (a && a.href) {
                        lastTappedLink = a.href;
                    }
                    setTimeout(updateInsertHighResButton, 200);
                    setTimeout(updateInsertHighResButton, 500);
                    setTimeout(updateInsertHighResButton, 900);
                }, true);

                function findGoogleSourceImage(imgSrc) {
                    if (!imgSrc) return null;
                    var match = imgSrc.match(/tbn:([a-zA-Z0-9_\-]+)/);
                    if (!match) return null;
                    var key = match[1];

                    var scripts = document.querySelectorAll('script');
                    for (var i = 0; i < scripts.length; i++) {
                        var text = scripts[i].textContent;
                        var pos = text.indexOf(key);
                        if (pos !== -1) {
                            var sub = text.substring(pos, pos + 1000);
                            var m = sub.match(/\[\"(https?:[^\"]+)\",\s*(\d+),\s*(\d+)\]/);
                            if (m && m[1]) {
                                var url = m[1].replace(/\\u0026/g, '&').replace(/\\u003d/g, '=').replace(/\\\\/g, '');
                                return { url: url, width: parseInt(m[2]), height: parseInt(m[3]) };
                            }
                        }
                    }
                    return null;
                }

                function getHighResImageUrl(img) {
                    if (!img) return null;
                    var rawSrc = img.currentSrc || img.src || '';

                    // 1. Google embedded source data lookup from scripts
                    var gSource = findGoogleSourceImage(rawSrc);
                    if (gSource && gSource.url) {
                        return gSource.url;
                    }

                    // 2. Direct clean HTTP URL (not a tiny google thumbnail)
                    if (rawSrc && rawSrc.indexOf('http') === 0 &&
                        rawSrc.indexOf('gstatic.com/images?q=tbn') === -1 &&
                        rawSrc.indexOf('encrypted-tbn') === -1) {
                        if ((rawSrc.indexOf('googleusercontent.com') !== -1 || rawSrc.indexOf('gstatic.com') !== -1) && /=[swh]\d+/i.test(rawSrc)) {
                            return rawSrc.replace(/=[swh]\d+.*$/i, '=s0');
                        }
                        return rawSrc;
                    }

                    // 3. Search container or parent anchor tags for imgurl= parameter
                    var container = img.closest ? img.closest('div[jscontroller], div[jsname], [role="dialog"], c-wiz, figure, a') : null;
                    if (container) {
                        var links = container.querySelectorAll ? container.querySelectorAll('a[href*="imgurl="]') : [];
                        for (var l = 0; l < links.length; l++) {
                            var match = links[l].href.match(/[\?&]imgurl=([^&]+)/);
                            if (match && match[1]) {
                                try { return decodeURIComponent(match[1]); } catch(e) {}
                            }
                        }
                    }

                    // 4. Check if lastTappedLink has imgurl=
                    if (lastTappedLink && lastTappedLink.indexOf('imgurl=') !== -1) {
                        var mTap = lastTappedLink.match(/[\?&]imgurl=([^&]+)/);
                        if (mTap && mTap[1]) {
                            try { return decodeURIComponent(mTap[1]); } catch(e) {}
                        }
                    }

                    // 5. Data attributes on image or container
                    var highResAttrs = [
                        'data-original', 'data-highres', 'data-full-url', 'data-src-large',
                        'data-large-file', 'data-zoom-src', 'data-actualsrc', 'data-old-hires',
                        'data-src', 'data-lazy-src', 'data-orig-file'
                    ];
                    for (var i = 0; i < highResAttrs.length; i++) {
                        var val = img.getAttribute(highResAttrs[i]);
                        if (val && (val.indexOf('http') === 0 || val.indexOf('data:image') === 0)) {
                            return val;
                        }
                    }

                    // 6. srcset candidate with highest resolution
                    if (img.srcset) {
                        try {
                            var candidates = img.srcset.split(',').map(function(s) {
                                var p = s.trim().split(/\s+/);
                                var u = p[0];
                                var d = p[1] || '1x';
                                var score = 1;
                                if (d.endsWith('w')) score = parseInt(d) || 1;
                                else if (d.endsWith('x')) score = (parseFloat(d) || 1) * 1000;
                                return { url: u, score: score };
                            });
                            candidates.sort(function(a, b) { return b.score - a.score; });
                            if (candidates.length > 0 && candidates[0].url) {
                                return candidates[0].url;
                            }
                        } catch(e) {}
                    }

                    // 7. Wikipedia thumb stripping
                    if (rawSrc.indexOf('upload.wikimedia.org') !== -1 && rawSrc.indexOf('/thumb/') !== -1) {
                        var parts = rawSrc.split('/');
                        var thumbIdx = parts.indexOf('thumb');
                        if (thumbIdx !== -1 && parts.length > thumbIdx + 1) {
                            parts.splice(thumbIdx, 1);
                            parts.pop();
                            return parts.join('/');
                        }
                    }

                    if ((rawSrc.indexOf('googleusercontent.com') !== -1 || rawSrc.indexOf('gstatic.com') !== -1) && /=[swh]\d+/i.test(rawSrc)) {
                        return rawSrc.replace(/=[swh]\d+.*$/i, '=s0');
                    }

                    return rawSrc;
                }

                function findActivePreviewImage() {
                    var winW = window.innerWidth;
                    var winH = window.innerHeight;
                    var isGoogle = location.hostname.indexOf('google.') !== -1;

                    if (isGoogle) {
                        // 1. Google Images preview image classes (works on both Mobile center & Desktop side-panel)
                        var previewClasses = ['sFlh5c', 'iPVvYb', 'r48jcc', 'K35Dqb', 'n3VNCb', 'pT0Scc'];
                        var bestPImg = null;
                        var bestArea = 0;
                        for (var i = 0; i < previewClasses.length; i++) {
                            var pImgs = document.querySelectorAll('img.' + previewClasses[i]);
                            for (var j = 0; j < pImgs.length; j++) {
                                var im = pImgs[j];
                                if (im.src && (im.offsetWidth > 60 || im.naturalWidth > 60)) {
                                    var r = im.getBoundingClientRect();
                                    if (r.width > 60 && r.height > 60 &&
                                        r.right > 10 && r.left < winW - 10 &&
                                        r.bottom > 10 && r.top < winH - 10) {
                                        var area = r.width * r.height;
                                        if (area > bestArea) {
                                            bestArea = area;
                                            bestPImg = im;
                                        }
                                    }
                                }
                            }
                        }
                        if (bestPImg) return bestPImg;

                        // 2. Google Images preview containers (mobile + desktop side drawer / dialog)
                        var previewContainers = document.querySelectorAll(
                            'div[jsname="figiqf"], div[jsname="ujKaBc"], div[jsname="CGzTbd"], div[jsname="v6700c"], div#islsp, div[role="dialog"], div[aria-modal="true"]'
                        );
                        for (var c = 0; c < previewContainers.length; c++) {
                            var container = previewContainers[c];
                            if (container.offsetWidth > 50 && container.offsetHeight > 50) {
                                var imgs = container.querySelectorAll('img');
                                for (var k = 0; k < imgs.length; k++) {
                                    var cImg = imgs[k];
                                    var cr = cImg.getBoundingClientRect();
                                    if (cr.width > 80 && cr.height > 60 &&
                                        cr.right > 10 && cr.left < winW - 10 &&
                                        cr.bottom > 10 && cr.top < winH - 10 &&
                                        cImg.src && cImg.src.indexOf('data:image/svg') === -1) {
                                        return cImg;
                                    }
                                }
                            }
                        }
                    } else {
                        // Non-Google pages: lightbox / modal / dialog images (desktop & mobile)
                        var dialogs = document.querySelectorAll('[role="dialog"] img, [aria-modal="true"] img, .modal img, .lightbox img');
                        for (var d = 0; d < dialogs.length; d++) {
                            var dImg = dialogs[d];
                            var dr = dImg.getBoundingClientRect();
                            if (dr.width > 100 && dr.height > 80 &&
                                dr.right > 10 && dr.left < winW - 10 &&
                                dr.bottom > 10 && dr.top < winH - 10) {
                                return dImg;
                            }
                        }
                    }

                    // 3. Fallback: last clicked/tapped image if still visible in viewport
                    if (lastTappedImg && document.contains(lastTappedImg) && lastTappedImg.src &&
                        lastTappedImg.src.indexOf('data:image/svg') === -1) {
                        var lr = lastTappedImg.getBoundingClientRect();
                        if (lr.width >= 60 && lr.height >= 60 &&
                            lr.right > 10 && lr.left < winW - 10 &&
                            lr.bottom > 10 && lr.top < winH - 10) {
                            return lastTappedImg;
                        }
                    }

                    return null;
                }

                function findImageAtPoint(x, y) {
                    if (document.elementsFromPoint) {
                        var elements = document.elementsFromPoint(x, y);
                        for (var i = 0; i < elements.length; i++) {
                            var el = elements[i];
                            if (!el) continue;
                            if (el.tagName === 'IMG' && el.src) return el;
                            if (el.querySelector) {
                                var inner = el.querySelector('img');
                                if (inner && inner.src) return inner;
                            }
                        }
                    } else if (document.elementFromPoint) {
                        var el = document.elementFromPoint(x, y);
                        if (el && el.tagName === 'IMG' && el.src) return el;
                        if (el && el.querySelector) {
                            var inImg = el.querySelector('img');
                            if (inImg && inImg.src) return inImg;
                        }
                    }
                    var preview = findActivePreviewImage();
                    if (preview) {
                        var pr = preview.getBoundingClientRect();
                        if (x >= pr.left && x <= pr.right && y >= pr.top && y <= pr.bottom) {
                            return preview;
                        }
                    }
                    return null;
                }

                function updateInsertHighResButton() {
                    var activeImg = findActivePreviewImage();
                    if (activeImg) {
                        var r = activeImg.getBoundingClientRect();
                        if (r.bottom < 40 || r.top > window.innerHeight - 30 || r.right < 40 || r.left > window.innerWidth - 30) {
                            if (window.AndroidBridge && window.AndroidBridge.onHighResImageCleared) {
                                window.AndroidBridge.onHighResImageCleared();
                            }
                            return;
                        }
                        var fallbackSrc = activeImg.currentSrc || activeImg.src || '';
                        var bestSrc = getHighResImageUrl(activeImg) || fallbackSrc;
                        if (window.AndroidBridge && window.AndroidBridge.onHighResImageDetected) {
                            window.AndroidBridge.onHighResImageDetected(bestSrc, fallbackSrc);
                        }
                    } else {
                        if (window.AndroidBridge && window.AndroidBridge.onHighResImageCleared) {
                            window.AndroidBridge.onHighResImageCleared();
                        }
                    }
                }
                window.__wb_update_btn = updateInsertHighResButton;

                setInterval(updateInsertHighResButton, 600);
                window.addEventListener('scroll', updateInsertHighResButton, { passive: true });
                window.addEventListener('touchend', function() { setTimeout(updateInsertHighResButton, 250); }, { passive: true });

                var pressTimer = null;
                var didLongPress = false;
                var touchStartX = 0;
                var touchStartY = 0;
                var isScrolling = false;

                function handlePointerStart(clientX, clientY, target) {
                    didLongPress = false;
                    if (pressTimer) { clearTimeout(pressTimer); pressTimer = null; }
                    touchStartX = clientX;
                    touchStartY = clientY;
                    isScrolling = false;

                    if (target && (target.id === 'wb-global-insert-btn' || (target.closest && target.closest('#wb-global-insert-btn')))) {
                        return;
                    }

                    var img = findImageAtPoint(touchStartX, touchStartY);
                    if (img) {
                        lastTappedImg = img;
                        setTimeout(updateInsertHighResButton, 150);
                        var fallbackSrc = img.currentSrc || img.src || '';
                        var highResUrl = getHighResImageUrl(img) || fallbackSrc;
                        if (highResUrl) {
                            pressTimer = setTimeout(function() {
                                if (!isScrolling && window.AndroidBridge) {
                                    didLongPress = true;
                                    if (window.AndroidBridge.onImageLongClickedWithFallback) {
                                        window.AndroidBridge.onImageLongClickedWithFallback(highResUrl, fallbackSrc);
                                    } else if (window.AndroidBridge.onImageLongClicked) {
                                        window.AndroidBridge.onImageLongClicked(highResUrl);
                                    }
                                }
                            }, 450);
                        }
                    }
                }

                document.addEventListener('touchstart', function(e) {
                    if (!e.touches || e.touches.length === 0) return;
                    handlePointerStart(e.touches[0].clientX, e.touches[0].clientY, e.target);
                }, { capture: true, passive: true });

                document.addEventListener('mousedown', function(e) {
                    if (e.button !== 0) return;
                    handlePointerStart(e.clientX, e.clientY, e.target);
                }, { capture: true, passive: true });

                document.addEventListener('touchmove', function(e) {
                    if (e.touches && e.touches.length > 0) {
                        var dx = e.touches[0].clientX - touchStartX;
                        var dy = e.touches[0].clientY - touchStartY;
                        if (Math.hypot(dx, dy) > 25) {
                            isScrolling = true;
                            if (pressTimer) { clearTimeout(pressTimer); pressTimer = null; }
                        }
                    }
                }, { capture: true, passive: true });

                document.addEventListener('touchend', function(e) {
                    if (pressTimer) { clearTimeout(pressTimer); pressTimer = null; }
                    if (didLongPress) {
                        e.preventDefault();
                        e.stopPropagation();
                        return false;
                    }
                }, { capture: true });

                document.addEventListener('touchcancel', function() {
                    if (pressTimer) { clearTimeout(pressTimer); pressTimer = null; }
                }, { capture: true, passive: true });

                document.addEventListener('mousemove', function(e) {
                    if (pressTimer && Math.hypot(e.clientX - touchStartX, e.clientY - touchStartY) > 25) {
                        isScrolling = true;
                        clearTimeout(pressTimer);
                        pressTimer = null;
                    }
                }, { capture: true, passive: true });

                document.addEventListener('mouseup', function() {
                    if (pressTimer) { clearTimeout(pressTimer); pressTimer = null; }
                }, { capture: true, passive: true });
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private fun flashInsertedConfirmation() {
        val origTitle = tvBrowserTitle.text.toString()
        tvBrowserTitle.text = "✓ High-Res Image Inserted"
        tvBrowserTitle.setTextColor(Color.parseColor("#10B981"))
        postDelayed({
            tvBrowserTitle.text = origTitle
            tvBrowserTitle.setTextColor(Color.WHITE)
        }, 1500)
    }

    /**
     * Auto-inserts clicked image directly into canvas with optional fallback
     */
    private fun handleImageClicked(imageUrl: String, fallbackUrl: String? = null) {
        val currentWebUrl = webView.url
        scope.launch {
            var bmp = ImageSearchService.downloadBitmap(imageUrl, referer = currentWebUrl)
                ?: ImageSearchService.downloadBitmap(imageUrl, referer = null)
            if (bmp == null && !fallbackUrl.isNullOrEmpty() && fallbackUrl != imageUrl) {
                bmp = ImageSearchService.downloadBitmap(fallbackUrl, referer = currentWebUrl)
                    ?: ImageSearchService.downloadBitmap(fallbackUrl, referer = null)
            }
            if (bmp != null) {
                onCaptureImage?.invoke(bmp)
                flashInsertedConfirmation()
            } else {
                post {
                }
            }
        }
    }

    // Active dialog tracker for minimal insert option
    private var activePromptDialog: Dialog? = null

    /**
     * Minimal design dialog for click-and-hold (long-press) image insert option
     */
    private fun showInsertImagePrompt(imageUrl: String, fallbackUrl: String? = null) {
        if (activePromptDialog?.isShowing == true) return

        val dialog = Dialog(context)
        activePromptDialog = dialog
        dialog.setOnDismissListener { activePromptDialog = null }
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val dm = resources.displayMetrics
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val p = (14 * dm.density).toInt()
            setPadding(p, p, p, p)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = 14f * dm.density
                setStroke((1 * dm.density).toInt(), Color.parseColor("#334155"))
            }
        }

        val title = TextView(context).apply {
            text = "Insert Image?"
            textSize = 14f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }

        val desc = TextView(context).apply {
            text = "Add this image to your whiteboard."
            textSize = 11.5f
            setTextColor(Color.parseColor("#94A3B8"))
            val m = (6 * dm.density).toInt()
            setPadding(0, m, 0, (12 * dm.density).toInt())
        }

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }

        val btnCancel = TextView(context).apply {
            text = "Cancel"
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            val hp = (12 * dm.density).toInt()
            val vp = (7 * dm.density).toInt()
            setPadding(hp, vp, hp, vp)
            setOnClickListener { dialog.dismiss() }
        }

        val btnInsert = TextView(context).apply {
            text = "Insert"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            val hp = (14 * dm.density).toInt()
            val vp = (7 * dm.density).toInt()
            setPadding(hp, vp, hp, vp)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#0284C7"))
                cornerRadius = 8f * dm.density
            }
            setOnClickListener {
                dialog.dismiss()
                handleImageClicked(imageUrl, fallbackUrl)
            }
        }

        btnRow.addView(btnCancel)
        btnRow.addView(btnInsert)

        card.addView(title)
        card.addView(desc)
        card.addView(btnRow)

        dialog.setContentView(card)
        dialog.window?.let { win ->
            win.setDimAmount(0.25f)
            val loc = IntArray(2)
            getLocationOnScreen(loc)
            val cardWidth = (220 * dm.density).toInt()
            val cardHeight = (120 * dm.density).toInt()
            val lp = win.attributes
            lp.gravity = Gravity.TOP or Gravity.START
            lp.x = loc[0] + ((width - cardWidth) / 2).coerceAtLeast(8)
            lp.y = loc[1] + ((height - cardHeight) / 2).coerceAtLeast(8)
            lp.width = cardWidth
            win.attributes = lp
        }
        com.techno.whiteboard.ui.UiScaleHelper.applyDialogRootZoom(dialog)
        dialog.show()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupListeners() {
        // 1. Move Window via Header Touch Dragging with Safe Bounds Clamping
        headerLayout.setOnTouchListener { _, event ->
            if (isMaximized) return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dragStartX = x - event.rawX
                    dragStartY = y - event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val curW = (if (windowWidth > 0) windowWidth else width).toFloat()
                    val curH = (if (windowHeight > 0) windowHeight else height).toFloat()
                    val bounds = FloatingWindowBoundsHelper.computeSafeBounds(
                        this, curW, curH, restrictToZoneIndex = resolveZoneIndexForBounds()
                    )
                    x = (event.rawX + dragStartX).coerceIn(bounds.minX, bounds.maxX)
                    y = (event.rawY + dragStartY).coerceIn(bounds.minY, bounds.maxY)
                    true
                }
                else -> false
            }
        }

        btnToggleResize.setOnClickListener {
            toggleResizeMode()
        }

        btnToggleMaximize.setOnClickListener {
            toggleMaximize()
        }

        // 2. Adjust Window Size via Bottom-Right Resize Handle
        flResizeHandle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    resizeTouchStartX = event.rawX
                    resizeTouchStartY = event.rawY
                    resizeInitialW = if (windowWidth > 0) windowWidth else width
                    resizeInitialH = if (windowHeight > 0) windowHeight else height
                    parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaX = event.rawX - resizeTouchStartX
                    val deltaY = event.rawY - resizeTouchStartY
                    val dm = resources.displayMetrics
                    val zoneCapW = getZoneInnerMaxWidthPx(dm.widthPixels)
                    val minW = minOf((280 * dm.density).toInt(), (zoneCapW * 0.75f).toInt().coerceAtLeast((140 * dm.density).toInt()))
                    val minH = (200 * dm.density).toInt()

                    val curW = (if (windowWidth > 0) windowWidth else width).toFloat()
                    val curH = (if (windowHeight > 0) windowHeight else height).toFloat()
                    val bounds = FloatingWindowBoundsHelper.computeSafeBounds(
                        this, curW, curH, restrictToZoneIndex = resolveZoneIndexForBounds()
                    )

                    val maxW = (bounds.maxX + curW - x).toInt().coerceIn(minW, zoneCapW)
                    val maxH = (bounds.maxY + curH - y).toInt().coerceAtLeast(minH)

                    windowWidth = (resizeInitialW + deltaX.toInt()).coerceIn(minW, maxW)
                    windowHeight = (resizeInitialH + deltaY.toInt()).coerceIn(minH, maxH)
                    requestLayout()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> false
            }
        }

        // Adjust Window Height via Bottom-Center Resize Handle
        flResizeHandleBottomCenter.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    resizeTouchStartY = event.rawY
                    resizeInitialH = if (windowHeight > 0) windowHeight else height
                    parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaY = event.rawY - resizeTouchStartY
                    val dm = resources.displayMetrics
                    val minH = (200 * dm.density).toInt()
                    val curW = (if (windowWidth > 0) windowWidth else width).toFloat()
                    val curH = (if (windowHeight > 0) windowHeight else height).toFloat()
                    val bounds = FloatingWindowBoundsHelper.computeSafeBounds(
                        this, curW, curH, restrictToZoneIndex = resolveZoneIndexForBounds()
                    )
                    val maxH = (bounds.maxY + curH - y).toInt().coerceAtLeast(minH)

                    windowHeight = (resizeInitialH + deltaY.toInt()).coerceIn(minH, maxH)
                    requestLayout()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> false
            }
        }

        // Adjust Window Width via Middle-Right Resize Handle
        flResizeHandleMiddleRight.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    resizeTouchStartX = event.rawX
                    resizeInitialW = if (windowWidth > 0) windowWidth else width
                    parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaX = event.rawX - resizeTouchStartX
                    val dm = resources.displayMetrics
                    val zoneCapW = getZoneInnerMaxWidthPx(dm.widthPixels)
                    val minW = minOf((280 * dm.density).toInt(), (zoneCapW * 0.75f).toInt().coerceAtLeast((140 * dm.density).toInt()))
                    val curW = (if (windowWidth > 0) windowWidth else width).toFloat()
                    val curH = (if (windowHeight > 0) windowHeight else height).toFloat()
                    val bounds = FloatingWindowBoundsHelper.computeSafeBounds(
                        this, curW, curH, restrictToZoneIndex = resolveZoneIndexForBounds()
                    )
                    val maxW = (bounds.maxX + curW - x).toInt().coerceIn(minW, zoneCapW)

                    windowWidth = (resizeInitialW + deltaX.toInt()).coerceIn(minW, maxW)
                    requestLayout()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> false
            }
        }

        // Adjust Window Width via Middle-Left Resize Handle
        var midLeftInitialX = 0f
        flResizeHandleMiddleLeft.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    resizeTouchStartX = event.rawX
                    resizeInitialW = if (windowWidth > 0) windowWidth else width
                    midLeftInitialX = x
                    parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaX = event.rawX - resizeTouchStartX
                    val dm = resources.displayMetrics
                    val zoneCapW = getZoneInnerMaxWidthPx(dm.widthPixels)
                    val minW = minOf((280 * dm.density).toInt(), (zoneCapW * 0.75f).toInt().coerceAtLeast((140 * dm.density).toInt()))
                    val curW = (if (windowWidth > 0) windowWidth else width).toFloat()
                    val curH = (if (windowHeight > 0) windowHeight else height).toFloat()
                    val bounds = FloatingWindowBoundsHelper.computeSafeBounds(
                        this, curW, curH, restrictToZoneIndex = resolveZoneIndexForBounds()
                    )

                    val maxProposedW = minOf(zoneCapW, (midLeftInitialX + resizeInitialW - bounds.minX).toInt()).coerceAtLeast(minW)
                    val proposedW = (resizeInitialW - deltaX.toInt()).coerceIn(minW, maxProposedW)
                    val newX = (midLeftInitialX + (resizeInitialW - proposedW)).coerceIn(bounds.minX, bounds.maxX)

                    windowWidth = proposedW
                    x = newX
                    requestLayout()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> false
            }
        }

        btnBack.setOnClickListener {
            if (webView.canGoBack()) {
                webView.goBack()
            } else {
                loadUrlOrSearch("https://images.google.com")
            }
        }

        btnRefresh.setOnClickListener {
            webView.reload()
        }

        btnZoomOut.setOnClickListener {
            applyContentZoom(contentZoomPercent - 10, fromUser = true)
        }

        btnZoomIn.setOnClickListener {
            applyContentZoom(contentZoomPercent + 10, fromUser = true)
        }

        tvZoomLevel.setOnClickListener {
            showCustomScaleDialog()
        }

        btnGo.setOnClickListener {
            val input = etUrl.text.toString().trim()
            if (input.isNotEmpty()) {
                loadUrlOrSearch(input)
            }
        }

        btnInsertHighRes.setOnClickListener {
            val url = detectedHighResUrl ?: return@setOnClickListener
            handleImageClicked(url, detectedHighResFallbackUrl)
        }

        btnHeaderDesktopMode.setOnClickListener {
            setDesktopMode(!isDesktopMode, reload = true)
        }

        btnBrowserOverflow.setOnClickListener { anchor ->
            showOverflowPopover(anchor)
        }

        chipQuickImages.setOnClickListener { loadUrlOrSearch("https://images.google.com") }
        chipQuickYoutube.setOnClickListener { loadUrlOrSearch("https://m.youtube.com") }
        chipQuickWiki.setOnClickListener { loadUrlOrSearch("https://en.wikipedia.org") }
        chipQuickColor.setOnClickListener { loadUrlOrSearch("https://coloritbynumbers.com/online") }

        ivBrowserCornerGrip.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    resizeTouchStartX = event.rawX
                    resizeTouchStartY = event.rawY
                    resizeInitialW = if (windowWidth > 0) windowWidth else width
                    resizeInitialH = if (windowHeight > 0) windowHeight else height
                    parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - resizeTouchStartX
                    val dy = event.rawY - resizeTouchStartY
                    val dm = resources.displayMetrics
                    val zoneCapW = getZoneInnerMaxWidthPx(dm.widthPixels)
                    val minW = minOf((220 * dm.density).toInt(), zoneCapW)
                    val minH = (180 * dm.density).toInt()
                    val curW = (if (windowWidth > 0) windowWidth else width).toFloat()
                    val curH = (if (windowHeight > 0) windowHeight else height).toFloat()
                    val bounds = FloatingWindowBoundsHelper.computeSafeBounds(
                        this, curW, curH, restrictToZoneIndex = resolveZoneIndexForBounds()
                    )
                    val maxW = (bounds.maxX + curW - x).toInt().coerceIn(minW, zoneCapW)
                    val maxH = (bounds.maxY + curH - y).toInt().coerceAtLeast(minH)
                    windowWidth = (resizeInitialW + dx.toInt()).coerceIn(minW, maxW)
                    windowHeight = (resizeInitialH + dy.toInt()).coerceIn(minH, maxH)
                    requestLayout()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> false
            }
        }

        etUrl.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_GO ||
                actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                val input = etUrl.text.toString().trim()
                if (input.isNotEmpty()) {
                    loadUrlOrSearch(input)
                }
                true
            } else false
        }

        // Incognito Mode Toggle
        btnBrowserIncognito.setOnClickListener {
            toggleIncognito()
        }

        btnClose.setOnClickListener {
            exitCropMode()
            if (isIncognito) {
                clearIncognitoData()
            }
            if (onCloseListener != null) {
                onCloseListener?.invoke()
            } else {
                visibility = GONE
            }
        }

        // Screenshot: Auto-Insert page to canvas
        btnHeaderCapture.setOnClickListener {
            captureViewWithPixelCopy(null)
        }

        // Enter Crop / Snip Tool
        btnHeaderCrop.setOnClickListener {
            enterCropMode()
        }

        // Snip area selected: Auto-Insert crop to canvas directly!
        snipOverlay.onSnipAreaSelected = { rect ->
            exitCropMode()
            captureViewWithPixelCopy(rect)
        }

        // Cancel Crop
        btnHeaderCancelCrop.setOnClickListener {
            exitCropMode()
        }
    }

    private fun toggleIncognito() {
        isIncognito = !isIncognito
        updateIncognitoState()
    }

    private fun updateIncognitoState() {
        val settings = webView.settings
        val cookieManager = CookieManager.getInstance()
        val zoneStr = if (targetZoneLabel.isNotEmpty()) " — $targetZoneLabel" else ""

        if (isIncognito) {
            btnBrowserIncognito.setColorFilter(Color.parseColor("#A78BFA")) // Purple tint
            ivBrowserIcon.setImageResource(R.drawable.ic_incognito)
            ivBrowserIcon.setColorFilter(Color.parseColor("#A78BFA"))
            tvBrowserTitle.text = "Private Browser"

            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            clearIncognitoData()
            cookieManager.setAcceptCookie(false)
        } else {
            btnBrowserIncognito.setColorFilter(Color.parseColor("#64748B")) // Dim slate
            ivBrowserIcon.setImageResource(R.drawable.ic_browser)
            ivBrowserIcon.setColorFilter(Color.parseColor("#38BDF8"))
            tvBrowserTitle.text = "Browser"

            settings.cacheMode = WebSettings.LOAD_DEFAULT
            cookieManager.setAcceptCookie(true)
        }
    }

    private fun clearIncognitoData() {
        try {
            webView.clearCache(true)
            webView.clearHistory()
            webView.clearFormData()
            WebStorage.getInstance().deleteAllData()
            CookieManager.getInstance().removeAllCookies(null)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun showCustomScaleDialog() {
        val dialog = android.app.Dialog(context)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_number_input)
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        dialog.setCanceledOnTouchOutside(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.tvNumberDialogTitle)
        val tvSubtitle = dialog.findViewById<TextView>(R.id.tvNumberDialogSubtitle)
        val etInput = dialog.findViewById<EditText>(R.id.etNumberDialogInput)
        val btnCancel = dialog.findViewById<TextView>(R.id.btnNumberDialogCancel)
        val btnConfirm = dialog.findViewById<TextView>(R.id.btnNumberDialogConfirm)

        tvTitle.text = "Browser Scale"
        tvSubtitle.text = "Enter scale percentage (25% - 200%)"
        etInput.hint = "25 - 200"
        etInput.setText(contentZoomPercent.toString())
        etInput.setSelection(etInput.text.length)
        btnConfirm.text = "Apply"

        fun submit() {
            val parsed = com.techno.whiteboard.ui.UiScaleHelper.parseScalePercentageInput(
                etInput.text.toString(), 25, 200
            )
            if (parsed != null) {
                dialog.dismiss()
                applyContentZoom(parsed, fromUser = true)
            } else {
                etInput.error = "25-200"
            }
        }

        btnCancel.setOnClickListener { dialog.dismiss() }
        btnConfirm.setOnClickListener { submit() }
        etInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                submit()
                true
            } else false
        }

        dialog.show()
        com.techno.whiteboard.ui.UiScaleHelper.applyDialogRootZoom(dialog)
        etInput.requestFocus()
    }

    private fun applyContentZoom(newZoom: Int, fromUser: Boolean = true, forceReflow: Boolean = false) {
        if (fromUser) {
            isUserManualZoom = true
        }
        contentZoomPercent = newZoom.coerceIn(25, 250)
        tvZoomLevel.text = "$contentZoomPercent%"
        webView.setInitialScale(contentZoomPercent)
        val scale = contentZoomPercent / 100.0
        val viewportContent = if (isDesktopMode) {
            "width=1280, initial-scale=$scale, maximum-scale=5.0"
        } else {
            "width=device-width, initial-scale=$scale, maximum-scale=5.0"
        }
        val reflowStep = if (forceReflow) {
            "document.body.style.zoom = ''; void document.body.offsetHeight;"
        } else ""
        val js = """
            (function() {
                var z = $scale;
                try {
                    if (document.body) {
                        $reflowStep
                        document.body.style.zoom = z;
                    }
                    var meta = document.querySelector('meta[name="viewport"]');
                    if (meta) {
                        meta.setAttribute('content', '$viewportContent');
                    }
                } catch (e) {}
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    fun setDefaultScale(scale: Int) {
        if (!isUserManualZoom) {
            applyContentZoom(scale, fromUser = false)
        }
    }

    fun isDesktopModeEnabled(): Boolean = isDesktopMode

    private fun showOverflowPopover(anchor: View) {
        val density = resources.displayMetrics.density
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_side_popover_panel)
            val p = (8 * density).toInt()
            setPadding(p, p, p, p)
        }
        val popup = android.widget.PopupWindow(
            panel,
            (204 * density).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 28f * density
        }

        // Inline Zoom Control Row
        val zoomRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_side_popover_row)
            setPadding((8 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (34 * density).toInt()
            ).apply { bottomMargin = (4 * density).toInt() }
        }
        val zoomLabel = TextView(context).apply {
            text = "Scale"
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvZoom = TextView(context).apply {
            text = "$contentZoomPercent%"
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minWidth = (42 * density).toInt()
            isClickable = true
            isFocusable = true
            setOnClickListener {
                popup.dismiss()
                showCustomScaleDialog()
            }
        }
        val btnOut = ImageButton(context).apply {
            setImageResource(R.drawable.ic_minus)
            setColorFilter(Color.parseColor("#CBD5E1"))
            setBackgroundResource(R.drawable.bg_sidebar_icon_btn)
            setPadding((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
            layoutParams = LinearLayout.LayoutParams((26 * density).toInt(), (26 * density).toInt())
            setOnClickListener {
                applyContentZoom(contentZoomPercent - 10, fromUser = true)
                tvZoom.text = "$contentZoomPercent%"
            }
        }
        val btnIn = ImageButton(context).apply {
            setImageResource(R.drawable.ic_plus)
            setColorFilter(Color.parseColor("#CBD5E1"))
            setBackgroundResource(R.drawable.bg_sidebar_icon_btn)
            setPadding((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
            layoutParams = LinearLayout.LayoutParams((26 * density).toInt(), (26 * density).toInt())
            setOnClickListener {
                applyContentZoom(contentZoomPercent + 10, fromUser = true)
                tvZoom.text = "$contentZoomPercent%"
            }
        }
        zoomRow.addView(zoomLabel)
        zoomRow.addView(btnOut)
        zoomRow.addView(tvZoom)
        zoomRow.addView(btnIn)
        panel.addView(zoomRow)

        val inflater = LayoutInflater.from(context)
        fun addRow(title: String, iconRes: Int, isActive: Boolean, onClick: () -> Unit) {
            val row = inflater.inflate(R.layout.item_side_popover_row, panel, false)
            val iconBox = row.findViewById<View>(R.id.flSidePopoverIconBox)
            val ivIcon = row.findViewById<ImageView>(R.id.ivSidePopoverIcon)
            val tvTitle = row.findViewById<TextView>(R.id.tvSidePopoverTitle)
            val ivCheck = row.findViewById<ImageView>(R.id.ivSidePopoverCheck)
            row.setBackgroundResource(if (isActive) R.drawable.bg_side_popover_row_active else R.drawable.bg_side_popover_row)
            iconBox.background = android.graphics.drawable.GradientDrawable().apply {
                setColor(if (isActive) Color.parseColor("#2E38BDF8") else Color.parseColor("#1AFFFFFF"))
                cornerRadius = 7f * density
            }
            ivIcon.setImageResource(iconRes)
            ivIcon.setColorFilter(if (isActive) Color.parseColor("#38BDF8") else Color.parseColor("#CBD5E1"))
            tvTitle.text = title
            tvTitle.setTextColor(if (isActive) Color.WHITE else Color.parseColor("#E2E8F0"))
            ivCheck.visibility = if (isActive) View.VISIBLE else View.GONE
            row.setOnClickListener {
                popup.dismiss()
                onClick()
            }
            panel.addView(row)
        }

        addRow("Desktop Mode", R.drawable.ic_desktop_mode, isDesktopMode) {
            setDesktopMode(!isDesktopMode, reload = true)
        }
        addRow("Incognito Mode", R.drawable.ic_incognito, isIncognito) {
            toggleIncognito()
        }
        addRow("Resize Handles", R.drawable.ic_corner_resize, isResizeModeActive) {
            toggleResizeMode()
        }
        addRow(if (isMaximized) "Restore Window" else "Maximize", if (isMaximized) R.drawable.ic_restore else R.drawable.ic_maximize, isMaximized) {
            toggleMaximize()
        }

        val xOff = (anchor.width - (204 * density).toInt()).coerceAtMost(0)
        popup.showAsDropDown(anchor, xOff, (6 * density).toInt())
    }

    fun setDesktopMode(enabled: Boolean, reload: Boolean = true) {
        isDesktopMode = enabled
        applyDesktopModeSettings(enabled)
        webView.setInitialScale(contentZoomPercent)
        if (reload) {
            webView.reload()
        } else {
            applyContentZoom(contentZoomPercent, fromUser = false, forceReflow = true)
        }
    }

    private fun applyDesktopModeSettings(enabled: Boolean) {
        val settings = webView.settings
        if (enabled) {
            settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = false
            btnHeaderDesktopMode.setColorFilter(Color.parseColor("#38BDF8"))
        } else {
            settings.userAgentString = defaultUserAgent ?: WebSettings.getDefaultUserAgent(context)
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            btnHeaderDesktopMode.setColorFilter(Color.parseColor("#94A3B8"))
        }
    }

    private fun adaptContentZoomToWindow(widthPx: Int) {
        // User requested: "resize button only resize the floating windows height and width"
        // Do not alter in-browser zoom when resizing window.
    }

    private fun setupTooltips() {
        TooltipHelper.setupTooltip(btnBack, "Back", "Navigate back to previous page or search results.")
        TooltipHelper.setupTooltip(btnRefresh, "Refresh", "Reload the current webpage.")
        TooltipHelper.setupTooltip(btnZoomOut, "Zoom Out", "Decrease in-browser content size.")
        TooltipHelper.setupTooltip(btnZoomIn, "Zoom In", "Increase in-browser content size.")
        TooltipHelper.setupTooltip(tvZoomLevel, "Custom Scale", "Tap to enter a custom browser content scale (25%–200%).")
        TooltipHelper.setupTooltip(btnBrowserIncognito, "Incognito Mode", "Toggle private browsing. When enabled, no history, cache, or cookies are stored.")
        TooltipHelper.setupTooltip(btnHeaderCapture, "Screenshot", "Auto-insert visible webpage directly onto whiteboard canvas.")
        TooltipHelper.setupTooltip(btnHeaderCrop, "Crop Image", "Drag a box over any chart, picture, or formula to auto-insert crop onto canvas.")
        TooltipHelper.setupTooltip(btnToggleResize, "Adjust Size", "Toggle 8-point resize handles to adjust window dimensions.")
        TooltipHelper.setupTooltip(btnToggleMaximize, "Maximize / Restore", "Maximize browser to fill canvas area, or restore to floating window.")
        TooltipHelper.setupTooltip(btnClose, "Close Browser", "Close this browser window.")
        TooltipHelper.setupTooltip(btnGo, "Search / Go", "Navigate to entered URL or search Google.")
    }

    private fun enterCropMode() {
        snipOverlay.isSnipActive = true
        btnHeaderCapture.visibility = GONE
        btnHeaderCrop.visibility = GONE
        btnHeaderCancelCrop.visibility = VISIBLE
    }

    private fun exitCropMode() {
        snipOverlay.isSnipActive = false
        btnHeaderCapture.visibility = VISIBLE
        btnHeaderCrop.visibility = VISIBLE
        btnHeaderCancelCrop.visibility = GONE
    }

    fun setTargetZone(label: String, zoneIndex: Int = -1) {
        targetZoneLabel = label
        targetZoneIndex = if (zoneIndex >= 0) {
            zoneIndex
        } else {
            label.removePrefix("Zone ").trim().toIntOrNull()?.minus(1) ?: -1
        }
        tvBrowserTitle.text = if (isIncognito) "Private Browser" else "Browser"
    }

    fun setCustomDimensions(w: Int, h: Int) {
        windowWidth = w
        windowHeight = h
        layoutParams?.let {
            it.width = w
            it.height = h
            layoutParams = it
        }
        requestLayout()
    }

    private fun hideKeyboard() {
        val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
        imm?.hideSoftInputFromWindow(etUrl.windowToken, 0)
        etUrl.clearFocus()
    }

    fun loadUrlOrSearch(queryOrUrl: String) {
        val input = queryOrUrl.trim()
        if (input.isEmpty()) return
        hideKeyboard()

        val url = when {
            input.startsWith("http://", ignoreCase = true) || input.startsWith("https://", ignoreCase = true) -> {
                input
            }
            isWebUrl(input) -> {
                "https://$input"
            }
            else -> {
                "https://www.google.com/search?q=${URLEncoder.encode(input, "UTF-8")}"
            }
        }
        webView.loadUrl(url)
    }

    private fun isWebUrl(text: String): Boolean {
        if (text.contains(" ")) return false
        val webPattern = Regex("^(https?://)?([a-zA-Z0-9]([a-zA-Z0-9-]*[a-zA-Z0-9])?\\.)+[a-zA-Z]{2,}(:\\d+)?(/.*)?\$")
        return webPattern.matches(text) || android.util.Patterns.WEB_URL.matcher(text).matches()
    }

    /**
     * Uses Android Hardware PixelCopy to capture true GPU-rendered WebView pixels.
     * Supports optional crop rect.
     */
    private fun captureViewWithPixelCopy(cropRect: RectF?) {
        if (webView.width <= 0 || webView.height <= 0) return

        val activity = context as? Activity
        if (activity == null) {
            fallbackCapture(cropRect)
            return
        }

        // Temporarily hide snip overlay and selection overlay so they don't appear in captured image
        val wasSelectionVisible = flSelectionOverlay.visibility == View.VISIBLE
        snipOverlay.visibility = View.INVISIBLE
        flSelectionOverlay.visibility = View.INVISIBLE

        val location = IntArray(2)
        webView.getLocationInWindow(location)
        val srcRect = Rect(
            location[0],
            location[1],
            location[0] + webView.width,
            location[1] + webView.height
        )

        val fullBitmap = Bitmap.createBitmap(webView.width, webView.height, Bitmap.Config.ARGB_8888)

        PixelCopy.request(
            activity.window,
            srcRect,
            fullBitmap,
            { copyResult ->
                if (wasSelectionVisible) flSelectionOverlay.visibility = View.VISIBLE
                if (copyResult == PixelCopy.SUCCESS) {
                    if (cropRect != null) {
                        val left = cropRect.left.toInt().coerceIn(0, fullBitmap.width - 1)
                        val top = cropRect.top.toInt().coerceIn(0, fullBitmap.height - 1)
                        val width = cropRect.width().toInt().coerceIn(1, fullBitmap.width - left)
                        val height = cropRect.height().toInt().coerceIn(1, fullBitmap.height - top)
                        val cropped = Bitmap.createBitmap(fullBitmap, left, top, width, height)
                        onCaptureImage?.invoke(cropped)
                    } else {
                        onCaptureImage?.invoke(fullBitmap)
                    }
                } else {
                    fallbackCapture(cropRect)
                }
            },
            Handler(Looper.getMainLooper())
        )
    }

    private fun fallbackCapture(cropRect: RectF?) {
        val bmp = Bitmap.createBitmap(webView.width, webView.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        webView.draw(canvas)
        if (cropRect != null) {
            val left = cropRect.left.toInt().coerceIn(0, bmp.width - 1)
            val top = cropRect.top.toInt().coerceIn(0, bmp.height - 1)
            val width = cropRect.width().toInt().coerceIn(1, bmp.width - left)
            val height = cropRect.height().toInt().coerceIn(1, bmp.height - top)
            val cropped = Bitmap.createBitmap(bmp, left, top, width, height)
            onCaptureImage?.invoke(cropped)
        } else {
            onCaptureImage?.invoke(bmp)
        }
    }
}
