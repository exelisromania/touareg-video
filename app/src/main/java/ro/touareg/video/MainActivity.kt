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
import android.widget.FrameLayout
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
    private lateinit var grantButton: View
    private lateinit var grantSpace: View
    private lateinit var nowCard: LinearLayout
    private lateinit var nowArt: ImageView
    private lateinit var nowTitle: TextView
    private lateinit var nowSub: TextView
    private lateinit var nowPlay: TextView
    private val ticker = android.os.Handler(android.os.Looper.getMainLooper())
    private val nowTick = object : Runnable {
        override fun run() { refreshNow(); ticker.postDelayed(this, 1_000) }
    }

    private val permissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.POST_NOTIFICATIONS,
        ParkingGuard.CAR_SPEED,
    )

    private val dp get() = resources.displayMetrics.density
    private fun px(v: Int) = (v * dp).toInt()
    private val ui by lazy { ExelisUi(this) }
    private lateinit var column: LinearLayout
    private lateinit var hero: HeroCarView
    private lateinit var plateBox: LinearLayout
    private lateinit var ownerLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        if (savedInstanceState == null && !OnboardingActivity.isDone(this)) {
            startActivity(Intent(this, OnboardingActivity::class.java))
        }

        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(20), px(20), px(20), px(28))
        }

        // Antet: semnul Exelis mic + numele aplicației.
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.app_logo)
        }, LinearLayout.LayoutParams(px(56), px(56)))
        val names = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(14), 0, 0, 0)
        }
        names.addView(label("Exelis CarView", 20f, text, bold = true).apply { setPadding(0, 0, 0, 0) })
        names.addView(label("by Exelis Code", 12f, accent, mono = true).apply { setPadding(0, px(2), 0, 0) })
        header.addView(names, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        readyLabel = label("", 12f, ok, bold = true, mono = true).apply {
            setPadding(px(10), px(5), px(10), px(5))
        }
        header.addView(readyLabel)
        column.addView(header)

        // Plăcuța de înmatriculare, sus, ca pe mașină.
        plateBox = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, px(26), 0, 0)
            setOnClickListener { openProfile() }
        }
        column.addView(plateBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // Mașina, în centru: se rotește singură și o învârți cu degetul.
        hero = HeroCarView(this)
        column.addView(hero, LinearLayout.LayoutParams(MATCH_PARENT, px(220)))
        column.addView(label("Touareg", 30f, text, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 0)
        })
        ownerLabel = label("", 13f, muted).apply {
            gravity = Gravity.CENTER
            setOnClickListener { openProfile() }
        }
        column.addView(ownerLabel)

        column.addView(space(24))

        // Acum rulează: previzualizarea playerului (aceleași date ca în mașină și în notificare).
        nowCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(px(12), px(12), px(12), px(12))
            background = rounded(card, px(18), accent)
            visibility = View.GONE
        }
        nowArt = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            background = rounded(line, px(10), null)
        }
        nowCard.addView(nowArt, LinearLayout.LayoutParams(px(64), px(64)))
        val nowText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(12), 0, px(8), 0)
        }
        nowText.addView(label("ACUM RULEAZĂ", 10f, accent, bold = true, mono = true).apply { setPadding(0, 0, 0, px(2)) })
        nowTitle = label("", 15f, text, bold = true).apply {
            maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(0, 0, 0, 0)
        }
        nowText.addView(nowTitle)
        nowSub = label("", 12f, muted).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(0, px(2), 0, 0) }
        nowText.addView(nowSub)
        nowCard.addView(nowText, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        fun control(sym: String, size: Float, filled: Boolean, onClick: () -> Unit) = TextView(this).apply {
            text = sym
            textSize = size
            gravity = Gravity.CENTER
            setTextColor(if (filled) bg else this@MainActivity.text)
            background = if (filled) rounded(accent, px(24), null) else null
            setOnClickListener { onClick(); ticker.postDelayed({ refreshNow() }, 400) }
        }
        nowPlay = control("❚❚", 15f, true) {
            val c = MediaBridge.controller() ?: return@control
            if (c.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING) c.transportControls.pause()
            else c.transportControls.play()
        }
        nowCard.addView(nowPlay, LinearLayout.LayoutParams(px(48), px(48)))
        nowCard.addView(control("⏭", 20f, false) { MediaBridge.controller()?.transportControls?.skipToNext() },
            LinearLayout.LayoutParams(px(44), px(48)).apply { leftMargin = px(4) })
        column.addView(nowCard, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = px(12) })

        // Plăcile de stare, două câte două.
        locationRow = tile(column, "GPS telefon") { requestPermissions(permissions, 1) }
        speedRow = tile(column, "Viteza mașinii") { requestPermissions(permissions, 1) }
        val (autoTile, youtubeTile) = pairOf(column)
        tileInto(autoTile, "Android Auto") { ExelisUi.openAndroidAuto(this) }.text = "Setări →"
        tileInto(youtubeTile, "Mașina mea") { openProfile() }.text = "Număr, culoare →"

        column.addView(space(12))
        // Contul Google: clar ce face și de ce merită.
        val account = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(14), px(16), px(16))
            background = rounded(card, px(18), line)
            isClickable = true
            setOnClickListener { startActivity(Intent(this@MainActivity, SignInActivity::class.java)) }
        }
        account.addView(label("CONTUL TĂU GOOGLE", 11f, muted, bold = true, mono = true))
        account.addView(label("Conectează-te cu contul tău Google →", 15f, text, bold = true))
        account.addView(label("Abonamentele și playlisturile tale, în mașină. Cu Premium, fără reclame. Se face o singură dată.", 13f, muted))
        column.addView(account)

        column.addView(space(16))
        grantButton = button("Dă acces la locație și viteză", primary = true) {
            requestPermissions(permissions, 1)
        }.also { column.addView(it) }
        grantSpace = space(10).also { column.addView(it) }
        column.addView(button("Ghid de pornire", primary = false) {
            startActivity(Intent(this, OnboardingActivity::class.java))
        })
        column.addView(space(10))

        // Versiune + actualizare + despre, la vedere.
        val ver = Updater.current(this)
        val update = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(14), px(16), px(16))
            background = rounded(card, px(18), line)
        }
        update.addView(label("VERSIUNEA $ver", 11f, muted, bold = true, mono = true))
        val status = label("Caută actualizări", 14f, text, bold = true)
        update.addView(status)
        var found: Updater.Release? = null
        update.isClickable = true
        update.setOnClickListener {
            val r = found
            if (r != null) { Updater.install(this, r) { status.text = it }; return@setOnClickListener }
            status.text = "Caut…"
            Updater.check { rel ->
                when {
                    rel == null -> status.text = "Nu pot verifica acum. Încearcă mai târziu."
                    Updater.isNewer(rel.version, ver) -> {
                        found = rel
                        status.text = "Versiune nouă: ${rel.version}. Atinge ca s-o instalezi →"
                        status.setTextColor(accent)
                    }
                    else -> status.text = "Ai ultima versiune ($ver) ✓"
                }
            }
        }
        column.addView(update)
        column.addView(space(10))
        // Player fără imagine în Android Auto (experimental, se poate opri oricând).
        val player = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(14), px(16), px(16))
            background = rounded(card, px(18), line)
            isClickable = true
        }
        player.addView(label("PLAYER ÎN MAȘINĂ · EXPERIMENTAL", 11f, muted, bold = true, mono = true))
        val playerState = label("", 14f, text, bold = true)
        player.addView(playerState)
        player.addView(label("În mers, pe ecranul mașinii: titlul și butoanele, fără imagine. Dacă aplicația dispare din Android Auto, oprește-l de aici.", 13f, muted))
        fun showPlayer() {
            val on = MediaBridge.carPlayerOn(this)
            playerState.text = if (on) "Pornit ✓" else "Oprit · atinge ca să-l pornești"
            playerState.setTextColor(if (on) accent else text)
        }
        showPlayer()
        player.setOnClickListener { MediaBridge.setCarPlayer(this, !MediaBridge.carPlayerOn(this)); showPlayer() }
        column.addView(player)
        column.addView(space(10))
        column.addView(button("Despre aplicație", primary = false) {
            startActivity(Intent(this, AboutActivity::class.java))
        })
        column.addView(space(16))
        // Mod test: doar pentru emulatorul de pe PC; ascuns, se pornește cu apăsare lungă pe „Made by”.
        testButton = label("", 13f, accent, bold = true, mono = true).apply { gravity = Gravity.CENTER }
            .also { column.addView(it) }
        testHint = label("", 12f, muted).apply { gravity = Gravity.CENTER }.also { column.addView(it) }
        column.addView(ui.madeBy(
            onClick = { startActivity(Intent(this, AboutActivity::class.java)) },
            onLongClick = {
                if (ParkingGuard.testMinutesLeft(this) > 0) ParkingGuard.stopTestMode(this)
                else ParkingGuard.startTestMode(this)
                refresh()
            },
        ))

        setContentView(FrameLayout(this).apply {
            addView(AuroraView(this@MainActivity), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(ScrollView(this@MainActivity).apply {
                isFillViewport = true
                addView(column)
            }, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        })
        if (savedInstanceState == null) animateIn()
    }

    /** La deschidere, totul urcă pe rând în ecran. */
    private fun animateIn() {
        for (i in 0 until column.childCount) {
            val v = column.getChildAt(i)
            if (v is HeroCarView) continue
            v.alpha = 0f
            v.translationY = px(24).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(80L + i * 45L).setDuration(450)
                .setInterpolator(android.view.animation.DecelerateInterpolator(2f)).start()
        }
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
        box.setOnClickListener {
            it.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).withEndAction {
                it.animate().scaleX(1f).scaleY(1f).setDuration(220)
                    .setInterpolator(android.view.animation.OvershootInterpolator(3f)).start()
            }.start()
            onClick()
        }
        box.addView(label(title.uppercase(), 11f, muted, bold = true, mono = true))
        return label("", 15f, text, bold = true).also { box.addView(it) }
    }

    override fun onResume() {
        super.onResume()
        refresh()
        ticker.post(nowTick)
        plateBox.removeAllViews()
        plateBox.addView(ui.plate(CarProfile.plate(this)), LinearLayout.LayoutParams(WRAP_CONTENT, px(54)))
        val owner = CarProfile.owner(this)
        val paint = CarProfile.paint(this).name
        ownerLabel.text = if (owner.isBlank()) "$paint · atinge ca să-ți pui numele" else "$owner · $paint"
        hero.refreshPaint()
    }

    override fun onPause() {
        ticker.removeCallbacks(nowTick)
        super.onPause()
    }

    private fun refreshNow() {
        val c = MediaBridge.controller()
        val meta = c?.metadata
        val title = meta?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE)
        if (c == null || title.isNullOrBlank()) { nowCard.visibility = View.GONE; return }
        nowCard.visibility = View.VISIBLE
        nowTitle.text = title
        val playing = c.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING
        nowSub.text = meta.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
            .ifBlank { if (playing) "Se aude în mașină" else "Pe pauză" }
        nowPlay.text = if (playing) "❚❚" else "▶"
        val art = meta.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART)
        if (art != null) nowArt.setImageBitmap(art) else nowArt.setImageResource(R.drawable.app_logo)
    }

    private fun openProfile() = startActivity(Intent(this, CarProfileActivity::class.java))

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
        readyLabel.text = if (location) "● GATA" else "● ACCES"
        readyLabel.setTextColor(if (location) ok else warn)
        readyLabel.background = rounded(Color.argb(40, Color.red(if (location) ok else warn),
            Color.green(if (location) ok else warn), Color.blue(if (location) ok else warn)), px(20), null)
        grantButton.visibility = if (location) View.GONE else View.VISIBLE
        grantSpace.visibility = grantButton.visibility

        val left = ParkingGuard.testMinutesLeft(this)
        testButton.visibility = if (left > 0) View.VISIBLE else View.GONE
        testHint.visibility = testButton.visibility
        testButton.text = "Mod test pornit · $left min"
        testHint.text = "Doar pentru emulatorul de pe PC. Apasă lung pe „Made by” ca să-l oprești."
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
