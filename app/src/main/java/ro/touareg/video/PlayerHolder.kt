package ro.touareg.video

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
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
            existing.onResume()
            existing.resumeTimers()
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
        }
    }

    /** Ecranul din mașină a dispărut: WebView-ul rămâne, cu sunetul pornit. */
    fun detach(context: Context) {
        val w = web ?: return
        (w.parent as? ViewGroup)?.removeView(w)
        wrapper?.baseContext = context.applicationContext
    }

    fun release(context: Context) {
        web?.let { (it.parent as? ViewGroup)?.removeView(it); it.destroy() }
        web = null
        wrapper = null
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
                .setContentText("YouTube rulează în mașină")
                .setOngoing(true)
                .addAction(Notification.Action.Builder(null, "Oprește", stop).build())
                .build()
            startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            return START_NOT_STICKY
        }

        companion object {
            private const val CHANNEL = "playback"
            private const val ACTION_STOP = "stop"
        }
    }
}
