package dev.namdev.charging.core

/**
 * OpenStreetMap often maps every pillar of a charging site as its own station: six "Recharge Maridalsveien"
 * nodes within 16 m in the Oslo snapshot. A driver wants one row for the site, so stations with the same name and
 * operator that stand within [MERGE_METRES] of the first one found join into a single station. Nameless stations
 * are never joined: two unnamed chargers on one street may well be different car parks.
 */
public object Sites {
    public const val MERGE_METRES: Double = 80.0

    public fun merge(stations: List<Station>): List<Station> {
        val sites = mutableListOf<MutableList<Station>>()
        val byKey = mutableMapOf<String, MutableList<MutableList<Station>>>()
        for (station in stations.sortedWith(compareBy(Station::id))) {
            val key = key(station)
            val site = key?.let { byKey[it] }?.firstOrNull { Geo.distanceMetres(it.first().position, station.position) <= MERGE_METRES }
            if (site != null) {
                site += station
            } else {
                val created = mutableListOf(station)
                sites += created
                key?.let { byKey.getOrPut(it) { mutableListOf() } += created }
            }
        }
        return sites.map(::join)
    }

    private fun key(station: Station): String? {
        val name = (station.name ?: station.operator ?: station.brand)?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        return "$name|${station.operator?.trim()?.lowercase().orEmpty()}"
    }

    private fun join(members: List<Station>): Station {
        if (members.size == 1) return members.single()
        val first = members.first()
        val sockets = members.flatMap(Station::sockets).groupBy(Socket::type).map { (type, same) ->
            Socket(type, same.sumOf(Socket::count), same.mapNotNull(Socket::maxKilowatts).maxOrNull())
        }
        val capacity = if (members.any { it.capacity != null }) {
            members.sumOf { it.capacity ?: it.sockets.sumOf(Socket::count) }
        } else {
            null
        }
        return first.copy(
            position = GeoPoint(members.map { it.position.latitude }.average(), members.map { it.position.longitude }.average()),
            sockets = sockets.sortedBy { it.type.ordinal },
            capacity = capacity,
            openingHours = members.firstNotNullOfOrNull(Station::openingHours),
            fee = when {
                members.any { it.fee == true } -> true
                members.any { it.fee == false } -> false
                else -> null
            },
            operator = members.firstNotNullOfOrNull(Station::operator),
            brand = members.firstNotNullOfOrNull(Station::brand),
            network = members.firstNotNullOfOrNull(Station::network),
            address = members.firstNotNullOfOrNull(Station::address),
        )
    }
}
