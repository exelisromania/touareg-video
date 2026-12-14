package ro.touareg.video

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

class VideoSession : Session(), DefaultLifecycleObserver {

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreateScreen(intent: Intent): Screen {
        CarDisplay.attach(carContext)
        ParkingGuard.start(carContext)
        return VideoScreen(carContext)
    }

    override fun onDestroy(owner: LifecycleOwner) {
        ParkingGuard.stop(carContext)
        CarDisplay.detach(carContext)
        TouaregCarAppService.releaseLocation()
    }
}
