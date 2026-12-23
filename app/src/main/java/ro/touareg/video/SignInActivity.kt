package ro.touareg.video

import android.app.Activity
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * Login YouTube pe telefon. Cookie-urile sunt comune cu WebView-ul din
 * mașină, așa că acolo ești deja conectat (abonamente, istoric, Premium).
 */
class SignInActivity : Activity() {

    private lateinit var web: WebView

    private var wasSignedIn = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wasSignedIn = isSignedIn()
        web = WebView(this).apply {
            WebSetup.configure(this)
            WebSetup.identifyAsChrome(this)
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    CookieManager.getInstance().flush()
                    // Conectarea a reușit: ne întoarcem singuri în aplicație.
                    if (!wasSignedIn && url.startsWith("https://m.youtube.com") && isSignedIn()) finish()
                }
            }
        }
        setContentView(web)
        if (wasSignedIn) {
            // Deja conectat: arătăm contul (de aici se poate schimba sau deconecta), nu închidem singuri.
            web.loadUrl("https://m.youtube.com/feed/account")
        } else {
            web.loadUrl(
                "https://accounts.google.com/ServiceLogin?service=youtube" +
                    "&continue=https%3A%2F%2Fm.youtube.com%2F"
            )
        }
    }

    companion object {
        /** Ești conectat dacă YouTube are cookie-ul de cont. */
        fun isSignedIn(): Boolean {
            val c = CookieManager.getInstance().getCookie("https://m.youtube.com") ?: return false
            return "SAPISID" in c || "LOGIN_INFO" in c
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        CookieManager.getInstance().flush()
        web.destroy()
        super.onDestroy()
    }
}
