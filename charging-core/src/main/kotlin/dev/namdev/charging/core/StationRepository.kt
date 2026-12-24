package dev.namdev.charging.core

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Where stations come from: the Overpass API, or the bundled demo snapshot. */
public fun interface StationSource {
    public suspend fun stationsAround(center: GeoPoint, radiusMetres: Int): List<Station>
}

/** A result, possibly from the cache after the source failed ([error] set, [stale] true). */
public data class Stations(
    val stations: List<Station>,
    val center: GeoPoint,
    val radiusMetres: Int,
    val fetchedAtMs: Long,
    val stale: Boolean = false,
    val error: Throwable? = null,
)

/**
 * Asks the source again only when the car has moved far enough or the data is old. The public Overpass servers
 * ask clients to keep queries few, and a car list does not need fresher data than every few minutes.
 */
public class StationRepository(
    private val source: StationSource,
    private val now: () -> Long,
    private val maxAgeMs: Long = DEFAULT_MAX_AGE_MS,
) {
    private val lock = Mutex()
    private var cached: Stations? = null

    /**
     * Stations within [radiusMetres] of [center]. Uses the cache while it is younger than [maxAgeMs] and [center]
     * is within a quarter of the radius from where it was fetched. If the source fails, returns the cache marked
     * stale, or throws when there is none. Pillars of one site are joined into one station ([Sites]).
     */
    public suspend fun around(center: GeoPoint, radiusMetres: Int, refresh: Boolean = false): Stations = lock.withLock {
        val last = cached
        if (!refresh && last != null && covers(last, center, radiusMetres)) return@withLock last
        try {
            Stations(Sites.merge(source.stationsAround(center, radiusMetres)), center, radiusMetres, now()).also { cached = it }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            last?.copy(stale = true, error = e) ?: throw e
        }
    }

    private fun covers(last: Stations, center: GeoPoint, radiusMetres: Int): Boolean =
        now() - last.fetchedAtMs < maxAgeMs &&
            last.radiusMetres >= radiusMetres &&
            Geo.distanceMetres(last.center, center) <= last.radiusMetres * MOVE_FRACTION

    public companion object {
        public const val DEFAULT_MAX_AGE_MS: Long = 10 * 60 * 1000L
        private const val MOVE_FRACTION = 0.25
    }
}
