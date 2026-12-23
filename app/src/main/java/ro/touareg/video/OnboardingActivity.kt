package ro.touareg.video

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import ro.touareg.video.ExelisUi.Companion.ACCENT
import ro.touareg.video.ExelisUi.Companion.BG
import ro.touareg.video.ExelisUi.Companion.LINE
import ro.touareg.video.ExelisUi.Companion.MUTED
import ro.touareg.video.ExelisUi.Companion.OK
import ro.touareg.video.ExelisUi.Companion.TEXT
import ro.touareg.video.ExelisUi.Companion.WARN

/**
 * Ghidul de la prima deschidere: pașii care trebuie făcuți o singură dată pe
 * telefon, fiecare cu butonul care te duce direct unde trebuie.
 */
class OnboardingActivity : Activity() {

    companion object {
        private const val PREFS = "touareg"
        private const val DONE = "onboarded_v2"

        fun isDone(context: Context) =
            context.getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(DONE, false)

        private fun markDone(context: Context) =
            context.getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(DONE, true).apply()
    }

    private lateinit var ui: ExelisUi
    private lateinit var body: LinearLayout
    private lateinit var dots: LinearLayout
    private lateinit var next: TextView
    private lateinit var back: TextView
    private var step = 0
    private val steps = 7
    private var locationStatus: TextView? = null
    private var direction = 1
    private var pulse: android.animation.AnimatorSet? = null
    private var wasGranted: Boolean? = null

