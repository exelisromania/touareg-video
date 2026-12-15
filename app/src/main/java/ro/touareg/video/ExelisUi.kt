package ro.touareg.video

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Piesele de interfață comune, în stilul Exelis. */
class ExelisUi(private val context: Context) {

    companion object {
        val BG = Color.parseColor("#0E0B16")
        val CARD = Color.parseColor("#1A1526")
        val LINE = Color.parseColor("#2E2542")
        val TEXT = Color.parseColor("#F4F3F8")
        val MUTED = Color.parseColor("#A9A3BC")
        val ACCENT = Color.parseColor("#A66BFF")
        val OK = Color.parseColor("#34D399")
        val WARN = Color.parseColor("#F5B44A")

        const val PLATE = "B 666 GSP"
        const val OWNER = "Radu Andrei"

        private const val GEARHEAD = "com.google.android.projection.gearhead"

        /**
         * Deschide setările Android Auto. Pe telefoanele fără iconiță Android Auto
         * (Android 10+) asta e singura cale rapidă; dacă nu merge, cade pe pagina aplicației.
         */
        fun openAndroidAuto(context: Context) {
            val tries = listOf(
                Intent().setComponent(ComponentName(GEARHEAD, "$GEARHEAD.companion.settings.DefaultSettingsActivity")),
                context.packageManager.getLaunchIntentForPackage(GEARHEAD),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$GEARHEAD")),
                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$GEARHEAD")),
            )
            for (intent in tries) {
                if (intent == null) continue
                try {
                    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return
                } catch (_: ActivityNotFoundException) {
                } catch (_: SecurityException) {
                }
            }
        }
    }

    private val dp = context.resources.displayMetrics.density
    fun px(v: Int) = (v * dp).toInt()

    fun label(value: String, size: Float, color: Int, bold: Boolean = false, mono: Boolean = false) =
        TextView(context).apply {
            text = value
            textSize = size
            setTextColor(color)
            typeface = Typeface.create(if (mono) Typeface.MONOSPACE else Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            setPadding(0, px(3), 0, px(3))
            setLineSpacing(0f, 1.15f)
        }

    fun button(title: String, primary: Boolean, onClick: () -> Unit) = TextView(context).apply {
        text = title
        textSize = 15f
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (primary) Color.WHITE else ACCENT)
        background = if (primary) rounded(ACCENT, px(14), null) else rounded(Color.TRANSPARENT, px(14), ACCENT)
        minHeight = px(52)
        setPadding(px(16), px(14), px(16), px(14))
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    }

    fun rounded(fill: Int, radius: Int, stroke: Int?, strokeWidth: Int = 1) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = radius.toFloat()
        if (stroke != null) setStroke(px(strokeWidth), stroke)
    }

    fun space(height: Int) = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, px(height))
    }

    fun card() = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(px(18), px(16), px(18), px(16))
        background = rounded(CARD, px(18), LINE)
    }

    /** Numărul de înmatriculare, ca pe plăcuța românească: banda UE albastră cu „RO”. */
    fun plate(number: String = PLATE): LinearLayout {
        val plate = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(Color.WHITE, px(6), Color.parseColor("#111111"), 2)
            setPadding(px(2), px(2), px(14), px(2))
            gravity = Gravity.CENTER_VERTICAL
        }
        val band = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#003399"))
                cornerRadii = FloatArray(8) { i -> if (i == 0 || i == 1 || i == 6 || i == 7) px(4).toFloat() else 0f }
            }
            setPadding(px(6), px(4), px(6), px(4))
        }
        band.addView(TextView(context).apply {
            text = "★"
            textSize = 10f
            setTextColor(Color.parseColor("#FFCC00"))
            gravity = Gravity.CENTER
        })
        band.addView(TextView(context).apply {
            text = "RO"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })
        plate.addView(band, LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT))
        plate.addView(TextView(context).apply {
            text = number
            textSize = 24f
            letterSpacing = 0.06f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor("#111111"))
            setPadding(px(12), px(2), 0, px(2))
        })
        return plate
    }

    /** „MADE BY EXELIS CODE” cu semnul Exelis, pentru josul ecranelor. */
    fun madeBy(onLongClick: (() -> Unit)? = null, onClick: (() -> Unit)? = null) = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(0, px(10), 0, px(6))
        addView(ImageView(context).apply { setImageResource(R.drawable.ic_exelis_mark) },
            LinearLayout.LayoutParams(px(33), px(20)))
        addView(label("MADE BY EXELIS CODE", 11f, MUTED, bold = true, mono = true).apply {
            letterSpacing = 0.12f
            setPadding(px(10), 0, 0, 0)
        })
        if (onClick != null) setOnClickListener { onClick() }
        if (onLongClick != null) setOnLongClickListener { onLongClick(); true }
    }
}
