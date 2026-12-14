package ro.touareg.video

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.car.app.CarContext
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.CarInfo
import androidx.car.app.hardware.info.Speed
import androidx.core.content.ContextCompat
import kotlin.math.abs

/**
 * Spune dacă mașina stă pe loc. Viteza vine întâi de la mașină, prin Android
 * Auto; dacă mașina nu o trimite, din GPS-ul telefonului. Fără nicio viteză,
 * video-ul rămâne blocat: mai bine așa decât să meargă în mers.
 */
object ParkingGuard {

    enum class State { PARKED, MOVING, UNKNOWN }

    const val CAR_SPEED = "com.google.android.gms.permission.CAR_SPEED"

    /** Sub atât, mașina e oprită. GPS-ul „tremură” pe loc, așa că are o marjă mai mare. */
    private const val CAR_STOPPED_KMH = 2f
    private const val GPS_STOPPED_KMH = 5f

    /** Cât timp trebuie să stea pe loc până pornește video-ul. */
    private const val SETTLE_MS = 2_000L

    /** O poziție GPS mai veche de atât nu mai contează. */
    private const val GPS_FRESH_MS = 10_000L
    private const val TICK_MS = 1_000L
    private const val TAG = "ParkingGuard"

    private val handler = Handler(Looper.getMainLooper())
    private var context: CarContext? = null
    private var carInfo: CarInfo? = null
    private var gpsOn = false

    private var carKmh: Float? = null
    private var gpsKmh: Float? = null
    private var gpsAt = 0L
    private var stillSince = 0L

    var state = State.UNKNOWN
        private set

    /** Chemat pe firul principal la fiecare schimbare de stare. */
    var onChange: ((State) -> Unit)? = null

    private val speedListener = OnCarDataAvailableListener<Speed> { speed ->
        val metresPerSecond =
            speed.displaySpeedMetersPerSecond.known() ?: speed.rawSpeedMetersPerSecond.known()
        carKmh = metresPerSecond?.let { abs(it) * 3.6f }
        evaluate()
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!location.hasSpeed()) return
            gpsKmh = location.speed * 3.6f
            gpsAt = SystemClock.elapsedRealtime()
            evaluate()
        }

        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    private val tick = object : Runnable {
        override fun run() {
            TouaregCarAppService.holdLocation()
            listen()
            evaluate()
            handler.postDelayed(this, TICK_MS)
        }
    }

    fun start(carContext: CarContext) {
        context = carContext
        val missing = listOf(CAR_SPEED, Manifest.permission.ACCESS_FINE_LOCATION)
            .filterNot { carContext.holds(it) }
        if (missing.isNotEmpty()) {
            try {
                carContext.requestPermissions(missing) { _, _ -> listen() }
            } catch (e: RuntimeException) {
                Log.w(TAG, "nu pot cere permisiunile din mașină", e)
            }
        }
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    fun stop(carContext: CarContext) {
        if (context !== carContext) return
        handler.removeCallbacks(tick)
        carInfo?.let { info -> safely { info.removeSpeedListener(speedListener) } }
        carInfo = null
        if (gpsOn) {
            carContext.getSystemService(LocationManager::class.java).removeUpdates(locationListener)
            gpsOn = false
        }
        context = null
        carKmh = null
        gpsKmh = null
        state = State.UNKNOWN
    }

    /** Pornește ce surse de viteză avem voie să folosim; se poate chema de mai multe ori. */
    @SuppressLint("MissingPermission")
    private fun listen() {
        val car = context ?: return
        if (carInfo == null && car.holds(CAR_SPEED)) {
            safely {
                val info = car.getCarService(CarHardwareManager::class.java).carInfo
                info.addSpeedListener(ContextCompat.getMainExecutor(car), speedListener)
                carInfo = info
            }
        }
        if (!gpsOn && car.holds(Manifest.permission.ACCESS_FINE_LOCATION)) {
            val manager = car.getSystemService(LocationManager::class.java)
            if (LocationManager.GPS_PROVIDER in manager.allProviders) {
                safely {
                    manager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER, TICK_MS, 0f, locationListener, Looper.getMainLooper()
                    )
                    gpsOn = true
                }
            }
        }
    }

    /** Modul test (pentru emulatorul DHU acasă): ignoră viteza până la ora salvată. */
    private const val PREFS = "touareg"
    private const val TEST_UNTIL = "testUntil"
    const val TEST_MINUTES = 15

    fun startTestMode(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(TEST_UNTIL, System.currentTimeMillis() + TEST_MINUTES * 60_000L).apply()
    }

    fun stopTestMode(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(TEST_UNTIL).apply()
    }

    /** Minutele rămase din modul test, sau 0. */
    fun testMinutesLeft(context: Context): Long {
        val until = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(TEST_UNTIL, 0L)
        val left = until - System.currentTimeMillis()
        return if (left > 0) (left + 59_999) / 60_000 else 0
    }

    private fun evaluate() {
        val now = SystemClock.elapsedRealtime()
        val testing = context?.let { testMinutesLeft(it) > 0 } == true
        val fromCar = carKmh
        val fromGps = gpsKmh?.takeIf { now - gpsAt < GPS_FRESH_MS }
        val still = when {
            fromCar != null -> fromCar < CAR_STOPPED_KMH
            fromGps != null -> fromGps < GPS_STOPPED_KMH
            else -> null
        }
        val next = if (testing) State.PARKED else when (still) {
            null -> State.UNKNOWN
            false -> State.MOVING
            true -> {
                if (stillSince == 0L) stillSince = now
                if (now - stillSince >= SETTLE_MS) State.PARKED else state.takeIf { it != State.UNKNOWN } ?: State.MOVING
            }
        }
        if (still != true) stillSince = 0L
        if (next != state) {
            Log.i(TAG, "stare: $next (mașină=$fromCar km/h, gps=$fromGps km/h)")
            state = next
            onChange?.invoke(next)
        }
    }

    /** Android Auto poate refuza oricare dintre acestea (versiune veche, permisiune lipsă). */
    private fun safely(call: () -> Unit) {
        try {
            call()
        } catch (e: RuntimeException) {
            Log.w(TAG, "sursă de viteză indisponibilă", e)
        }
    }

    private fun Context.holds(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun <T> CarValue<T>.known(): T? = value.takeIf { status == CarValue.STATUS_SUCCESS }
}
