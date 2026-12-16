package ro.touareg.video

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.Gravity
import android.view.MotionEvent
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import kotlin.math.sin

/**
 * Touareg-ul tău, din poza ta, în mijlocul ecranului: se leagănă ușor în 3D,
 * iar cu degetul îl rotești stânga-dreapta; când lași, revine cu un mic arc.
 */
class HeroCarView(context: Context) : FrameLayout(context) {

    private val car = ImageView(context).apply {
        setImageResource(CarProfile.paint(context).image)
        scaleType = ImageView.ScaleType.FIT_CENTER
        adjustViewBounds = true
        contentDescription = "Touareg, glisează ca să-l rotești"
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private var dragAngle = 0f
    private var lastX = 0f
    private var dragging = false
    private var phase = 0f
    /** 0 → 1: mașina „intră” în scenă din stânga, apoi se aprinde lumina de sub ea. */
    private var enter = 0f
    private val entrance = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1_400
        startDelay = 250
        interpolator = android.view.animation.DecelerateInterpolator(2.4f)
        addUpdateListener { enter = it.animatedValue as Float; apply3d() }
    }

    private val sway = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
        duration = 7_000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            phase = it.animatedValue as Float
            apply3d()
        }
    }

    init {
        setWillNotDraw(false)
        clipChildren = false
        addView(car, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    /** Schimbă culoarea cu o mică „trecere”. */
    fun refreshPaint() {
        val res = CarProfile.paint(context).image
        car.animate().alpha(0f).setDuration(120).withEndAction {
            car.setImageResource(res)
            car.animate().alpha(1f).setDuration(220).start()
        }.start()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        car.cameraDistance = 9000 * resources.displayMetrics.density
        sway.start()
        entrance.start()
    }

    override fun onDetachedFromWindow() {
        sway.cancel()
        entrance.cancel()
        super.onDetachedFromWindow()
    }

    private fun apply3d() {
        val idle = if (dragging) 0f else 7f * sin(phase)
        car.rotationY = dragAngle + idle
        car.rotationX = if (dragging) 0f else 2f * sin(phase * 2)
        car.translationY = if (dragging) 0f else 4f * sin(phase * 2) * resources.displayMetrics.density
        car.translationX = -(1f - enter) * width * 1.1f
        car.alpha = (enter * 1.6f).coerceAtMost(1f)
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragging = true
                lastX = event.x
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                dragAngle = (dragAngle + (event.x - lastX) / width * 90f).coerceIn(-40f, 40f)
                lastX = event.x
                apply3d()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                ValueAnimator.ofFloat(dragAngle, 0f).apply {
                    duration = 700
                    interpolator = OvershootInterpolator(2.2f)
                    addUpdateListener { dragAngle = it.animatedValue as Float; apply3d() }
                    start()
                }
            }
        }
        return true
    }

    /** Lumina mov de sub mașină, care urmează rotirea. */
    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f + car.rotationY * width / 300f
        val cy = height * 0.80f
        val r = width * 0.48f
        // Lumina se aprinde la final cu un mic „flash”, apoi respiră ușor.
        val light = ((enter - 0.6f) / 0.4f).coerceIn(0f, 1f)
        val flash = if (light in 0.01f..0.99f) 1f + 0.6f * sin(light * Math.PI.toFloat()) else 1f
        val breathe = 0.85f + 0.15f * sin(phase * 3)
        val a = (150 * light * flash * breathe).toInt().coerceIn(0, 255)
        glow.shader = RadialGradient(
            cx, cy, r, intArrayOf(Color.argb(a, 166, 107, 255), Color.TRANSPARENT), null, Shader.TileMode.CLAMP,
        )
        canvas.save()
        canvas.scale(1f, 0.16f, cx, cy)
        canvas.drawCircle(cx, cy, r, glow)
        canvas.restore()
    }
}
