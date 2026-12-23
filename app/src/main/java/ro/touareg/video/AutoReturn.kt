package ro.touareg.video

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings

/**
 * Încearcă să readucă ecranul Exelis CarView în mașină după ce Android Auto l-a scos în mers.
 * Pornește doar după ce mașina a mers (≥5 km/h) și apoi a stat pe loc un minut (la semafor de obicei nu).
 * Android Auto rămâne cel care decide: dacă nu ești în P, nu arată nimic.
 */
object AutoReturn {
    @Volatile var carDisplay = -1
    @Volatile var visible = false
    private var sawMoving = false
    private var stillSince = 0L
    private var lastTry = 0L
    private var listening: LocationListener? = null

    fun allowed(context: Context) = Settings.canDrawOverlays(context)

    fun openPermission(context: Context) {
        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    @SuppressLint("MissingPermission")
    fun start(context: Context) {
        if (listening != null) return
        val l = LocationListener { onLocation(context.applicationContext, it) }
        try {
            context.getSystemService(LocationManager::class.java)
                .requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, l, Looper.getMainLooper())
            listening = l
        } catch (e: RuntimeException) {
            CarLog.add(context, "revenire automată: fără GPS (${e.javaClass.simpleName})")
        }
    }

    fun stop(context: Context) {
        listening?.let { context.getSystemService(LocationManager::class.java).removeUpdates(it) }
        listening = null
    }

    private fun onLocation(context: Context, location: Location) {
        if (!location.hasSpeed()) return
        val kmh = location.speed * 3.6f
        val now = SystemClock.elapsedRealtime()
        if (visible) { sawMoving = false; stillSince = 0L; return }
        if (kmh >= 5f) { sawMoving = true; stillSince = 0L; return }
        if (!sawMoving || kmh >= 1f) return
        if (stillSince == 0L) stillSince = now
        if (now - stillSince < 60_000 || now - lastTry < 120_000) return
        lastTry = now
        sawMoving = false
        bringBack(context)
    }

    private fun bringBack(context: Context) {
        val id = carDisplay
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(id)
        if (id < 0 || display == null) { CarLog.add(context, "revenire automată: ecranul mașinii nu mai există"); return }
        if (!allowed(context)) { CarLog.add(context, "revenire automată: lipsește permisiunea „peste alte aplicații”"); return }
        try {
            val opts = ActivityOptions.makeBasic().setLaunchDisplayId(id)
            context.startActivity(Intent(context, CarActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT), opts.toBundle())
            CarLog.add(context, "revenire automată: am cerut ecranul pe mașină ($id)")
        } catch (e: RuntimeException) {
            CarLog.add(context, "revenire automată refuzată: ${e.javaClass.simpleName} ${e.message?.take(80)}")
        }
    }
}
