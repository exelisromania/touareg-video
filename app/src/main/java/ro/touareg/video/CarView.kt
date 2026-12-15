package ro.touareg.video

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Un SUV desenat în 3D, din linii luminoase, care se rotește singur.
 * Tragi cu degetul stânga-dreapta ca să-l învârți tu; după ce lași, își reia rotirea.
 * Modelul e desenat de noi (forme simple), nu e o machetă oficială a mașinii.
 */
class CarView(context: Context) : View(context) {

    private val accent = Color.parseColor("#A66BFF")

    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7f
        strokeCap = Paint.Cap.ROUND
        color = accent
        alpha = 110
        maskFilter = BlurMaskFilter(10f, BlurMaskFilter.Blur.NORMAL)
    }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#E9DDFF")
    }
    private val floor = Paint(Paint.ANTI_ALIAS_FLAG)

    private var angle = 0.6f
    private var lastX = 0f
    private var dragging = false

    private val spin = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 16_000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        var previous = 0f
        addUpdateListener {
            val now = it.animatedValue as Float
            var step = now - previous
            if (step < 0) step += 1f
            previous = now
            if (!dragging) {
                angle += step * (2 * Math.PI).toFloat()
                invalidate()
            }
        }
    }

    init {
        // Strălucirea (BlurMaskFilter) se desenează doar în modul software.
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        contentDescription = "Touareg 3D, glisează ca să-l rotești"
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        spin.start()
    }

    override fun onDetachedFromWindow() {
        spin.cancel()
        super.onDetachedFromWindow()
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
                angle += (event.x - lastX) / width * 4f
                lastX = event.x
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height * 0.62f
        val scale = min(width / 6.2f, height / 3.4f)

        // Umbra/lumina de sub mașină.
        floor.shader = RadialGradient(
            cx, cy + scale * 0.05f, scale * 3f,
            intArrayOf(Color.argb(120, 166, 107, 255), Color.TRANSPARENT), null, Shader.TileMode.CLAMP,
        )
        canvas.save()
        canvas.scale(1f, 0.22f, cx, cy)
        canvas.drawCircle(cx, cy, scale * 3f, floor)
        canvas.restore()

        val ca = cos(angle)
        val sa = sin(angle)
        val tilt = 0.32f
        val ct = cos(tilt)
        val st = sin(tilt)
        val projected = FloatArray(VERTICES.size / 3 * 2)
        for (i in 0 until VERTICES.size / 3) {
            val x = VERTICES[i * 3]
            val y = VERTICES[i * 3 + 1] - 0.8f
            val z = VERTICES[i * 3 + 2]
            // Rotire în jurul axei verticale, apoi înclinare spre cameră.
            val rx = x * ca + z * sa
            val rz = -x * sa + z * ca
            val ry = y * ct - rz * st
            val rz2 = y * st + rz * ct
            val depth = 9f / (9f + rz2)
            projected[i * 2] = cx + rx * scale * depth
            projected[i * 2 + 1] = cy - (ry + 0.8f * ct) * scale * depth
        }
        for (paint in arrayOf(glow, line)) {
            var e = 0
            while (e < EDGES.size) {
                val a = EDGES[e]
                val b = EDGES[e + 1]
                canvas.drawLine(projected[a * 2], projected[a * 2 + 1], projected[b * 2], projected[b * 2 + 1], paint)
                e += 2
            }
        }
    }

    companion object {
        /** Puncte (x lungime, y înălțime, z lățime), în metri aproximativi. */
        private val VERTICES: FloatArray
        private val EDGES: IntArray

        init {
            val v = mutableListOf<Float>()
            val e = mutableListOf<Int>()
            fun point(x: Float, y: Float, z: Float): Int {
                v += x; v += y; v += z
                return v.size / 3 - 1
            }
            fun loop(points: List<Int>) {
                for (i in points.indices) { e += points[i]; e += points[(i + 1) % points.size] }
            }
            fun join(a: List<Int>, b: List<Int>) {
                for (i in a.indices) { e += a[i]; e += b[i] }
            }

            // Caroseria: profil lateral (spate jos → față jos → capotă → parbriz → plafon → hayon).
            val profile = listOf(
                -2.45f to 0.40f, 2.40f to 0.40f, 2.48f to 0.72f, 2.30f to 1.00f,
                1.15f to 1.08f, 0.20f to 1.66f, -2.05f to 1.68f, -2.42f to 1.20f,
            )
            val left = profile.map { (x, y) -> point(x, y, -0.97f) }
            val right = profile.map { (x, y) -> point(x, y, 0.97f) }
            loop(left); loop(right); join(left, right)

            // Geamurile laterale și stâlpii.
            for (z in floatArrayOf(-0.975f, 0.975f)) {
                val w = listOf(point(1.0f, 1.12f, z), point(0.18f, 1.58f, z), point(-1.95f, 1.60f, z), point(-2.22f, 1.18f, z))
                loop(w)
                e += point(-0.6f, 1.14f, z); e += point(-0.6f, 1.59f, z)
                // Linia de sub geamuri.
                e += point(2.30f, 0.98f, z); e += point(-2.42f, 1.10f, z)
            }

            // Faruri și stopuri.
            for (z in floatArrayOf(-1f, 1f)) {
                e += point(2.46f, 0.80f, 0.92f * z); e += point(2.40f, 0.86f, 0.45f * z)
                e += point(-2.44f, 1.05f, 0.92f * z); e += point(-2.44f, 1.05f, 0.40f * z)
            }

            // Roțile.
            val segments = 14
            for (wx in floatArrayOf(-1.45f, 1.55f)) {
                for (z in floatArrayOf(-1.0f, 1.0f)) {
                    val ring = (0 until segments).map {
                        val t = it * 2 * Math.PI / segments
                        point(wx + 0.40f * cos(t).toFloat(), 0.40f + 0.40f * sin(t).toFloat(), z)
                    }
                    loop(ring)
                    val hub = (0 until segments step 2).map {
                        val t = it * 2 * Math.PI / segments
                        point(wx + 0.22f * cos(t).toFloat(), 0.40f + 0.22f * sin(t).toFloat(), z)
                    }
                    loop(hub)
                }
            }
            VERTICES = v.toFloatArray()
            EDGES = e.toIntArray()
        }
    }
}
