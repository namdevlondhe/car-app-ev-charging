package dev.namdev.charging.core

import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest

/** What the nearby list shows. */
public sealed interface NearbyState {
    /** No position yet. */
    public data object Locating : NearbyState

    /** A position, no stations yet. */
    public data object Loading : NearbyState

    public data class Ready(
        /** Where distances are measured from: the latest position, which may differ from where the data was fetched. */
        val origin: GeoPoint,
        val stations: List<NearbyStation>,
        /** Stations in the area before the filter. */
        val inArea: Int,
        val radiusMetres: Int,
        val energy: Energy,
        val filter: StationFilter,
        /** The source failed and this is the last result; [Stations.error] says why. */
        val stale: Boolean,
        val fetchedAtMs: Long,
    ) : NearbyState

    /** The source failed and nothing was cached. */
    public data class Failed(val error: Throwable) : NearbyState
}

/**
 * Turns the car's position, its energy and the driver's filter into the nearby list. A move only shows "loading"
 * before the first result; afterwards the old list stays up while the next one loads, so the car screen does not
 * blink. Distances follow every position update, even while the stations come from the cache.
 */
public class NearbyPresenter(
    scope: CoroutineScope,
    private val repository: StationRepository,
    locations: Flow<GeoPoint>,
    energy: Flow<Energy>,
    filter: Flow<StationFilter>,
    private val clock: () -> LocalDateTime,
    private val radiusMetres: Int = DEFAULT_RADIUS_METRES,
) {
    private val refreshes = MutableStateFlow(0)

    private sealed interface Load {
        data object Waiting : Load

        data class Done(val stations: Stations) : Load

        data class Failed(val error: Throwable) : Load
    }

    private var handledRefresh = 0

    /** The last stations fetched, kept on screen while the next ones load. */
    private var lastStations: Stations? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    private val loads: Flow<Pair<GeoPoint?, Load>> = combine(locations.distinctUntilChanged(), refreshes) { at, n -> at to n }
        .transformLatest<Pair<GeoPoint, Int>, Pair<GeoPoint?, Load>> { (at, refresh) ->
            emit(at to Load.Waiting)
            val load = try {
                Load.Done(repository.around(at, radiusMetres, refresh = refresh > handledRefresh))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Load.Failed(e)
            }
            handledRefresh = refresh
            emit(at to load)
        }
        .onStart { emit(null to Load.Waiting) }

    public val state: StateFlow<NearbyState> = combine(loads, filter, energy.onStart { emit(Energy()) }) { (at, load), f, e ->
        if (load is Load.Done) lastStations = load.stations
        val stations = lastStations
        when {
            at == null -> NearbyState.Locating
            load is Load.Failed ->
                stations?.let { ready(at, it.copy(stale = true, error = load.error), f, e) } ?: NearbyState.Failed(load.error)
            stations != null -> ready(at, stations, f, e)
            else -> NearbyState.Loading
        }
    }.stateIn(scope, SharingStarted.Eagerly, NearbyState.Locating)

    /** Fetches again even if the cache would do (the driver pressed refresh). */
    public fun refresh() {
        refreshes.value++
    }

    private fun ready(at: GeoPoint, stations: Stations, filter: StationFilter, energy: Energy) = NearbyState.Ready(
        origin = at,
        stations = NearbyRanking.rank(stations.stations, at, filter, energy, clock()),
        inArea = stations.stations.size,
        radiusMetres = stations.radiusMetres,
        energy = energy,
        filter = filter,
        stale = stations.stale,
        fetchedAtMs = stations.fetchedAtMs,
    )

    public companion object {
        public const val DEFAULT_RADIUS_METRES: Int = 5_000
    }
}
