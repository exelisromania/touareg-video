package ro.touareg.video

import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import kotlin.math.abs

/** Cele două feluri de YouTube pe care le arătăm în mașină. */
enum class YouTubeMode(val home: String, val tv: Boolean) {
    /** Site-ul de mobil: îl folosești cu degetul, direct pe ecranul mașinii. */
    MOBILE("https://m.youtube.com/", false),

    /** Interfața de televizor: dai „cast” din aplicația YouTube de pe telefon. */
    TV("https://www.youtube.com/tv", true),
}

/**
 * Ecranul mașinii ca o fereastră a noastră. Suprafața primită de la Android
 * Auto stă în spatele unui VirtualDisplay privat; pe el un Presentation
 * arată un WebView cu YouTube. Atingerile de pe ecranul mașinii devin
 * MotionEvent-uri trimise în WebView.
 *
 * Peste video stă un ecran negru cât timp mașina nu e oprită (vezi [ParkingGuard]).
 *
 * Tehnica (VirtualDisplay + Presentation pe suprafața de navigație) e cea din
 * AA Suite (https://github.com/iAlias/AASuite), licență MIT. Doar pe firul principal.
 */
object CarDisplay {

    private const val TAG = "CarDisplay"
    private const val TV_WIDTH = 1280
    private const val GESTURE_IDLE_MS = 150L
    private const val EDGE = 24f
    private const val KEY_STEP = 60f

    private val handler = Handler(Looper.getMainLooper())
    private var carContext: CarContext? = null
    private lateinit var app: Context

    private var display: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var displaySize: Triple<Int, Int, Int>? = null

    private var root: FrameLayout? = null
    private var page: FrameLayout? = null
    private var webView: WebView? = null
    private var fullscreen: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private var cover: TextView? = null

    /** Partea ecranului peste care Android Auto nu-și desenează butoanele. */
    private var visibleArea: Rect? = null

    var mode = YouTubeMode.MOBILE
        private set
    private var currentUrl = mode.home

    // Glisarea în curs (site-ul de mobil).
    private var dragging = false
    private var dragDownTime = 0L
    private var fingerX = 0f
    private var fingerY = 0f
    private val liftFinger = Runnable { endDrag() }

    // Glisările adunate în săgeți (interfața TV).
    private var keyX = 0f
    private var keyY = 0f
    private val resetKeys = Runnable { keyX = 0f; keyY = 0f }

    private val callback = object : SurfaceCallback {
        override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) = show(surfaceContainer)

