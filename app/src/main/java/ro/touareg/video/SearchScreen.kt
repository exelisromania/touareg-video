package ro.touareg.video

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template

/** Tastatura mașinii, pentru căutare pe YouTube. */
class SearchScreen(
    carContext: CarContext,
    private val onQuery: (String) -> Unit,
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val callback = object : SearchTemplate.SearchCallback {
            override fun onSearchTextChanged(searchText: String) = Unit

            override fun onSearchSubmitted(searchText: String) {
                screenManager.pop()
                if (searchText.isNotBlank()) onQuery(searchText)
            }
        }
        return SearchTemplate.Builder(callback)
            .setHeaderAction(Action.BACK)
            .setSearchHint(carContext.getString(R.string.search_hint))
            .setShowKeyboardByDefault(true)
            .setItemList(ItemList.Builder().build())
            .build()
    }
}
