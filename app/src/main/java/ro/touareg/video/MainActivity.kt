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
            setPadding(px(20), px(28), px(20), px(28))
        }

        // Antet: semnul Exelis + numele.
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_launcher_foreground)
            background = rounded(Color.parseColor("#120D1F"), px(16), line)
        }, LinearLayout.LayoutParams(px(56), px(56)))
        val names = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(14), 0, 0, 0)
        }
        names.addView(label("exelis auto", 26f, text, bold = true))
        names.addView(label("// Touareg · video în Android Auto", 13f, accent, mono = true))
        header.addView(names)
        column.addView(header)

        column.addView(space(24))

        // Starea.
        val status = section()
        status.addView(label("STARE", 12f, muted, bold = true, mono = true))
        locationRow = label("", 15f, text).also { status.addView(it) }
        speedRow = label("", 15f, text).also { status.addView(it) }
        status.addView(label("Video merge doar cu mașina oprită. În mers rămâne doar sunetul.", 13f, muted))
        column.addView(status)

        column.addView(space(16))
        column.addView(button("Dă acces la locație și viteză", primary = true) {
            requestPermissions(permissions, 1)
        })
        column.addView(space(12))
        column.addView(button("Conectează-te la YouTube", primary = false) {
            startActivity(Intent(this, SignInActivity::class.java))
        })

        column.addView(space(24))
        val test = section()
        test.addView(label("TEST ACASĂ", 12f, muted, bold = true, mono = true))
        testHint = label("", 13f, muted).also { test.addView(it) }
        testButton = button("", primary = false) {
            if (ParkingGuard.testMinutesLeft(this) > 0) ParkingGuard.stopTestMode(this)
            else ParkingGuard.startTestMode(this)
            refresh()
        }
        test.addView(space(4))
        test.addView(testButton)
        column.addView(test)

        column.addView(space(24))
        column.addView(label("Deschide Exelis Auto din meniul Android Auto din mașină.", 13f, muted).apply {
            gravity = Gravity.CENTER
        })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
            addView(column)
        })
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
        locationRow.text = if (location) "●  GPS telefon: activ" else "●  GPS telefon: fără acces"
        locationRow.setTextColor(if (location) ok else warn)
        speedRow.text = if (speed) "●  Viteza mașinii: activă" else "●  Viteza mașinii: se cere în mașină"
        speedRow.setTextColor(if (speed) ok else warn)

        val left = ParkingGuard.testMinutesLeft(this)
        testButton.text = if (left > 0) "Oprește modul test ($left min rămase)" else "Pornește modul test, ${ParkingGuard.TEST_MINUTES} min"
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
