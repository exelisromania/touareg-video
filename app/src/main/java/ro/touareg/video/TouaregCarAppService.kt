package ro.touareg.video

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.ServiceInfo
import android.util.Log
import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

/**
 * Intrarea Android Auto. Ne declarăm aplicație de navigație: e singura
 * categorie care primește suprafața ecranului mașinii, pe care desenăm video-ul.
 *
 * ALLOW_ALL_HOSTS_VALIDATOR e în regulă pentru o aplicație personală instalată manual.
 */
class TouaregCarAppService : CarAppService() {

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onDestroy() {
        instance = null
        holdsLocation = false
        super.onDestroy()
    }

    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = VideoSession()

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                getString(R.string.notification_channel),
                NotificationManager.IMPORTANCE_LOW,
            )
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notification_text))
            .build()
    }

    companion object {
        private const val TAG = "TouaregCarApp"
        private const val CHANNEL = "speed"
        private const val NOTIFICATION_ID = 7
        private var instance: TouaregCarAppService? = null
        private var warned = false

        var holdsLocation = false
            private set

        /**
         * O aplicație afișată doar pe ecranul mașinii e „în fundal” pentru
         * Android, care nu-i mai dă poziția GPS. Un serviciu în prim-plan o
         * primește; Android îl poate refuza la început, așa că reîncercăm.
         */
        fun holdLocation() {
            val service = instance ?: return
            if (holdsLocation) return
            try {
                service.startForeground(
                    NOTIFICATION_ID,
                    service.notification(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                )
                holdsLocation = true
            } catch (e: RuntimeException) {
                if (!warned) Log.w(TAG, "încă nu am serviciu în prim-plan pentru GPS", e)
                warned = true
            }
        }

        fun releaseLocation() {
            instance?.stopForeground(STOP_FOREGROUND_REMOVE)
            holdsLocation = false
        }
    }
}
