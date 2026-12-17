package ro.touareg.video

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import ro.touareg.video.ExelisUi.Companion.ACCENT
import ro.touareg.video.ExelisUi.Companion.MUTED
import ro.touareg.video.ExelisUi.Companion.TEXT

/** Pagina „Despre”: sigla, versiunea, mașina și Exelis Code. */
class AboutActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val ui = ExelisUi(this)
        val version = packageManager.getPackageInfo(packageName, 0).versionName

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(ui.px(24), ui.px(40), ui.px(24), ui.px(24))
        }
        val logo = ImageView(this).apply { setImageResource(R.drawable.app_logo) }
        col.addView(logo, LinearLayout.LayoutParams(ui.px(132), ui.px(132)))
        col.addView(ui.label("YouTube on Touareg", 26f, TEXT, bold = true).apply { setPadding(0, ui.px(18), 0, 0) })
        col.addView(ui.label("versiunea $version", 13f, MUTED, mono = true))
        col.addView(ui.space(22))

        val car = ui.card()
        car.addView(ui.label("MAȘINA", 11f, MUTED, bold = true, mono = true))
        car.addView(ui.label("Volkswagen Touareg · ${CarProfile.paint(this).name}", 17f, TEXT, bold = true))
        car.addView(ui.space(10))
        car.addView(ui.plate(CarProfile.plate(this)), LinearLayout.LayoutParams(WRAP_CONTENT, ui.px(46)))
        car.addView(ui.space(8))
        car.addView(ui.label("Proprietar: ${CarProfile.owner(this).ifBlank { "—" }}", 14f, TEXT))
        col.addView(car, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        col.addView(ui.space(14))

        val made = ui.card().apply { gravity = Gravity.CENTER_HORIZONTAL }
        made.addView(ImageView(this).apply { setImageResource(R.drawable.ic_exelis_mark) },
            LinearLayout.LayoutParams(ui.px(80), ui.px(48)))
        made.addView(ui.label("MADE BY RADU ANDREI\nEXELIS CODE", 13f, ACCENT, bold = true, mono = true).apply {
            letterSpacing = 0.12f
            setPadding(0, ui.px(10), 0, 0)
        })
        made.addView(ui.label("Video doar cu mașina oprită. Sunetul merge mereu.", 13f, MUTED).apply {
            gravity = Gravity.CENTER
        })
        col.addView(made, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        col.addView(ui.space(14))
        col.addView(ui.label("Tehnica de afișare pe ecranul mașinii pornește de la proiectul open-source AASuite (licență MIT).",
            11f, MUTED).apply { gravity = Gravity.CENTER })

        setContentView(FrameLayout(this).apply {
            addView(AuroraView(this@AboutActivity), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(ScrollView(this@AboutActivity).apply { addView(col) })
        })

        // Sigla apare cu un mic „pop” și se rotește o dată.
        logo.scaleX = 0.4f; logo.scaleY = 0.4f; logo.alpha = 0f; logo.rotationY = -90f
        logo.animate().scaleX(1f).scaleY(1f).alpha(1f).rotationY(0f).setDuration(700)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.6f)).start()
    }
}
