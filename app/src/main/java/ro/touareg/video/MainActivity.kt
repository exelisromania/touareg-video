package ro.touareg.video

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Bundle
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Ecranul de pe telefon: permisiunile, conectarea la YouTube și pașii de
 * activare în Android Auto. Totul se folosește apoi din mașină.
 */
class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var testButton: Button

    private val permissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.POST_NOTIFICATIONS,
        ParkingGuard.CAR_SPEED,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        fun text(value: String, size: Float = 16f, bold: Boolean = false) = TextView(this).apply {
            text = value
            textSize = size
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, pad / 2, 0, pad / 2)
        }.also(column::addView)

        text("Touareg Video", 26f, bold = true)
        text("YouTube pe ecranul Android Auto, doar cu mașina oprită.")
        status = text("", bold = true)

        column.addView(Button(this).apply {
            text = "1. Dă acces la locație și viteză"
            setOnClickListener { requestPermissions(permissions, 1) }
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        column.addView(Button(this).apply {
            text = "2. Conectează-te la YouTube (opțional)"
            setOnClickListener { startActivity(Intent(this@MainActivity, SignInActivity::class.java)) }
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        testButton = Button(this).apply {
            setOnClickListener {
                if (ParkingGuard.testMinutesLeft(this@MainActivity) > 0) ParkingGuard.stopTestMode(this@MainActivity)
                else ParkingGuard.startTestMode(this@MainActivity)
                refresh()
            }
        }
        column.addView(testButton, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        text(
            "Mod test: pentru probe acasă cu emulatorul Desktop Head Unit, unde nu există viteza mașinii. " +
                "Video-ul merge oricum, ${ParkingGuard.TEST_MINUTES} minute, apoi protecția revine singură. " +
                "Nu-l folosi în mașină.", 13f
        )

        text("3. Activează aplicația în Android Auto", 18f, bold = true)
        text(
            "• Setări telefon → Conexiuni → Android Auto (sau caută „Android Auto” în Setări).\n" +
                "• Derulează jos și atinge de 10 ori „Versiune” până apare mesajul despre modul dezvoltator.\n" +
                "• Meniul ⋮ din dreapta sus → Setări dezvoltator → bifează „Surse necunoscute”.\n" +
                "• Înapoi în setările Android Auto → Personalizează lansatorul (Customize launcher) → bifează Touareg Video.\n" +
                "• Conectează telefonul la mașină: Touareg Video apare printre aplicații."
        )
        text("În mașină", 18f, bold = true)
        text(
            "• Atingi și glisezi direct pe ecran, ca pe telefon.\n" +
                "• ← înapoi, 🔍 căutare, 📺/📱 schimbă între YouTube mobil și YouTube TV, ⌂ acasă, ↻ reîncarcă.\n" +
                "• YouTube TV: pe ecranul mașinii alegi Setări → Conectează cu cod TV; apoi în aplicația YouTube " +
                "de pe telefon apeși butonul de cast și alegi televizorul. Clipurile pornite pe telefon apar în mașină.\n" +
                "• Cât timp mașina merge, imaginea e ascunsă și se aude doar sunetul."
        )

        setContentView(ScrollView(this).apply { addView(column) })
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
        val left = ParkingGuard.testMinutesLeft(this)
        testButton.text = if (left > 0) "Oprește modul test (mai are $left min)" else "Mod test acasă, ${ParkingGuard.TEST_MINUTES} minute"
        status.text = buildString {
            append(if (location) "✅ Locație GPS: da" else "❌ Locație GPS: nu")
            append('\n')
            append(
                if (speed) "✅ Viteza mașinii: da"
                else "ℹ️ Viteza mașinii: se cere din mașină la prima pornire"
            )
        }
    }
}
