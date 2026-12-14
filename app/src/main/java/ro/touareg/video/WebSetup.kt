package ro.touareg.video

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

/**
 * Setările comune pentru WebView-ul din mașină și cel de conectare de pe
 * telefon, ca YouTube să vadă același browser și login-ul să țină și în mașină.
 *
 * Adaptat după WebSetup din AA Suite (https://github.com/iAlias/AASuite),
 * licență MIT, Copyright (c) 2026 iAlias. Vezi NOTICE.md.
 */
object WebSetup {

    private const val MOBILE = "Mozilla/5.0 (Linux; Android 10; K) " +
        "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/%s.0.0.0 Mobile Safari/537.36"

    /** youtube.com/tv servește interfața de televizor doar unui „Smart TV”. */
    const val TV_USER_AGENT =
        "Mozilla/5.0 (SMART-TV; Linux; Tizen 5.5) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Version/5.5 TV Safari/537.36"

    @SuppressLint("SetJavaScriptEnabled")
    fun configure(web: WebView) {
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
    }

    /**
     * Se prezintă drept Chrome-ul pe care e construit WebView-ul: Google
     * refuză login-ul într-un browser care spune că e parte dintr-o aplicație.
     */
    fun identifyAsChrome(web: WebView) {
        val version = Regex("""Chrome/(\d+)""")
            .find(WebSettings.getDefaultUserAgent(web.context))?.groupValues?.get(1) ?: return
        web.settings.userAgentString = MOBILE.format(version)

        if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
        val real = WebSettingsCompat.getUserAgentMetadata(web.settings)
        val brands = real.brandVersionList.map {
            if (it.brand != "Android WebView") return@map it
            UserAgentMetadata.BrandVersion.Builder()
                .setBrand("Google Chrome")
                .setMajorVersion(it.majorVersion)
                .setFullVersion(it.fullVersion)
                .build()
        }
        val hints = UserAgentMetadata.Builder(real)
            .setBrandVersionList(brands)
            .setMobile(true)
            .setPlatform("Android")
            .setArchitecture("")
            .setModel("")
        WebSettingsCompat.setUserAgentMetadata(web.settings, hints.build())
    }
}
