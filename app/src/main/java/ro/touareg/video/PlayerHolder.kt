package ro.touareg.video

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Presentation
import android.app.Service
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.widget.FrameLayout
import android.content.Context
import android.content.Intent
import android.content.MutableContextWrapper
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Un singur WebView pentru YouTube, care trăiește mai mult decât ecranul din
 * mașină. Când Android Auto ascunde aplicația în mers, imaginea dispare, dar
 * sunetul merge mai departe (serviciul de redare ține aplicația pornită).
 */
object PlayerHolder {

    /** Pagina nu află că e ascunsă, deci YouTube nu oprește sunetul. */
    private const val KEEP_PLAYING = """
        (function(){
          try {
            Object.defineProperty(document,'hidden',{get:function(){return false},configurable:true});
            Object.defineProperty(document,'visibilityState',{get:function(){return 'visible'},configurable:true});
            Object.defineProperty(document,'webkitHidden',{get:function(){return false},configurable:true});
            var stop=function(e){e.stopImmediatePropagation();};
            document.addEventListener('visibilitychange',stop,true);
            document.addEventListener('webkitvisibilitychange',stop,true);
            window.addEventListener('pagehide',stop,true);
            window.addEventListener('blur',stop,true);
          } catch(e) {}
        })();
    """

    private var web: WebView? = null
    private var wrapper: MutableContextWrapper? = null

    @SuppressLint("SetJavaScriptEnabled")
    fun obtain(context: Context): WebView {
        val existing = web
        if (existing != null) {
            wrapper?.baseContext = context
            (existing.parent as? ViewGroup)?.removeView(existing)
            unpark()
            existing.onResume()
            existing.resumeTimers()
            MediaBridge.attach(context, existing)
            return existing
        }
        val ctx = MutableContextWrapper(context)
        wrapper = ctx
        return WebView(ctx).also { w ->
            WebSetup.configure(w)
            WebSetup.identifyAsChrome(w)
            w.setBackgroundColor(ExelisUi.BG)
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addDocumentStartJavaScript(w, KEEP_PLAYING, setOf("*"))
            }
            w.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    view.evaluateJavascript(KEEP_PLAYING, null)
                }
            }
            w.loadUrl("https://m.youtube.com/")
            web = w
            MediaBridge.attach(context, w)
        }
    }

    private var parkDisplay: VirtualDisplay? = null
    private var parkReader: ImageReader? = null
    private var parkWindow: Presentation? = null

    /**
     * Ecranul din mașină a dispărut (Android Auto îl ascunde în mers): mutăm
     * WebView-ul într-o fereastră invizibilă, pe un ecran virtual al nostru.
     * Așa pagina rămâne „vizibilă” pentru Chrome și sunetul nu se oprește.
     */
    fun detach(context: Context) {
        val w = web ?: return
        (w.parent as? ViewGroup)?.removeView(w)
        val app = context.applicationContext
        try {
            val width = 1280; val height = 720
            val reader = parkReader ?: ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2).also {
                it.setOnImageAvailableListener({ r -> r.acquireLatestImage()?.close() }, null)
                parkReader = it
            }
            val display = parkDisplay ?: app.getSystemService(DisplayManager::class.java).createVirtualDisplay(
                "TouaregAudio", width, height, 160, reader.surface,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY,
            ).also { parkDisplay = it }
            val window = parkWindow ?: Presentation(app, display.display).also {
                it.setContentView(FrameLayout(it.context))
                it.show()
                parkWindow = it
            }
            wrapper?.baseContext = window.context
            (window.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup)
                .addView(w, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            w.onResume()
            w.resumeTimers()
        } catch (e: RuntimeException) {
            android.util.Log.w("PlayerHolder", "nu pot ține pagina pornită", e)
            wrapper?.baseContext = app
        }
    }

    private fun unpark() {
        parkWindow?.dismiss(); parkWindow = null
        parkDisplay?.release(); parkDisplay = null
        parkReader?.close(); parkReader = null
    }

    fun release(context: Context) {
        web?.let { (it.parent as? ViewGroup)?.removeView(it); it.destroy() }
        web = null
        wrapper = null
        unpark()
        MediaBridge.release()
        context.stopService(Intent(context, PlaybackService::class.java))
    }

    /** Ține aplicația în viață cât timp se aude ceva. */
    class PlaybackService : Service() {
        override fun onBind(intent: Intent?): IBinder? = null

        override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
            if (intent?.action == ACTION_STOP) {
                release(this)
                stopSelf()
                return START_NOT_STICKY
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Redare", NotificationManager.IMPORTANCE_LOW))
            val stop = PendingIntent.getService(this, 1,
                Intent(this, PlaybackService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
            val n = Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(R.string.app_name))
                .setContentText("Rulează în mașină")
                .setOngoing(true)
                .setStyle(Notification.MediaStyle().setMediaSession(MediaBridge.session(this).sessionToken))
                .addAction(Notification.Action.Builder(null, "Oprește", stop).build())
                .build()
            try {
                startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
                AutoReturn.start(this)
            } catch (e: RuntimeException) {
                startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            }
            return START_NOT_STICKY
        }

        override fun onDestroy() {
            AutoReturn.stop(this)
            super.onDestroy()
        }

        companion object {
            private const val CHANNEL = "playback"
            private const val ACTION_STOP = "stop"
        }
    }
}
