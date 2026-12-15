package ro.touareg.video

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import android.view.animation.LinearInterpolator

/**
 * Un mic ecran Android Auto desenat de noi, care arată în buclă unde să apeși:
 * „Versiune” de 10 ori, meniul ⋮ → „Setări pentru dezvoltatori”, apoi bifa
 * „Surse necunoscute”. Numărul scenei curente se vede jos.
 */
class TapDemoView(context: Context) : View(context) {

    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13 * d; color = ExelisUi.TEXT }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11 * d; color = ExelisUi.MUTED }
    private val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 15 * d; color = ExelisUi.TEXT; typeface = Typeface.DEFAULT_BOLD
    }
    private val rect = RectF()

    /** 0..3 pe toată bucla: 3 scene, câte o unitate fiecare. */
    private var t = 0f
    private val animator = ValueAnimator.ofFloat(0f, 3f).apply {
        duration = 12_000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedValue as Float; invalidate() }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); animator.start() }
    override fun onDetachedFromWindow() { animator.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        // Rama „telefonului”.
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#15111F")
        rect.set(0f, 0f, w, h)
        c.drawRoundRect(rect, 18 * d, 18 * d, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = d
        paint.color = ExelisUi.LINE
        c.drawRoundRect(rect, 18 * d, 18 * d, paint)

        val scene = t.toInt().coerceIn(0, 2)
        val p = t - scene // 0..1 în scena curentă
        val pad = 16 * d

        // Bara de sus a Android Auto.
        c.drawText(if (scene == 0) "Android Auto" else if (scene == 1) "Android Auto" else "Setări pentru dezvoltatori", pad, 30 * d, bold)
        drawDots(c, w - pad - 4 * d, 25 * d, scene == 1 && p < 0.45f)

        val rowH = 34 * d
        val top = 50 * d
        when (scene) {
            0 -> {
                row(c, "Setări generale", top, w, pad)
                row(c, "Despre", top + rowH, w, pad)
                row(c, "Versiune", top + rowH * 2, w, pad, highlight = true, sub = "13.x")
                // 10 apăsări în prima parte a scenei.
                val taps = (p / 0.7f * 10).toInt().coerceIn(0, 10)
                val within = (p / 0.07f) % 1f
                if (p < 0.7f) finger(c, w * 0.35f, top + rowH * 2 + rowH / 2, within)
                c.drawText(if (taps < 10) "× $taps" else "✓ Dezvoltator activat", w - pad - text.measureText(if (taps < 10) "× $taps" else "✓ Dezvoltator activat"),
                    top + rowH * 2 + rowH * 0.62f, if (taps < 10) bold.withColor(ExelisUi.ACCENT) else bold.withColor(ExelisUi.OK))
            }
            1 -> {
                row(c, "Setări generale", top, w, pad)
                row(c, "Despre", top + rowH, w, pad)
                if (p < 0.45f) {
                    finger(c, w - pad - 4 * d, 25 * d, (p / 0.15f) % 1f)
                } else {
                    // Meniul deschis, cu opțiunea care trebuie aleasă.
                    val mx = w * 0.38f
                    paint.style = Paint.Style.FILL
                    paint.color = Color.parseColor("#241C36")
                    rect.set(mx, 36 * d, w - 8 * d, 36 * d + rowH * 2)
                    c.drawRoundRect(rect, 10 * d, 10 * d, paint)
                    c.drawText("Ajutor", mx + 12 * d, 36 * d + rowH * 0.62f, text)
                    paint.color = Color.argb(60, 166, 107, 255)
                    rect.set(mx + 4 * d, 36 * d + rowH, w - 12 * d, 36 * d + rowH * 2 - 4 * d)
                    c.drawRoundRect(rect, 8 * d, 8 * d, paint)
                    c.drawText("Setări pentru dezvoltatori", mx + 12 * d, 36 * d + rowH * 1.62f, text)
                    if (p > 0.6f) finger(c, (mx + w) / 2, 36 * d + rowH * 1.5f, ((p - 0.6f) / 0.2f) % 1f)
                }
            }
            else -> {
                row(c, "Mod pentru dezvoltatori", top, w, pad)
                val checked = p > 0.5f
                row(c, "Surse necunoscute", top + rowH, w, pad, highlight = true)
                // Bifa.
                val bx = w - pad - 18 * d
                val by = top + rowH + rowH / 2
                paint.style = if (checked) Paint.Style.FILL else Paint.Style.STROKE
                paint.strokeWidth = 2 * d
                paint.color = if (checked) ExelisUi.ACCENT else ExelisUi.MUTED
                rect.set(bx - 9 * d, by - 9 * d, bx + 9 * d, by + 9 * d)
                c.drawRoundRect(rect, 4 * d, 4 * d, paint)
                if (checked) {
                    paint.style = Paint.Style.STROKE
                    paint.color = Color.WHITE
                    c.drawLine(bx - 5 * d, by, bx - 1 * d, by + 4 * d, paint)
                    c.drawLine(bx - 1 * d, by + 4 * d, bx + 6 * d, by - 5 * d, paint)
                }
                row(c, "Afișează notificările", top + rowH * 2, w, pad)
                if (p < 0.6f) finger(c, bx, by, ((p - 0.2f).coerceAtLeast(0f) / 0.3f).coerceAtMost(1f))
                if (checked) c.drawText("✓ Gata", pad, h - 14 * d, bold.withColor(ExelisUi.OK))
            }
        }
        // Scena curentă, jos.
        val label = listOf("1 · Apasă „Versiune” de 10 ori", "2 · ⋮ → Setări pentru dezvoltatori", "3 · Bifează „Surse necunoscute”")[scene]
        if (!(scene == 2 && p > 0.5f)) c.drawText(label, pad, h - 14 * d, small)
    }

    private fun Paint.withColor(color: Int) = Paint(this).apply { this.color = color }

    private fun row(c: Canvas, label: String, y: Float, w: Float, pad: Float, highlight: Boolean = false, sub: String? = null) {
        if (highlight) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(40, 166, 107, 255)
            rect.set(8 * d, y + 2 * d, w - 8 * d, y + 32 * d)
            c.drawRoundRect(rect, 8 * d, 8 * d, paint)
        }
        c.drawText(label, pad, y + 21 * d, text)
        if (sub != null) c.drawText(sub, pad + text.measureText(label) + 8 * d, y + 21 * d, small)
    }

    private fun drawDots(c: Canvas, x: Float, y: Float, active: Boolean) {
        paint.style = Paint.Style.FILL
        paint.color = if (active) ExelisUi.ACCENT else ExelisUi.TEXT
        for (i in -1..1) c.drawCircle(x, y + i * 5 * d, 1.8f * d, paint)
    }

    /** Degetul: un cerc care apasă, cu undă care se lărgește. */
    private fun finger(c: Canvas, x: Float, y: Float, phase: Float) {
        val press = if (phase < 0.5f) phase * 2 else (1 - phase) * 2
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2 * d
        paint.color = Color.argb((140 * (1 - phase)).toInt(), 166, 107, 255)
        c.drawCircle(x, y, (10 + 18 * phase) * d, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(200, 244, 243, 248)
        c.drawCircle(x, y, (11 - 3 * press) * d, paint)
    }
}
