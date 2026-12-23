package ro.touareg.video

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.browse.MediaBrowser
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.media.MediaBrowserService
import android.webkit.WebView
import org.json.JSONObject
import java.net.URL
import kotlin.concurrent.thread

/**
 * Playerul „doar sunet”: titlul clipului, pauză / play, următorul, înapoi.
 * Apare în notificarea telefonului, pe butoanele de pe volan și (dacă e
 * pornit „Player în mașină”) în playerul Android Auto, care e permis și în mers.
 * Imaginea clipului nu apare niciodată acolo, doar coperta.
 */
object MediaBridge {

    private const val READ = """
        (function(){
          var v=document.querySelector('video');
          var m=navigator.mediaSession&&navigator.mediaSession.metadata;
          var art='';
          if(m&&m.artwork&&m.artwork.length){art=m.artwork[m.artwork.length-1].src;}
          return JSON.stringify({
            has:!!v,
            title:(m&&m.title)||document.title.replace(/ - YouTube$/,''),
            artist:(m&&m.artist)||'',
            art:art,
            paused:v?v.paused:true,
            pos:v?Math.floor(v.currentTime*1000):0,
            dur:(v&&isFinite(v.duration))?Math.floor(v.duration*1000):0
          });
        })();
    """
    private const val PLAY = "(function(){var v=document.querySelector('video');if(v)v.play();})();"
    private const val PAUSE = "(function(){var v=document.querySelector('video');if(v)v.pause();})();"
    private const val NEXT = """
        (function(){
          var b=document.querySelector('button[aria-label*="Next" i],button[aria-label*="următor" i],.player-controls-next button,button.player-control-next');
          if(b){b.click();return;}
          var v=document.querySelector('video'); if(v&&isFinite(v.duration)) v.currentTime=v.duration;
        })();
    """
    private const val PREV = """
        (function(){
          var v=document.querySelector('video');
          if(v&&v.currentTime>5){v.currentTime=0;}else{history.back();}
        })();
    """

    private val main = Handler(Looper.getMainLooper())
    private var session: MediaSession? = null
    private var web: WebView? = null
    private var lastTitle = ""
    private var lastArtUrl = ""
    private var art: Bitmap? = null

    fun session(context: Context): MediaSession = session ?: MediaSession(context.applicationContext, "TouaregPlayer").also { s ->
        s.setCallback(object : MediaSession.Callback() {
            override fun onPlay() = run(PLAY)
            override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) = run(PLAY)
            override fun onPause() = run(PAUSE)
            override fun onSkipToNext() = run(NEXT)
            override fun onSkipToPrevious() = run(PREV)
            override fun onSeekTo(pos: Long) = run("(function(){var v=document.querySelector('video');if(v)v.currentTime=${pos / 1000.0};})();")
        })
        s.isActive = true
        session = s
    }

    /** Pentru cartonașul „Acum rulează” de pe telefon; null când nu rulează nimic. */
    fun controller() = session?.controller

    /** Pornește citirea titlului din pagina YouTube. */
    fun attach(context: Context, w: WebView) {
        session(context)
        web = w
        main.removeCallbacks(poll)
        main.post(poll)
    }

    fun release() {
        main.removeCallbacks(poll)
        web = null
        session?.isActive = false
        session?.release()
        session = null
        lastTitle = ""; lastArtUrl = ""; art = null
    }

    private fun run(js: String) {
        web?.evaluateJavascript(js, null)
        main.postDelayed({ main.removeCallbacks(poll); main.post(poll) }, 600)
    }

    private val poll: Runnable = object : Runnable {
        override fun run() {
            val w = web ?: return
            w.evaluateJavascript(READ) { raw -> update(raw) }
            main.postDelayed(this, 1500)
        }
    }

    private fun update(raw: String?) {
        val s = session ?: return
        val o = try {
            JSONObject(JSONObject("{\"v\":$raw}").getString("v"))
        } catch (e: Exception) { return }
        val title = o.optString("title").ifBlank { "Exelis CarView" }
        val artist = o.optString("artist")
        val artUrl = o.optString("art")
        val playing = o.optBoolean("has") && !o.optBoolean("paused")

        s.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SEEK_TO)
            .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                o.optLong("pos"), if (playing) 1f else 0f)
            .build())

        if (artUrl.isNotBlank() && artUrl != lastArtUrl) {
            lastArtUrl = artUrl
            thread {
                val bmp = try { URL(artUrl).openStream().use { BitmapFactory.decodeStream(it) } } catch (e: Exception) { null }
                main.post { art = bmp; lastTitle = ""; update(raw) }
            }
        }
        if (title != lastTitle || s.controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) != o.optLong("dur")) {
            lastTitle = title
            s.setMetadata(MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, o.optLong("dur"))
                .apply { art?.let { putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it) } }
                .build())
        }
    }

    // ---- „Player în mașină” (experimental) ----

    fun carPlayerOn(context: Context): Boolean =
        context.packageManager.getComponentEnabledSetting(ComponentName(context, CarMediaService::class.java)) ==
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    fun setCarPlayer(context: Context, on: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context, CarMediaService::class.java),
            if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }

    /** Playerul Android Auto (fără imagine). Oprit implicit; se pornește din aplicație. */
    class CarMediaService : MediaBrowserService() {
        override fun onCreate() {
            super.onCreate()
            sessionToken = session(this).sessionToken
        }

        override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?) = BrowserRoot("root", null)

        override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaBrowser.MediaItem>>) {
            // Un singur rând, ca lista să nu fie goală: ce se aude acum.
            val title = controller()?.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            val desc = android.media.MediaDescription.Builder()
                .setMediaId("now")
                .setTitle(title ?: "Nimic nu rulează acum")
                .setSubtitle(if (title != null) "Atinge ca să continui" else "Pornește un clip din Exelis CarView, în P")
                .build()
            result.sendResult(mutableListOf(MediaBrowser.MediaItem(desc, MediaBrowser.MediaItem.FLAG_PLAYABLE)))
        }
    }
}