        override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
            // Imediat: după asta suprafața nu mai e a noastră. Pagina merge mai
            // departe fără ea (sunetul continuă) până revii.
            display?.surface = null
        }

        override fun onVisibleAreaChanged(visibleArea: Rect) {
            this@CarDisplay.visibleArea = visibleArea
            placePage()
        }

        override fun onStableAreaChanged(stableArea: Rect) = Unit

        override fun onClick(x: Float, y: Float) = tap(x, y)

        override fun onScroll(distanceX: Float, distanceY: Float) = scroll(distanceX, distanceY)
    }

    fun attach(context: CarContext) {
        carContext = context
        app = context.applicationContext
        context.getCarService(AppManager::class.java).setSurfaceCallback(callback)
        ParkingGuard.onChange = { applyGuard() }
    }

    fun detach(context: CarContext) {
        if (carContext !== context) return
        carContext = null
        ParkingGuard.onChange = null
        closeWindow()
    }

    // ---- Comenzile butoanelor din mașină ----

    fun back() {
        val web = webView ?: return
        when {
            fullscreen != null -> web.evaluateJavascript("document.exitFullscreen&&document.exitFullscreen()", null)
            mode.tv -> pressKeys(listOf(27, 461, 10009))
            web.canGoBack() -> web.goBack()
        }
    }

    fun ok() = pressKeys(listOf(13))

    fun home() = load(mode.home)

    fun reload() {
        webView?.reload()
    }

    fun search(query: String) {
        if (mode.tv) {
            mode = YouTubeMode.MOBILE
            recreatePage()
        }
        load("https://m.youtube.com/results?search_query=" + Uri.encode(query))
    }

    fun switchMode() {
        mode = if (mode.tv) YouTubeMode.MOBILE else YouTubeMode.TV
        currentUrl = mode.home
        recreatePage()
    }

    // ---- Fereastra de pe ecranul mașinii ----

    private fun show(container: SurfaceContainer) {
        val surface = container.surface ?: return
        val size = Triple(container.width, container.height, container.dpi)
        val existing = display
        if (existing != null && size == displaySize) {
            existing.surface = surface
            return
        }
        closeWindow()
        Log.i(TAG, "deschid ${size.first}x${size.second} dpi=${size.third}")
        // Rezoluția trebuie să fie exact cea a suprafeței: Android Auto o copiază pixel cu pixel.
        val virtual = app.getSystemService(DisplayManager::class.java).createVirtualDisplay(
            "ExelisAuto",
            size.first,
            size.second,
            size.third,
            surface,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or
                DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY,
        )
        val shown = Presentation(app, virtual.display)
        val context = shown.context
        val rootView = FrameLayout(context).apply { setBackgroundColor(Color.BLACK) }
        val pageView = FrameLayout(context)
        val coverView = TextView(context).apply {
            setBackgroundColor(Color.parseColor("#0E0B16"))
            setTextColor(Color.parseColor("#F4F3F8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            gravity = Gravity.CENTER
            isClickable = true // înghite atingerile cât timp e afișat
            visibility = View.GONE
        }
        rootView.addView(pageView)
        rootView.addView(
            coverView,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
        )
        shown.setContentView(rootView)
        shown.show()

        display = virtual
        presentation = shown
        displaySize = size
        root = rootView
        page = pageView
        cover = coverView
        placePage()
        openPage()
        applyGuard()
    }

    private fun closeWindow() {
        endDrag()
        closePage()
        presentation?.dismiss()
        display?.release()
        presentation = null
        display = null
        displaySize = null
        root = null
        page = null
        cover = null
    }

    /** Pagina stă în zona liberă, nu sub butoanele Android Auto. */
    private fun placePage() {
        val pageView = page ?: return
        val size = displaySize ?: return
        val area = visibleArea?.takeUnless(Rect::isEmpty) ?: Rect(0, 0, size.first, size.second)
        pageView.layoutParams = FrameLayout.LayoutParams(area.width(), area.height()).apply {
            leftMargin = area.left
            topMargin = area.top
        }
    }

    // ---- Pagina YouTube ----

    private fun openPage() {
        val pageView = page ?: return
        val web = WebView(pageView.context).apply {
            WebSetup.configure(this)
            if (mode.tv) {
                settings.userAgentString = WebSetup.TV_USER_AGENT
                // Interfața TV vrea 1280 px lățime; ecranul mașinii e mai mic, așa că micșorăm.
                val width = pageView.layoutParams?.width?.takeIf { it > 0 } ?: displaySize?.first ?: TV_WIDTH
                if (width < TV_WIDTH) setInitialScale(width * 100 / TV_WIDTH)
            } else {
                WebSetup.identifyAsChrome(this)
            }
            webViewClient = PageClient()
            webChromeClient = PlayerClient()
        }
        pageView.addView(
            web,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
        )
        webView = web
        web.loadUrl(currentUrl)
    }

    private fun closePage() {
        val web = webView ?: return
        page?.removeAllViews()
        web.destroy()
        webView = null
        fullscreen = null
        fullscreenCallback = null
    }

    private fun recreatePage() {
        if (page == null) return
        endDrag()
        closePage()
        openPage()
        applyGuard()
    }

    private fun load(url: String) {
        currentUrl = url
        webView?.loadUrl(url)
    }

    private class PageClient : WebViewClient() {
        override fun onPageFinished(view: WebView, url: String) {
            currentUrl = url
            CookieManager.getInstance().flush()
        }

        /** Linkuri „deschide în aplicație” (intent:, vnd.youtube:): un WebView nu le poate arăta. */
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
            request.url.scheme?.lowercase() !in setOf("http", "https", "about", "data", "blob")

        /** Când Android oprește procesul paginii (lipsă memorie), o redeschidem. */
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            Log.w(TAG, "procesul paginii s-a oprit, crash=${detail.didCrash()}")
            if (detail.didCrash()) currentUrl = mode.home
            handler.post { recreatePage() }
            return true
        }
    }

    private class PlayerClient : WebChromeClient() {
        /** Butonul „ecran complet” al playerului. */
        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            fullscreen = view
            fullscreenCallback = callback
            page?.addView(view)
            cover?.bringToFront()
        }

        override fun onHideCustomView() {
            page?.removeView(fullscreen)
            fullscreen = null
            fullscreenCallback?.onCustomViewHidden()
            fullscreenCallback = null
        }

        /** Doar DRM-ul pentru video protejat; nimic altceva. */
        override fun onPermissionRequest(request: PermissionRequest) {
            val drm = request.resources.filter { it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID }
            if (drm.isEmpty()) request.deny() else request.grant(drm.toTypedArray())
        }
    }

    // ---- Blocarea video-ului în mers ----

    private fun applyGuard() {
        val coverView = cover ?: return
        val state = ParkingGuard.state
        if (state == ParkingGuard.State.PARKED) {
            coverView.visibility = View.GONE
            return
        }
        endDrag()
        coverView.setText(
            if (state == ParkingGuard.State.MOVING) R.string.blocked_moving else R.string.blocked_unknown
        )
        coverView.visibility = View.VISIBLE
        coverView.bringToFront()
    }

    // ---- Atingeri și glisări de pe ecranul mașinii ----

    private fun tap(x: Float, y: Float) {
        val target = root ?: return
        endDrag()
        val down = SystemClock.uptimeMillis()
        dispatch(target, MotionEvent.ACTION_DOWN, x, y, down)
        dispatch(target, MotionEvent.ACTION_UP, x, y, down)
    }

    private fun scroll(distanceX: Float, distanceY: Float) {
        if (ParkingGuard.state != ParkingGuard.State.PARKED) return
        if (mode.tv) scrollWithKeys(distanceX, distanceY) else drag(distanceX, distanceY)
    }

    /**
     * Android Auto raportează glisarea ca multe distanțe mici. Le strângem
     * într-o singură tragere cu degetul, ca pagina să deruleze ce e sub deget.
     */
    private fun drag(distanceX: Float, distanceY: Float) {
        val target = root ?: return
        val area = visibleArea?.takeUnless(Rect::isEmpty)
            ?: Rect(0, 0, target.width, target.height)
        if (!dragging) {
            dragDownTime = SystemClock.uptimeMillis()
            fingerX = area.exactCenterX()
            fingerY = area.exactCenterY()
            dispatch(target, MotionEvent.ACTION_DOWN, fingerX, fingerY, dragDownTime)
            dragging = true
        }
        // Distanță pozitivă = degetul a urcat/a mers la stânga.
        val rawX = fingerX - distanceX
        val rawY = fingerY - distanceY
        fingerX = rawX.coerceIn(area.left + EDGE, area.right - EDGE)
        fingerY = rawY.coerceIn(area.top + EDGE, area.bottom - EDGE)
        dispatch(target, MotionEvent.ACTION_MOVE, fingerX, fingerY, dragDownTime)
        handler.removeCallbacks(liftFinger)
        if (fingerX != rawX || fingerY != rawY) endDrag() // la margine: ridicăm degetul și o luăm de la centru
        else handler.postDelayed(liftFinger, GESTURE_IDLE_MS)
    }

    private fun endDrag() {
        handler.removeCallbacks(liftFinger)
        if (!dragging) return
        dragging = false
        val target = root ?: return
        dispatch(target, MotionEvent.ACTION_UP, fingerX, fingerY, dragDownTime)
    }

    /** Interfața TV se mișcă din telecomandă: glisările devin săgeți. */
    private fun scrollWithKeys(distanceX: Float, distanceY: Float) {
        keyX += distanceX
        keyY += distanceY
        handler.removeCallbacks(resetKeys)
        handler.postDelayed(resetKeys, GESTURE_IDLE_MS * 2)
        val keys = mutableListOf<Int>()
        while (abs(keyY) >= KEY_STEP) {
            keys += if (keyY > 0) 40 else 38 // jos / sus
            keyY -= if (keyY > 0) KEY_STEP else -KEY_STEP
        }
        while (abs(keyX) >= KEY_STEP) {
            keys += if (keyX > 0) 39 else 37 // dreapta / stânga
            keyX -= if (keyX > 0) KEY_STEP else -KEY_STEP
        }
        if (keys.isNotEmpty()) pressKeys(keys)
    }

    /**
     * Apăsări de taste injectate în pagină ca evenimente JavaScript: în
     * Presentation, WebView-ul nu are focus pentru taste reale.
     */
    private fun pressKeys(codes: List<Int>) {
        val web = webView ?: return
        val js = """
            (function (codes) {
              var names = {13:'Enter',27:'Escape',37:'ArrowLeft',38:'ArrowUp',39:'ArrowRight',40:'ArrowDown'};
              var target = document.activeElement || document.body;
              codes.forEach(function (code) {
                ['keydown', 'keyup'].forEach(function (type) {
                  var e = new KeyboardEvent(type, {key: names[code] || '', bubbles: true, cancelable: true});
                  Object.defineProperty(e, 'keyCode', {get: function () { return code; }});
                  Object.defineProperty(e, 'which', {get: function () { return code; }});
                  target.dispatchEvent(e);
                });
              });
            })(${codes.joinToString(",", "[", "]")});
        """.trimIndent()
        web.evaluateJavascript(js, null)
    }

    private fun dispatch(target: View, action: Int, x: Float, y: Float, downTime: Long) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
            .apply { source = InputDevice.SOURCE_TOUCHSCREEN }
        target.dispatchTouchEvent(event)
        event.recycle()
    }
}
