package com.techno.whiteboard.elements

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import androidx.cardview.widget.CardView
import com.techno.whiteboard.R

class Floating3DModelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val fl3DModelContainer: FrameLayout
    private val wv3DModelCanvas: WebView
    private val pb3DModelLoading: ProgressBar
    private val card3DDragHandle: CardView
    private val card3DCloseHandle: CardView
    private val iv3DResizeHandle: ImageView

    var onCloseListener: (() -> Unit)? = null

    private var dX = 0f
    private var dY = 0f

    private var initialWidth = 0
    private var initialHeight = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f

    init {
        LayoutInflater.from(context).inflate(R.layout.view_floating_3d_model, this, true)

        fl3DModelContainer = findViewById(R.id.fl3DModelContainer)
        wv3DModelCanvas = findViewById(R.id.wv3DModelCanvas)
        pb3DModelLoading = findViewById(R.id.pb3DModelLoading)
        card3DDragHandle = findViewById(R.id.card3DDragHandle)
        card3DCloseHandle = findViewById(R.id.card3DCloseHandle)
        iv3DResizeHandle = findViewById(R.id.iv3DResizeHandle)

        setupWebView()
        setupDragHandle()
        setupResizeHandle()
        setupCloseHandle()
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun setupWebView() {
        wv3DModelCanvas.setBackgroundColor(Color.TRANSPARENT)

        val settings = wv3DModelCanvas.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true
        settings.allowContentAccess = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.userAgentString = "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
        settings.cacheMode = WebSettings.LOAD_DEFAULT

        wv3DModelCanvas.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
            false
        }

        wv3DModelCanvas.webChromeClient = WebChromeClient()
        wv3DModelCanvas.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                view?.evaluateJavascript("""
                    (function() {
                        const style = document.createElement('style');
                        style.innerHTML = `
                            .watermark, .general-controls, .navigation-bar, .user, .title, .help-modal, header, nav, .drawer, .menu, [class*="drawer"], [class*="navigation"], [class*="watermark"] { display: none !important; }
                            html, body { background: transparent !important; margin: 0 !important; padding: 0 !important; overflow: hidden !important; touch-action: none !important; }
                            canvas { touch-action: none !important; }
                        `;
                        document.head.appendChild(style);

                        const canvas = document.querySelector('canvas') || document.querySelector('.webgl');
                        if (canvas && !window._orbitBridgeInstalled) {
                            window._orbitBridgeInstalled = true;
                            let isDown = false;
                            canvas.addEventListener('touchstart', function(e) {
                                if (e.touches.length === 1) {
                                    isDown = true;
                                    const t = e.touches[0];
                                    canvas.dispatchEvent(new MouseEvent('mousedown', {
                                        clientX: t.clientX, clientY: t.clientY,
                                        screenX: t.screenX, screenY: t.screenY,
                                        button: 0, buttons: 1, bubbles: true, cancelable: true, view: window
                                    }));
                                }
                            }, { passive: false });
                            window.addEventListener('touchmove', function(e) {
                                if (isDown && e.touches.length === 1) {
                                    const t = e.touches[0];
                                    canvas.dispatchEvent(new MouseEvent('mousemove', {
                                        clientX: t.clientX, clientY: t.clientY,
                                        screenX: t.screenX, screenY: t.screenY,
                                        button: 0, buttons: 1, bubbles: true, cancelable: true, view: window
                                    }));
                                }
                            }, { passive: false });
                            window.addEventListener('touchend', function(e) {
                                if (isDown) {
                                    isDown = false;
                                    canvas.dispatchEvent(new MouseEvent('mouseup', {
                                        button: 0, buttons: 0, bubbles: true, cancelable: true, view: window
                                    }));
                                }
                            }, { passive: false });
                        }
                    })();
                """.trimIndent(), null)
                postDelayed({
                    pb3DModelLoading.visibility = View.GONE
                }, 1500)
            }
        }
    }

    fun loadSketchfabModel(uid: String) {
        pb3DModelLoading.visibility = View.VISIBLE
        val embedUrl = "https://sketchfab.com/models/$uid/embed?autostart=1&transparent=1&ui_controls=0&ui_infos=0&ui_watermark=0&ui_hint=0&scrollwheel=1&ui_theme=dark"
        wv3DModelCanvas.loadUrl(embedUrl)
    }

    fun loadLocal3DModel(modelId: String) {
        pb3DModelLoading.visibility = View.VISIBLE
        wv3DModelCanvas.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                wv3DModelCanvas.evaluateJavascript("loadModel('$modelId');", null)
                pb3DModelLoading.visibility = View.GONE
            }
        }
        wv3DModelCanvas.loadUrl("file:///android_asset/3d_viewer/viewer.html")
    }

    fun loadCustomGLB(base64Data: String) {
        pb3DModelLoading.visibility = View.VISIBLE
        wv3DModelCanvas.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                wv3DModelCanvas.evaluateJavascript("loadGLBBase64('$base64Data');", null)
                pb3DModelLoading.visibility = View.GONE
            }
        }
        wv3DModelCanvas.loadUrl("file:///android_asset/3d_viewer/viewer.html")
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupDragHandle() {
        card3DDragHandle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dX = translationX - event.rawX
                    dY = translationY - event.rawY
                    parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    translationX = event.rawX + dX
                    translationY = event.rawY + dY
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupResizeHandle() {
        iv3DResizeHandle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialWidth = fl3DModelContainer.width
                    initialHeight = fl3DModelContainer.height
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaX = (event.rawX - initialTouchX).toInt()
                    val deltaY = (event.rawY - initialTouchY).toInt()
                    val newWidth = (initialWidth + deltaX).coerceIn(240, 1600)
                    val newHeight = (initialHeight + deltaY).coerceIn(240, 1200)

                    val lp = fl3DModelContainer.layoutParams
                    lp.width = newWidth
                    lp.height = newHeight
                    fl3DModelContainer.layoutParams = lp
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> false
            }
        }
    }

    private fun setupCloseHandle() {
        card3DCloseHandle.setOnClickListener {
            destroy()
            onCloseListener?.invoke()
        }
    }

    fun destroy() {
        wv3DModelCanvas.stopLoading()
        wv3DModelCanvas.loadUrl("about:blank")
        wv3DModelCanvas.destroy()
    }
}
