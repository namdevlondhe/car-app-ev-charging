package dev.namdev.charging.car

import dev.namdev.charging.core.OsmStations
import dev.namdev.charging.core.Sites
import dev.namdev.charging.core.Station
import org.robolectric.RuntimeEnvironment

/** The demo snapshot as the app reads it (from the car-app assets), with sites joined. */
object Oslo {
    val sites: List<Station> by lazy {
        val text = RuntimeEnvironment.getApplication().assets.open("overpass-oslo.json").bufferedReader().use { it.readText() }
        Sites.merge(OsmStations.parse(text))
    }

    fun site(name: String): Station = sites.single { it.name == name }
}
