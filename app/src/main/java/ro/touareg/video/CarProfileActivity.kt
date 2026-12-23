package ro.touareg.video

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView

/** „Mașina mea”: număr, proprietar și culoare, cu mașina care se recolorează pe loc. */
class CarProfileActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val ui = ExelisUi(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.px(20), ui.px(28), ui.px(20), ui.px(24))
        }
        col.addView(ui.label("Mașina mea", 30f, ExelisUi.TEXT, bold = true))
        val hero = HeroCarView(this)
        col.addView(hero, LinearLayout.LayoutParams(MATCH_PARENT, ui.px(190)))
        val plateBox = LinearLayout(this).apply { gravity = Gravity.CENTER }
        fun drawPlate() {
            plateBox.removeAllViews()
            plateBox.addView(ui.plate(CarProfile.plate(this)), LinearLayout.LayoutParams(WRAP_CONTENT, ui.px(36)))
        }
        drawPlate()
        col.addView(plateBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        col.addView(ui.space(18))
        var last = CarProfile.paint(this).key
        col.addView(CarProfile.editor(this, ui) {
            drawPlate()
            val now = CarProfile.paint(this).key
            if (now != last) { last = now; hero.refreshPaint() }
        })
        col.addView(ui.space(20))
        col.addView(ui.button("Gata", primary = true) { finish() })
        col.addView(ui.madeBy())
        setContentView(FrameLayout(this).apply {
            addView(AuroraView(this@CarProfileActivity), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(ScrollView(this@CarProfileActivity).apply { addView(col) })
        })
    }
}
