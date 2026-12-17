package ro.touareg.video

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Caută pe GitHub ultima versiune publicată și o instalează. Repo-ul de
 * actualizări conține doar fișierele .apk, nu și codul.
 */
object Updater {
    private const val BASE = "https://raw.githubusercontent.com/exelisromania/touareg-video-updates/main/"
    private const val LATEST = BASE + "latest.json"

    data class Release(val version: String, val apkUrl: String)

    fun current(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"

    /** Cere ultima versiune; răspunsul vine pe firul principal (null = n-am putut afla). */
    fun check(onResult: (Release?) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        thread {
            val r = try {
                val c = URL(LATEST).openConnection() as HttpURLConnection
                c.connectTimeout = 10_000; c.readTimeout = 10_000
                c.useCaches = false
                if (c.responseCode != 200) null else {
                    val json = JSONObject(c.inputStream.bufferedReader().readText())
                    Release(json.getString("version"), BASE + json.getString("apk"))
                }
            } catch (_: Exception) { null }
            main.post { onResult(r) }
        }
    }

    fun isNewer(remote: String, local: String): Boolean {
        val a = remote.split('.').map { it.toIntOrNull() ?: 0 }
        val b = local.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Descarcă și pornește instalarea; Android cere confirmarea utilizatorului. */
    fun install(activity: Activity, release: Release, onProgress: (String) -> Unit) {
        if (!activity.packageManager.canRequestPackageInstalls()) {
            onProgress("Permite instalarea din această aplicație, apoi apasă din nou.")
            activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + activity.packageName)))
            return
        }
        val main = Handler(Looper.getMainLooper())
        onProgress("Se descarcă ${release.version}…")
        thread {
            try {
                val file = File(activity.cacheDir, "update.apk")
                URL(release.apkUrl).openStream().use { input -> file.outputStream().use { input.copyTo(it) } }
                val installer = activity.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                val id = installer.createSession(params)
                installer.openSession(id).use { s ->
                    s.openWrite("app.apk", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out) }; s.fsync(out) }
                    val intent = Intent(activity, InstallReceiver::class.java)
                    val pi = PendingIntent.getBroadcast(activity, id, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                    s.commit(pi.intentSender)
                }
                main.post { onProgress("Confirmă instalarea pe ecran.") }
            } catch (e: Exception) {
                main.post { onProgress("Nu s-a putut descărca. Încearcă din nou.") }
            }
        }
    }

    class InstallReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                @Suppress("DEPRECATION")
                (intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))?.let {
                    context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }
}
