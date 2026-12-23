package ro.touareg.video

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** „Setări”: tot ce nu trebuie la vedere pe ecranul principal, într-o listă scurtă. */
class SettingsActivity : Activity() {

    private val ui by lazy { ExelisUi(this) }
    private lateinit var updateSub: TextView
    private lateinit var playerSub: TextView
    private lateinit var returnSub: TextView
    private lateinit var accountSub: TextView
    private var found: Updater.Release? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = ExelisUi.BG
        window.navigationBarColor = ExelisUi.BG
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.px(20), ui.px(24), ui.px(20), ui.px(24))
        }
        col.addView(ui.label("Setări", 30f, ExelisUi.TEXT, bold = true))
        col.addView(ui.space(16))

        col.addView(group("MAȘINA").apply {
            row(this, "Mașina mea", "Număr, proprietar, culoare") { startActivity(Intent(this@SettingsActivity, CarProfileActivity::class.java)) }
            row(this, "Android Auto", "Setările Android Auto de pe telefon") { ExelisUi.openAndroidAuto(this@SettingsActivity) }
            returnSub = row(this, "Revenire automată în P", "") { AutoReturn.openPermission(this@SettingsActivity) }
            playerSub = row(this, "CarView Sunet · iconiță separată", "") { togglePlayer() }
        })
        col.addView(ui.space(16))
        col.addView(group("CONT").apply {
            accountSub = row(this, "Contul tău Google", "") {
                startActivity(Intent(this@SettingsActivity, SignInActivity::class.java))
            }
        })
        col.addView(ui.space(16))
        col.addView(group("APLICAȚIA").apply {
            row(this, "Ghid de pornire", "Pașii de pregătire, de la capăt") { startActivity(Intent(this@SettingsActivity, OnboardingActivity::class.java)) }
            row(this, "Jurnal mașină", "Ce s-a întâmplat pe ecranul din mașină (pentru depanare)") { CarLog.show(this@SettingsActivity) }
            updateSub = row(this, "Versiunea ${Updater.current(this@SettingsActivity)}", "Caută actualizări") { checkUpdate() }
            row(this, "Despre aplicație", "Exelis CarView · Exelis Code", last = true) { startActivity(Intent(this@SettingsActivity, AboutActivity::class.java)) }
        })
        col.addView(ui.space(12))
        col.addView(ui.madeBy())

        setContentView(FrameLayout(this).apply {
            addView(AuroraView(this@SettingsActivity), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(ScrollView(this@SettingsActivity).apply { addView(col) })
        })
    }

    private fun group(title: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(ui.label(title, 11f, ExelisUi.MUTED, bold = true, mono = true).apply { setPadding(ui.px(4), 0, 0, ui.px(6)) })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.rounded(ExelisUi.CARD, ui.px(18), ExelisUi.LINE)
            tag = "list"
        })
    }

    /** Un rând: titlu + rând mic dedesubt + săgeată. Întoarce textul mic, ca să-l putem schimba. */
    private fun row(group: LinearLayout, title: String, sub: String, last: Boolean = false, onClick: () -> Unit): TextView {
        val list = group.findViewWithTag<LinearLayout>("list")
        if (list.childCount > 0) list.addView(View(this).apply { setBackgroundColor(ExelisUi.LINE) },
            LinearLayout.LayoutParams(MATCH_PARENT, 1).apply { leftMargin = ui.px(16) })
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ui.px(16), ui.px(12), ui.px(14), ui.px(12))
            isClickable = true
            setOnClickListener { onClick() }
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(ui.label(title, 15f, ExelisUi.TEXT, bold = true).apply { setPadding(0, 0, 0, 0) })
        val subView = ui.label(sub, 12f, ExelisUi.MUTED).apply { setPadding(0, ui.px(2), 0, 0) }
        texts.addView(subView)
        r.addView(texts, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        r.addView(TextView(this).apply {
            text = "›"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(ExelisUi.MUTED)
        })
        list.addView(r)
        return subView
    }

    override fun onResume() {
        super.onResume()
        showPlayer()
        val ok = AutoReturn.allowed(this)
        returnSub.text = if (ok) "Pornită ✓ · după un minut oprit, ecranul revine singur" else "Atinge și activează „Afișare peste alte aplicații”"
        returnSub.setTextColor(if (ok) ExelisUi.ACCENT else ExelisUi.MUTED)
        val on = SignInActivity.isSignedIn()
        accountSub.text = if (on) "Conectat ✓ · abonamentele tale în mașină" else "Neconectat · atinge ca să te conectezi"
        accountSub.setTextColor(if (on) ExelisUi.ACCENT else ExelisUi.MUTED)
    }

    private fun togglePlayer() {
        MediaBridge.setCarPlayer(this, !MediaBridge.carPlayerOn(this))
        showPlayer()
    }

    private fun showPlayer() {
        val on = MediaBridge.carPlayerOn(this)
        playerSub.text = if (on) "Pornit ✓ · în Android Auto apare și „CarView Sunet”: titlu și butoane în mers"
            else "Oprit · atinge ca să apară și iconița „CarView Sunet”"
        playerSub.setTextColor(if (on) ExelisUi.ACCENT else ExelisUi.MUTED)
    }

    private fun checkUpdate() {
        val r = found
        if (r != null) { Updater.install(this, r) { updateSub.text = it }; return }
        val ver = Updater.current(this)
        updateSub.text = "Caut…"
        Updater.check { rel ->
            when {
                rel == null -> updateSub.text = "Nu pot verifica acum. Încearcă mai târziu."
                Updater.isNewer(rel.version, ver) -> {
                    found = rel
                    updateSub.text = "Versiune nouă: ${rel.version} · atinge ca s-o instalezi"
                    updateSub.setTextColor(ExelisUi.ACCENT)
                }
                else -> updateSub.text = "Ai ultima versiune ✓"
            }
        }
    }
}
