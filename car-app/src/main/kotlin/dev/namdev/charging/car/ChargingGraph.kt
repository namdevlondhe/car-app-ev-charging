package dev.namdev.charging.car

import android.content.Context
import android.os.SystemClock
import dev.namdev.charging.core.Favourites
import dev.namdev.charging.core.GeoPoint
import dev.namdev.charging.core.Geo
import dev.namdev.charging.core.OsmStations
import dev.namdev.charging.core.Station
import dev.namdev.charging.core.StationFilter
import dev.namdev.charging.core.StationRepository
import dev.namdev.charging.core.StationSource
import dev.namdev.charging.data.OverpassSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Live data around the car, or the bundled Oslo snapshot at a fixed spot. */
enum class Mode { LIVE, DEMO }

/**
 * What the car screens and the phone screen share for the app's lifetime: the two repositories, the saved
 * stations and the filter, both kept in SharedPreferences.
 */
class ChargingGraph private constructor(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val live = StationRepository(OverpassSource(), now = SystemClock::elapsedRealtime)
    private val demo = StationRepository(DemoSource(context.applicationContext), now = SystemClock::elapsedRealtime)

    fun repository(mode: Mode): StationRepository = if (mode == Mode.LIVE) live else demo

    val favourites = Favourites(prefs.getString(KEY_FAVOURITES, null)) { prefs.edit().putString(KEY_FAVOURITES, it).apply() }

    private val _filter = MutableStateFlow(
        prefs.getString(KEY_FILTER, null)
            ?.let { runCatching { json.decodeFromString(StationFilter.serializer(), it) }.getOrNull() }
            ?: StationFilter(),
    )
    val filter: StateFlow<StationFilter> = _filter.asStateFlow()

    fun setFilter(filter: StationFilter) {
        _filter.value = filter
        prefs.edit().putString(KEY_FILTER, json.encodeToString(StationFilter.serializer(), filter)).apply()
    }

    companion object {
        /** Where the demo area puts the car: central Oslo, which the snapshot covers. */
        val DemoPosition = GeoPoint(59.9139, 10.7522)

        private const val PREFS = "charging"
        private const val KEY_FAVOURITES = "favourites"
        private const val KEY_FILTER = "filter"

        @Volatile
        private var instance: ChargingGraph? = null

        fun get(context: Context): ChargingGraph =
            instance ?: synchronized(this) { instance ?: ChargingGraph(context.applicationContext).also { instance = it } }

        /** Robolectric gives every test a new application; the next [get] builds the graph again from its prefs. */
        internal fun resetForTests() {
            instance = null
        }
    }
}

/** The Oslo snapshot (a real Overpass response from December 2026), filtered to the asked radius. */
class DemoSource(private val context: Context) : StationSource {
    private var stations: List<Station>? = null

    override suspend fun stationsAround(center: GeoPoint, radiusMetres: Int): List<Station> {
        val all = stations ?: withContext(Dispatchers.IO) {
            OsmStations.parse(context.assets.open(SNAPSHOT).bufferedReader().use { it.readText() })
        }.also { stations = it }
        return all.filter { Geo.distanceMetres(center, it.position) <= radiusMetres }
    }

    private companion object {
        const val SNAPSHOT = "overpass-oslo.json"
    }
}
