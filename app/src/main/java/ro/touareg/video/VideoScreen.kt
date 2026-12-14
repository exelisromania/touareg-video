package ro.touareg.video

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.graphics.drawable.IconCompat

/**
 * Butoanele de pe ecranul mașinii. Video-ul de sub ele îl desenează [CarDisplay].
 */
class VideoScreen(carContext: CarContext) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val tv = CarDisplay.mode.tv
        val strip = ActionStrip.Builder()
            .addAction(action(R.drawable.ic_back) { CarDisplay.back() })
            .addAction(
                if (tv) action(R.drawable.ic_ok) { CarDisplay.ok() }
                else action(R.drawable.ic_search) { openSearch() }
            )
            .addAction(action(if (tv) R.drawable.ic_phone else R.drawable.ic_tv) {
                CarDisplay.switchMode()
                invalidate()
            })
            .addAction(action(R.drawable.ic_home) { CarDisplay.home() })
            .build()

        // Android Auto trimite glisările de pe ecran doar dacă șablonul are
        // butonul PAN și un listener setat.
        val side = ActionStrip.Builder()
            .addAction(Action.PAN)
            .addAction(action(R.drawable.ic_reload) { CarDisplay.reload() })
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(strip)
            .setMapActionStrip(side)
            .setPanModeListener { }
            .build()
    }

    private fun openSearch() {
        screenManager.push(SearchScreen(carContext) { query -> CarDisplay.search(query) })
    }

    private fun action(icon: Int, onClick: () -> Unit): Action =
        Action.Builder()
            .setIcon(CarIcon.Builder(IconCompat.createWithResource(carContext, icon)).build())
            .setOnClickListener(onClick)
            .build()
}
