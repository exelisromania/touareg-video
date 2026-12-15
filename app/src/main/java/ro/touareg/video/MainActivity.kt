package ro.touareg.video

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Ecranul de pe telefon, în stilul Exelis: starea aplicației și cele câteva
 * butoane care trebuie apăsate pe telefon. Restul se folosește din mașină.
 */
class MainActivity : Activity() {

    private val bg = Color.parseColor("#0E0B16")
    private val card = Color.parseColor("#1A1526")
    private val line = Color.parseColor("#2E2542")
    private val text = Color.parseColor("#F4F3F8")
    private val muted = Color.parseColor("#A9A3BC")
    private val accent = Color.parseColor("#A66BFF")
    private val ok = Color.parseColor("#34D399")
    private val warn = Color.parseColor("#F5B44A")

    private lateinit var locationRow: TextView
    private lateinit var speedRow: TextView
    private lateinit var testButton: TextView
    private lateinit var testHint: TextView
    private lateinit var readyLabel: TextView

    private val permissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.POST_NOTIFICATIONS,
        ParkingGuard.CAR_SPEED,
    )

    private val dp get() = resources.displayMetrics.density
    private fun px(v: Int) = (v * dp).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(20), px(24), px(20), px(28))
        }

        // Antet: semnul Exelis mic + numele aplicației.
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_launcher_foreground)
            background = rounded(Color.parseColor("#120D1F"), px(12), line)
        }, LinearLayout.LayoutParams(px(40), px(40)))
        val names = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(12), 0, 0, 0)
        }
        names.addView(label("YouTube on Touareg", 18f, text, bold = true))
        names.addView(label("by Exelis Code", 12f, accent, mono = true))
        header.addView(names)
        column.addView(header)

        // Mașina, în centru: se rotește singură, o învârți cu degetul.
        column.addView(label("Touareg", 34f, text, bold = true).apply { setPadding(0, px(22), 0, 0) })
        readyLabel = label("", 14f, ok, mono = true).also { column.addView(it) }
        column.addView(HeroCarView(this), LinearLayout.LayoutParams(MATCH_PARENT, px(210)))
        column.addView(label("Glisează pe mașină ca s-o rotești", 12f, muted).apply { gravity = Gravity.CENTER })

        column.addView(space(18))

        // Plăcile de stare, două câte două.
        locationRow = tile(column, "GPS telefon") { requestPermissions(permissions, 1) }
        speedRow = tile(column, "Viteza mașinii") { requestPermissions(permissions, 1) }
        val (testTile, youtubeTile) = pairOf(column)
        testButton = tileInto(testTile, "Mod test acasă") {
            if (ParkingGuard.testMinutesLeft(this) > 0) ParkingGuard.stopTestMode(this)
            else ParkingGuard.startTestMode(this)
            refresh()
        }
        tileInto(youtubeTile, "Cont YouTube") {
            startActivity(Intent(this, SignInActivity::class.java))
        }.text = "Conectează-te →"

        column.addView(space(18))
        column.addView(button("Dă acces la locație și viteză", primary = true) {
            requestPermissions(permissions, 1)
        })
        column.addView(space(16))
        testHint = label("", 12f, muted).apply { gravity = Gravity.CENTER }.also { column.addView(it) }

        setContentView(ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
            addView(column)
        })
    }

    private var pendingRow: LinearLayout? = null

    /** O placă într-un rând de câte două; întoarce textul ei de stare. */
    private fun tile(column: LinearLayout, title: String, onClick: () -> Unit): TextView {
        val row = pendingRow ?: LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            column.addView(this, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = px(12) })
        }
        pendingRow = if (pendingRow == null) row else null
        val box = LinearLayout(this)
        row.addView(box, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
            if (row.childCount > 0) leftMargin = px(12)
        })
        return tileInto(box, title, onClick)
    }

    private fun pairOf(column: LinearLayout): Pair<LinearLayout, LinearLayout> {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        column.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        val a = LinearLayout(this)
        val b = LinearLayout(this)
        row.addView(a, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        row.addView(b, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { leftMargin = px(12) })
        return a to b
    }

    private fun tileInto(box: LinearLayout, title: String, onClick: () -> Unit): TextView {
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(px(16), px(14), px(16), px(16))
        box.background = rounded(card, px(18), line)
        box.minimumHeight = px(92)
        box.isClickable = true
        box.isFocusable = true
        box.setOnClickListener { onClick() }
        box.addView(label(title.uppercase(), 11f, muted, bold = true, mono = true))
        return label("", 15f, text, bold = true).also { box.addView(it) }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        refresh()
    }

    private fun refresh() {
        val location = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val speed = checkSelfPermission(ParkingGuard.CAR_SPEED) == PackageManager.PERMISSION_GRANTED
        locationRow.text = if (location) "● Activ" else "● Atinge pentru acces"
        locationRow.setTextColor(if (location) ok else warn)
        speedRow.text = if (speed) "● Activă" else "● Se cere în mașină"
        speedRow.setTextColor(if (speed) ok else warn)
        readyLabel.text = if (location) "● gata de drum" else "● dă acces la locație"
        readyLabel.setTextColor(if (location) ok else warn)

        val left = ParkingGuard.testMinutesLeft(this)
        testButton.text = if (left > 0) "Pornit · $left min" else "Oprit"
        testButton.setTextColor(if (left > 0) accent else text)
        testHint.text = if (left > 0) "Video merge și fără viteză. Se oprește singur." else
            "Pentru probe cu emulatorul de pe PC, unde nu există viteză. Nu-l folosi în mașină."
    }

    // ---- Piese de interfață ----

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false, mono: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            typeface = Typeface.create(if (mono) Typeface.MONOSPACE else Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            setPadding(0, px(3), 0, px(3))
            setLineSpacing(0f, 1.15f)
        }

    private fun section() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(px(18), px(16), px(18), px(16))
        background = rounded(card, px(18), line)
    }

    private fun button(title: String, primary: Boolean, onClick: () -> Unit) = TextView(this).apply {
        text = title
        textSize = 15f
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (primary) Color.WHITE else accent)
        background = if (primary) rounded(accent, px(14), null) else rounded(Color.TRANSPARENT, px(14), accent)
        minHeight = px(52)
        setPadding(px(16), px(14), px(16), px(14))
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    }

    private fun rounded(fill: Int, radius: Int, stroke: Int?) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = radius.toFloat()
        if (stroke != null) setStroke(px(1), stroke)
    }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, px(height))
    }
}
