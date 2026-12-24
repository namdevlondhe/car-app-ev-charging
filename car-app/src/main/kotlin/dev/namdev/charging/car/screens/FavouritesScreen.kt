package dev.namdev.charging.car.screens

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import dev.namdev.charging.car.ChargingGraph
import dev.namdev.charging.core.Energy
import dev.namdev.charging.core.Geo
import dev.namdev.charging.core.GeoPoint
import dev.namdev.charging.core.StationText
import dev.namdev.charging.core.Units
import java.time.LocalDateTime

/** Saved stations, newest first. They are stored whole, so the list works without a network. */
class FavouritesScreen(
    carContext: CarContext,
    private val origin: GeoPoint?,
    private val energy: Energy,
    private val units: Units,
    private val now: () -> LocalDateTime = LocalDateTime::now,
) : Screen(carContext) {
    private val favourites = ChargingGraph.get(carContext).favourites

    override fun onGetTemplate(): Template {
        val items = ItemList.Builder().setNoItemsMessage("No saved chargers yet. Open one and choose Save.")
        favourites.stations.value.take(carContext.contentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)).forEach { station ->
            val sockets = StationText.sockets(station)
            items.addItem(
                Row.Builder()
                    .setTitle(station.title)
                    .addText(origin?.let { distanceText(Geo.distanceMetres(it, station.position), units, sockets) } ?: sockets)
                    .setOnClickListener { screenManager.push(StationScreen(carContext, station, origin, energy, units, now)) }
                    .build(),
            )
        }
        return ListTemplate.Builder().setSingleList(items.build()).header(carContext, HeaderSpec("Saved chargers")).build()
    }

    // Coming back from a station that was un-saved.
    init {
        lifecycle.addObserver(
            object : androidx.lifecycle.DefaultLifecycleObserver {
                override fun onStart(owner: androidx.lifecycle.LifecycleOwner) = invalidate()
            },
        )
    }
}
