package ro.touareg.video

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.sin

/** Fundal Exelis animat: două pete de lumină mov care plutesc încet. */
class AuroraView(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = 0f
    private val anim = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
        duration = 18_000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedValue as Float; invalidate() }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        c.drawColor(ExelisUi.BG)
        val w = width.toFloat()
        val h = height.toFloat()
        blob(c, w * (0.25f + 0.15f * sin(t)), h * (0.18f + 0.06f * cos(t)), w * 0.9f, Color.argb(70, 166, 107, 255))
        blob(c, w * (0.8f + 0.12f * cos(t * 2)), h * (0.62f + 0.08f * sin(t)), w * 0.8f, Color.argb(45, 110, 70, 220))
    }

    private fun blob(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        paint.shader = RadialGradient(x, y, r, intArrayOf(color, Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, paint)
    }
}
