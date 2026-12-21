package ro.touareg.video

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.TextView

/**
 * Ecranul din mașină, ca activitate obișnuită (modelul CarBridge): Android Auto
 * o arată pe ecranul mașinii pe Android 15+. YouTube pentru telefon, cu degetul.
 * Video-ul se acoperă cât timp mașina merge (după GPS-ul telefonului); sunetul continuă.
 */
class CarActivity : Activity() {

    private lateinit var web: WebView
    private lateinit var cover: TextView
    private lateinit var root: FrameLayout
    private var fullView: View? = null
    private var fullCallback: WebChromeClient.CustomViewCallback? = null

    private fun hideFull() {
        fullView?.let { root.removeView(it) }
        fullView = null
        fullCallback?.onCustomViewHidden()
        fullCallback = null
        window.decorView.systemUiVisibility = 0
    }
    private val handler = Handler(Looper.getMainLooper())
    private var kmh: Float? = null
    private var fixAt = 0L
    private var stillSince = 0L
    private var gpsOn = false

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!location.hasSpeed()) return
            kmh = location.speed * 3.6f
            fixAt = SystemClock.elapsedRealtime()
            evaluate()
        }
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    private val tick = object : Runnable {
        override fun run() {
            evaluate()
            handler.postDelayed(this, 1_000)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = PlayerHolder.obtain(this)
        web.webChromeClient = object : WebChromeClient() {
            // Butonul de ecran complet din YouTube.
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                hideFull()
                fullView = view
                fullCallback = callback
                root.addView(view, root.indexOfChild(cover), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            }
            override fun onHideCustomView() = hideFull()
        }
        cover = TextView(this).apply {
            setBackgroundColor(ExelisUi.BG)
            setTextColor(Color.WHITE)
            textSize = 22f
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            isClickable = true
        }
        root = FrameLayout(this).apply {
            addView(web, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(cover, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        setContentView(root)
        try {
            startForegroundService(android.content.Intent(this, PlayerHolder.PlaybackService::class.java))
        } catch (_: RuntimeException) {
        }
        showCover(getString(R.string.blocked_unknown))
    }

    override fun onResume() {
        super.onResume()
        listen()
        handler.post(tick)
    }

    override fun onStart() {
        super.onStart()
        if (web.parent !== root) {
            web = PlayerHolder.obtain(this)
            root.addView(web, 0, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
    }

    override fun onPause() {
        handler.removeCallbacks(tick)
        super.onPause()
    }

    override fun onDestroy() {
        if (gpsOn) getSystemService(LocationManager::class.java).removeUpdates(listener)
        // Android Auto a închis ecranul (de ex. în mers): sunetul merge mai departe.
        hideFull()
        if (!isChangingConfigurations) PlayerHolder.detach(this)
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            fullView != null -> hideFull()
            web.canGoBack() -> web.goBack()
            else -> super.onBackPressed()
        }
    }

    @SuppressLint("MissingPermission")
    private fun listen() {
        if (gpsOn) return
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            showCover(getString(R.string.permissions_needed))
            return
        }
        val manager = getSystemService(LocationManager::class.java)
        if (LocationManager.GPS_PROVIDER !in manager.allProviders) return
        try {
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, listener, Looper.getMainLooper())
            gpsOn = true
        } catch (_: RuntimeException) {
        }
    }

    /** Doar cu mașina oprită (sub 5 km/h, 2 secunde la rând). Fără viteză: blocat. */
    private fun evaluate() {
        val now = SystemClock.elapsedRealtime()
        val testing = ParkingGuard.testMinutesLeft(this) > 0
        val speed = kmh?.takeIf { now - fixAt < 10_000 }
        val still = speed?.let { it < 5f }
        if (still == true) { if (stillSince == 0L) stillSince = now } else stillSince = 0L
        when {
            testing || (still == true && now - stillSince >= 2_000) -> cover.visibility = View.GONE
            still == false -> showCover(getString(R.string.blocked_moving))
            still == null -> showCover(getString(R.string.blocked_unknown))
        }
    }

    private fun showCover(message: String) {
        cover.text = message
        cover.visibility = View.VISIBLE
    }
}
