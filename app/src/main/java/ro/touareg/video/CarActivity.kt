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
    private var gpsOn = false
    private var wasBlocked = true
    private var pseudoFull = false

    companion object {
        // Ultima viteză știută rămâne și când Android Auto ascunde sau recreează ecranul,
        // ca în P clipul să revină imediat, fără să mai aștepte GPS-ul.
        private var kmh: Float? = null
        private var fixAt = 0L
        private var stillSince = 0L

        /** Clipul pe tot ecranul, fără să fie nevoie de o atingere. Atingerea îl readuce la normal. */
        private const val FULL_ON = """
            (function(){
              var v=document.querySelector('video'); if(!v||v.paused) return false;
              if(!document.getElementById('exelis-full')){
                var st=document.createElement('style'); st.id='exelis-full';
                st.textContent='html.exelis-full,html.exelis-full body{background:#000!important;overflow:hidden!important}'+
                  'html.exelis-full video{position:fixed!important;left:0!important;top:0!important;width:100vw!important;height:100vh!important;'+
                  'object-fit:contain!important;z-index:2147483647!important;background:#000!important;transform:none!important}';
                document.head.appendChild(st);
                document.addEventListener('click',function(e){
                  if(document.documentElement.classList.contains('exelis-full')){
                    document.documentElement.classList.remove('exelis-full'); e.preventDefault(); e.stopPropagation();
                  }
                },true);
              }
              document.documentElement.classList.add('exelis-full');
              return true;
            })();
        """
        private const val FULL_OFF = "document.documentElement.classList.remove('exelis-full');"
    }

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
        CarLog.add(this, "deschis pe ecranul " + (display?.displayId ?: -1))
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
        CarLog.add(this, "vizibil (onResume)")
        listen()
        handler.post(tick)
    }

    override fun onStart() {
        super.onStart()
        CarLog.add(this, "pornit (onStart)")
        AutoReturn.visible = true
        display?.displayId?.let { AutoReturn.carDisplay = it }
        // Repornim GPS-ul la fiecare revenire pe ecran, ca să nu rămână o viteză veche.
        if (gpsOn) {
            getSystemService(LocationManager::class.java).removeUpdates(listener)
            gpsOn = false
        }
        wasBlocked = true
        if (web.parent !== root) {
            web = PlayerHolder.obtain(this)
            root.addView(web, 0, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
    }

    override fun onStop() {
        CarLog.add(this, "ascuns (onStop)")
        AutoReturn.visible = false
        hideFull()
        exitPseudoFull()
        PlayerHolder.detach(this)
        super.onStop()
    }

    override fun onPause() {
        CarLog.add(this, "pauză (onPause)")
        handler.removeCallbacks(tick)
        super.onPause()
    }

    override fun onDestroy() {
        CarLog.add(this, "închis (onDestroy, finishing=$isFinishing)")
        if (gpsOn) getSystemService(LocationManager::class.java).removeUpdates(listener)
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            fullView != null -> hideFull()
            pseudoFull -> exitPseudoFull()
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
        // Pornim cu ultima poziție a telefonului, dacă e proaspătă.
        try {
            manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { last ->
                val age = (SystemClock.elapsedRealtimeNanos() - last.elapsedRealtimeNanos) / 1_000_000
                if (last.hasSpeed() && age < 5_000 && SystemClock.elapsedRealtime() - age > fixAt) {
                    kmh = last.speed * 3.6f
                    fixAt = SystemClock.elapsedRealtime() - age
                }
            }
        } catch (_: RuntimeException) {
        }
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
        // Android Auto arată ecranul ăsta numai cu mașina în P. GPS-ul telefonului e o a doua
        // siguranță: dacă vede clar mișcare, acoperim imaginea. Fără viteză (după mers GPS-ul
        // poate întârzia), ne bazăm pe Android Auto, ca imaginea să revină imediat în P.
        val moving = speed?.let { it >= 5f } ?: false
        if (!moving) { if (stillSince == 0L) stillSince = now } else stillSince = 0L
        when {
            testing || (!moving && (speed == null || now - stillSince >= 2_000)) -> {
                if (cover.visibility != View.GONE) CarLog.add(this, "imagine afișată (viteză: ${speed?.let { "%.0f km/h".format(it) } ?: "necunoscută"})")
                cover.visibility = View.GONE
                if (wasBlocked) {
                    wasBlocked = false
                    // Revenire în P: clipul care se aude trece direct pe tot ecranul.
                    if (fullView == null) web.evaluateJavascript(FULL_ON) { pseudoFull = it == "true" }
                }
            }
            else -> showCover(getString(R.string.blocked_moving))
        }
    }

    private fun exitPseudoFull() {
        if (!pseudoFull) return
        pseudoFull = false
        web.evaluateJavascript(FULL_OFF, null)
    }

    private fun showCover(message: String) {
        if (cover.visibility != View.VISIBLE || cover.text != message) CarLog.add(this, "imagine acoperită: " + message.substringBefore('\n'))
        wasBlocked = true
        cover.text = message
        cover.visibility = View.VISIBLE
    }
}