    private val permissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.POST_NOTIFICATIONS,
        ParkingGuard.CAR_SPEED,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = ExelisUi(this)
        step = savedInstanceState?.getInt("step") ?: 0

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
            setPadding(ui.px(22), ui.px(24), ui.px(22), ui.px(16))
        }
        dots = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(dots)
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(body) },
            LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        back = ui.button("Înapoi", primary = false) { go(step - 1) }
        next = ui.button("Continuă", primary = true) {
            if (step == steps - 1) finishGuide() else go(step + 1)
        }
        nav.addView(back, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        nav.addView(next, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.6f).apply { leftMargin = ui.px(12) })
        root.addView(nav)
        root.addView(ui.madeBy())

        setContentView(root)
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("step", step)
    }

    override fun onResume() {
        super.onResume()
        refreshLocation()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        refreshLocation()
    }

    override fun onBackPressed() {
        if (step > 0) go(step - 1) else super.onBackPressed()
    }

    private fun go(to: Int) {
        direction = if (to >= step) 1 else -1
        step = to.coerceIn(0, steps - 1)
        render()
    }

    private fun finishGuide() {
        markDone(this)
        finish()
    }

    private fun render() {
        dots.removeAllViews()
        for (i in 0 until steps) {
            dots.addView(android.view.View(this).apply {
                background = ui.rounded(if (i <= step) ACCENT else LINE, ui.px(3), null)
            }, LinearLayout.LayoutParams(0, ui.px(5), 1f).apply { if (i > 0) leftMargin = ui.px(6) })
        }
        back.visibility = if (step == 0) android.view.View.INVISIBLE else android.view.View.VISIBLE
        next.text = when (step) {
            0 -> "Începem"
            steps - 1 -> "Gata, intră în aplicație"
            else -> "Continuă"
        }
        body.removeAllViews()
        locationStatus = null
        wasGranted = null
        pulse?.cancel()
        pulse = null
        when (step) {
            0 -> welcome()
            1 -> myCar("plate")
            2 -> myCar("owner")
            3 -> myCar("paint")
            4 -> location()
            5 -> androidAuto()
            6 -> carScreen()
        }
        animateIn()
    }

    /** Fiecare element intră pe rând, din direcția în care mergi. */
    private fun animateIn() {
        val shift = ui.px(48).toFloat() * direction
        for (i in 0 until body.childCount) {
            val v = body.getChildAt(i)
            v.alpha = 0f
            v.translationX = shift
            v.animate().alpha(1f).translationX(0f)
                .setStartDelay(i * 55L).setDuration(380)
                .setInterpolator(android.view.animation.DecelerateInterpolator(2f)).start()
        }
        // Liniuțele de progres: cea curentă se „umple”.
        val current = dots.getChildAt(step)
        current.pivotX = 0f
        current.scaleX = 0f
        current.animate().scaleX(1f).setDuration(450).setStartDelay(120)
            .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        // Butonul principal: un mic „bătaie de inimă” ca să știi ce să apeși.
        if (step == 0) {
            next.scaleX = 0.6f; next.scaleY = 0.6f; next.alpha = 0f
            next.animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(500).setDuration(500)
                .setInterpolator(android.view.animation.OvershootInterpolator(2.5f)).start()
        }
    }

    /** Pulsează un buton până la următorul pas. */
    private fun pulseOn(view: android.view.View) {
        val sx = android.animation.ObjectAnimator.ofFloat(view, "scaleX", 1f, 1.045f)
        val sy = android.animation.ObjectAnimator.ofFloat(view, "scaleY", 1f, 1.045f)
        listOf(sx, sy).forEach {
            it.repeatCount = android.animation.ValueAnimator.INFINITE
            it.repeatMode = android.animation.ValueAnimator.REVERSE
            it.duration = 700
        }
        pulse = android.animation.AnimatorSet().apply {
            playTogether(sx, sy)
            startDelay = 900
            start()
        }
    }

    private fun title(kicker: String, text: String, sub: String) {
        body.addView(ui.space(26))
        body.addView(ui.label(kicker, 12f, ACCENT, bold = true, mono = true).apply { letterSpacing = 0.1f })
        body.addView(ui.label(text, 28f, TEXT, bold = true))
        body.addView(ui.label(sub, 15f, MUTED).apply { setPadding(0, ui.px(6), 0, ui.px(18)) })
    }

    /** Pașii numerotați, într-o placă. */
    private fun list(vararg items: String) {
        val card = ui.card()
        items.forEachIndexed { i, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, ui.px(6), 0, ui.px(6))
            }
            row.addView(TextView(this).apply {
                text = "${i + 1}"
                textSize = 13f
                gravity = Gravity.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setTextColor(ACCENT)
                background = ui.rounded(android.graphics.Color.TRANSPARENT, ui.px(13), ACCENT)
            }, LinearLayout.LayoutParams(ui.px(26), ui.px(26)))
            row.addView(ui.label(item, 15f, TEXT).apply { setPadding(ui.px(12), ui.px(1), 0, 0) },
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            card.addView(row)
        }
        body.addView(card)
    }

    private fun note(text: String) {
        body.addView(ui.label(text, 13f, MUTED).apply { setPadding(0, ui.px(12), 0, 0) })
    }

    private fun welcome() {
        body.addView(ui.space(30))
        body.addView(ImageView(this).apply { setImageResource(R.drawable.app_logo) },
            LinearLayout.LayoutParams(ui.px(84), ui.px(84)))
        title("BUN VENIT", "Exelis CarView",
            "Clipurile tale pe ecranul mașinii, cât timp stai parcat. Facem acum, o singură dată, cei 6 pași de pregătire. Durează un minut.")
        body.addView(HeroCarView(this), LinearLayout.LayoutParams(MATCH_PARENT, ui.px(170)))
    }

    private fun myCar(part: String) {
        when (part) {
            "plate" -> title("PASUL 1 DIN 6", "Numărul mașinii",
                "Scrie numărul de înmatriculare al Touareg-ului tău. Apare sus, pe plăcuța cu steagul României.")
            "owner" -> title("PASUL 2 DIN 6", "Proprietarul",
                "Cum te cheamă? Numele apare sub mașină și în pagina „Despre”.")
            else -> title("PASUL 3 DIN 6", "Culoarea",
                "Alege culoarea de fabrică a mașinii tale. Touareg-ul se vopsește pe loc. Le poți schimba oricând din „Mașina mea”.")
        }
        val hero = HeroCarView(this)
        body.addView(hero, LinearLayout.LayoutParams(MATCH_PARENT, ui.px(160)))
        val plateBox = LinearLayout(this).apply { gravity = Gravity.CENTER }
        fun drawPlate() {
            plateBox.removeAllViews()
            plateBox.addView(ui.plate(CarProfile.plate(this)), LinearLayout.LayoutParams(WRAP_CONTENT, ui.px(46)))
        }
        drawPlate()
        body.addView(plateBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        body.addView(ui.space(16))
        var lastPaint = CarProfile.paint(this).key
        body.addView(CarProfile.editor(this, ui, setOf(part)) {
            drawPlate()
            val now = CarProfile.paint(this).key
            if (now != lastPaint) { lastPaint = now; hero.refreshPaint() }
        })
    }

    private fun location() {
        title("PASUL 4 DIN 6", "Locația",
            "Aplicația trebuie să știe când mașina e oprită. Ia viteza din mașină, iar dacă mașina nu o dă, din GPS-ul telefonului.")
        list(
            "Apasă butonul de mai jos.",
            "Alege „Când se folosește aplicația” (sau „Permite”).",
            "Permite și notificările, ca să rămână pornită în mașină.",
        )
        body.addView(ui.space(16))
        body.addView(ui.button("Dă acces la locație", primary = true) { requestPermissions(permissions, 1) }
            .also { pulseOn(it) })
        locationStatus = ui.label("", 14f, WARN, bold = true, mono = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, ui.px(12), 0, 0)
        }
        body.addView(locationStatus)
        refreshLocation()
    }

    private fun androidAuto() {
        title("PASUL 5 DIN 6", "Android Auto",
            "Android Auto arată în mașină doar aplicațiile din Magazin Play. O bifă din setările lui îi spune să arate și aplicația noastră.")
        list(
            "Apasă „Deschide Android Auto” mai jos.",
            "Derulează până jos și apasă de 10 ori pe „Versiune”. Confirmă cu OK.",
            "Sus în dreapta apasă pe cele 3 puncte ⋮, apoi „Setări pentru dezvoltatori”.",
            "Bifează „Surse necunoscute”. Apoi revino aici.",
        )
        body.addView(ui.space(14))
        body.addView(ui.label("Uite unde apeși:", 12f, ACCENT, bold = true, mono = true))
        body.addView(TapDemoView(this), LinearLayout.LayoutParams(MATCH_PARENT, ui.px(190)).apply { topMargin = ui.px(6) })
        body.addView(ui.space(16))
        body.addView(ui.button("Deschide Android Auto", primary = true) { ExelisUi.openAndroidAuto(this) }
            .also { pulseOn(it) })
        note("Bifa trebuie apăsată de tine: Android nu lasă nicio aplicație s-o activeze singură. Se face o singură dată.")
    }

    private fun carScreen() {
        title("PASUL 6 DIN 6", "În mașină",
            "Conectează telefonul la Touareg prin cablu. Aplicația apare pe ecranul mașinii, cu iconița Exelis.")
        list(
            "Dacă nu vezi iconița, în Android Auto pe telefon intră la „Personalizează lansatorul” și bifează Exelis CarView.",
            "Apasă iconița pe ecranul mașinii. Telefonul poate sta în buzunar.",
            "Video merge cu mașina oprită. În mers imaginea se ascunde, sunetul continuă.",
        )
        body.addView(ui.space(14))
        body.addView(ui.button("Deschide Android Auto", primary = false) { ExelisUi.openAndroidAuto(this) })
        body.addView(ui.space(10))
        body.addView(ui.button("Conectează-te cu contul tău Google", primary = false) {
            startActivity(android.content.Intent(this, SignInActivity::class.java))
        })
        note("Opțional. Cu contul tău vezi în mașină abonamentele și recomandările tale, iar dacă ai abonament Premium, fără reclame.")
    }

    private fun refreshLocation() {
        val status = locationStatus ?: return
        val granted = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        status.text = if (granted) "✓ Locație activă. Mergi mai departe." else "● Încă fără acces la locație"
        status.setTextColor(if (granted) OK else WARN)
        if (granted && wasGranted == false) {
            // Bifa „sare” când primești accesul, iar butonul Continuă începe să pulseze.
            pulse?.cancel()
            status.scaleX = 0.3f; status.scaleY = 0.3f
            status.animate().scaleX(1f).scaleY(1f).setDuration(500)
                .setInterpolator(android.view.animation.OvershootInterpolator(3f)).start()
            pulseOn(next)
        }
        wasGranted = granted
    }
}
