package ro.touareg.video

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

/**
 * Numărul de înmatriculare desenat ca plăcuța românească reală:
 * banda UE albastră cu cercul de stele și „RO”, județul, steagul tricolor, apoi restul.
 * Ex.: „B 666 GSP” → B ▮▮▮ 666 GSP. Lățimea se potrivește singură după înălțime.
 */
class PlateView(context: Context, number: String) : View(context) {

    private val raw = number.trim().uppercase()
    private val county: String
    private val rest: String

    init {
        val m = Regex("^([A-Z]{1,2})[\\s-]*(.*)$").find(raw)
        if (raw.isNotEmpty() && m != null && m.groupValues[2].firstOrNull()?.isDigit() == true) {
            county = m.groupValues[1]
            rest = m.groupValues[2].replace(Regex("\\s+"), " ")
        } else {
            county = ""
            rest = raw.ifEmpty { "+ NUMĂR" }
        }
        contentDescription = "Număr de înmatriculare ${raw.ifEmpty { "necompletat" }}"
    }

    private val ink = Color.parseColor("#111111")
    private val euBlue = Color.parseColor("#003399")
    private val star = Color.parseColor("#FFCC00")
    private val flag = intArrayOf(Color.parseColor("#002B7F"), Color.parseColor("#FCD116"), Color.parseColor("#CE1126"))

    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        letterSpacing = 0.04f
    }
    private val ro = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = ink }

    // Proporții după înălțimea plăcuței (h).
    private fun bandW(h: Float) = h * 0.40f
    private fun pad(h: Float) = h * 0.22f
    private fun flagW(h: Float) = h * 0.20f
    private fun gap(h: Float) = h * 0.14f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = MeasureSpec.getSize(heightMeasureSpec).toFloat().takeIf { it > 0 } ?: (46 * resources.displayMetrics.density)
        text.textSize = h * 0.70f
        var w = bandW(h) + pad(h) + text.measureText(rest) + pad(h)
        if (county.isNotEmpty()) w += text.measureText(county) + gap(h) * 2 + flagW(h)
        setMeasuredDimension(w.toInt() + 2, h.toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val w = width.toFloat()
        val r = h * 0.10f
        val border = h * 0.045f
        val outer = RectF(border / 2, border / 2, w - border / 2, h - border / 2)

        fill.color = Color.WHITE
        canvas.drawRoundRect(outer, r, r, fill)

        // Banda UE.
        val bw = bandW(h)
        val band = Path().apply {
            addRoundRect(RectF(outer.left, outer.top, outer.left + bw, outer.bottom),
                floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r), Path.Direction.CW)
        }
        fill.color = euBlue
        canvas.drawPath(band, fill)
        val cx = outer.left + bw / 2
        val cy = h * 0.34f
        val ringR = bw * 0.28f
        fill.color = star
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0)
            drawStar(canvas, cx + ringR * sin(a).toFloat(), cy - ringR * cos(a).toFloat(), bw * 0.055f)
        }
        ro.textSize = h * 0.27f
        canvas.drawText("RO", cx, h * 0.86f, ro)

        // Textul: JUDEȚ [steag] NUMĂR LITERE.
        text.textSize = h * 0.70f
        val fm = text.fontMetrics
        val baseline = h / 2 - (fm.ascent + fm.descent) / 2
        var x = outer.left + bw + pad(h)
        if (county.isNotEmpty()) {
            canvas.drawText(county, x, baseline, text)
            x += text.measureText(county) + gap(h)
            val fw = flagW(h)
            val fh = h * 0.42f
            val top = h / 2 - fh / 2
            for (i in 0..2) {
                fill.color = flag[i]
                canvas.drawRect(x + i * fw / 3, top, x + (i + 1) * fw / 3, top + fh, fill)
            }
            x += fw + gap(h)
        }
        canvas.drawText(rest, x, baseline, text)

        stroke.strokeWidth = border
        canvas.drawRoundRect(outer, r, r, stroke)
    }

    private fun drawStar(canvas: Canvas, x: Float, y: Float, size: Float) {
        val p = Path()
        for (i in 0 until 10) {
            val rad = if (i % 2 == 0) size else size * 0.42f
            val a = Math.toRadians(i * 36.0 - 90)
            val px = x + rad * cos(a).toFloat()
            val py = y + rad * sin(a).toFloat()
            if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
        canvas.drawPath(p, fill)
    }
}
