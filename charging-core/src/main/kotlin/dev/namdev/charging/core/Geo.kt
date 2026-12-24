package dev.namdev.charging.core

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

public object Geo {
    private const val EARTH_RADIUS_METRES = 6_371_008.8
    private const val DEGREES_PER_POINT = 45.0
    private const val FULL_CIRCLE = 360.0
    private val compass = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

    /** Great-circle distance (haversine). */
    public fun distanceMetres(from: GeoPoint, to: GeoPoint): Double {
        val dLat = Math.toRadians(to.latitude - from.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val a = sin(dLat / 2).let { it * it } +
            cos(Math.toRadians(from.latitude)) * cos(Math.toRadians(to.latitude)) * sin(dLon / 2).let { it * it }
        return 2 * EARTH_RADIUS_METRES * asin(sqrt(a))
    }

    /** Initial bearing from [from] to [to], 0..360 degrees clockwise from north. */
    public fun bearingDegrees(from: GeoPoint, to: GeoPoint): Double {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + FULL_CIRCLE) % FULL_CIRCLE
    }

    public fun compassPoint(bearingDegrees: Double): String =
        compass[((bearingDegrees / DEGREES_PER_POINT).roundToInt()) % compass.size]
}
