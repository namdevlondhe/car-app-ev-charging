package dev.namdev.charging.core

import java.time.LocalDateTime

/**
 * Whether the car gets there on its remaining range. Straight-line distance times [NearbyRanking.ROAD_FACTOR]
 * estimates the road distance; [TIGHT] means it arrives with less than the reserve left.
 */
public enum class Reach { EASY, TIGHT, OUT_OF_RANGE, UNKNOWN }

public data class NearbyStation(
    val station: Station,
    val distanceMetres: Double,
    val bearingDegrees: Double,
    val reach: Reach,
    /** Null when the opening hours are not tagged or not understood. */
    val openNow: Boolean?,
)

/** The car's energy, from the Car App Library's EnergyLevel. Null fields were not reported. */
public data class Energy(val rangeMetres: Double? = null, val batteryPercent: Double? = null, val low: Boolean = false)

public object NearbyRanking {
    /** Roads are longer than the straight line; 1.3 is a common planning factor for towns and A-roads. */
    public const val ROAD_FACTOR: Double = 1.3

    /** Arriving with less than this left counts as tight. */
    public const val RESERVE_METRES: Double = 10_000.0

    /** Filters, measures and sorts [stations] by distance from [from], nearest first. */
    public fun rank(
        stations: List<Station>,
        from: GeoPoint,
        filter: StationFilter,
        energy: Energy,
        at: LocalDateTime,
    ): List<NearbyStation> = stations
        .filter { filter.accepts(it, at) }
        .map { station ->
            val distance = Geo.distanceMetres(from, station.position)
            NearbyStation(
                station = station,
                distanceMetres = distance,
                bearingDegrees = Geo.bearingDegrees(from, station.position),
                reach = reach(distance, energy.rangeMetres),
                openNow = OpeningHours.parse(station.openingHours)?.isOpen(at),
            )
        }
        .sortedWith(compareBy({ it.distanceMetres }, { it.station.id }))

    public fun reach(distanceMetres: Double, rangeMetres: Double?): Reach {
        val range = rangeMetres ?: return Reach.UNKNOWN
        val road = distanceMetres * ROAD_FACTOR
        return when {
            road <= range - RESERVE_METRES -> Reach.EASY
            road <= range -> Reach.TIGHT
            else -> Reach.OUT_OF_RANGE
        }
    }
}
