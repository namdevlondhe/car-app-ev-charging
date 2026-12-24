package dev.namdev.charging.core

import java.util.Locale

/** Overpass QL for the charging stations within [radiusMetres] of [center], with tags and a center for ways. */
public data class OverpassQuery(val center: GeoPoint, val radiusMetres: Int, val timeoutSeconds: Int = DEFAULT_TIMEOUT_S) {
    init {
        require(radiusMetres in 1..MAX_RADIUS_METRES) { "radius must be 1..$MAX_RADIUS_METRES m, was $radiusMetres" }
    }

    public val text: String
        get() = String.format(
            Locale.ROOT,
            "[out:json][timeout:%d];nwr[\"amenity\"=\"charging_station\"](around:%d,%.5f,%.5f);out center tags;",
            timeoutSeconds,
            radiusMetres,
            center.latitude,
            center.longitude,
        )

    public companion object {
        public const val DEFAULT_TIMEOUT_S: Int = 25

        /** Overpass handles more, but a car list never needs it, and the public servers ask for small queries. */
        public const val MAX_RADIUS_METRES: Int = 50_000
    }
}
