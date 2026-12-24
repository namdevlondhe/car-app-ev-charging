package dev.namdev.charging.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Turns an Overpass API JSON response (`out center tags`) into stations. Nodes carry their position; ways and
 * relations carry a `center`. Stations only for bicycles or mopeds, and private ones, are left out.
 */
public object OsmStations {
    private val json = Json { ignoreUnknownKeys = true }

    public fun parse(text: String): List<Station> {
        val root = json.parseToJsonElement(text).jsonObject
        val elements = root["elements"]?.jsonArray ?: return emptyList()
        return elements.mapNotNull { element -> station(element.jsonObject) }
    }

    /** The ODbL notice Overpass sends with the data; show it wherever the data is shown. */
    public fun copyright(text: String): String? =
        json.parseToJsonElement(text).jsonObject["osm3s"]?.jsonObject?.get("copyright")?.jsonPrimitive?.contentOrNull

    internal fun station(element: JsonObject): Station? {
        val tags = element["tags"]?.jsonObject?.mapValues { it.value.jsonPrimitive.content } ?: return null
        if (tags["amenity"] != "charging_station" || !forCars(tags)) return null
        val access = access(tags["access"]) ?: return null
        val position = position(element) ?: return null
        val type = element["type"]?.jsonPrimitive?.content ?: return null
        val id = element["id"]?.jsonPrimitive?.content ?: return null
        return Station(
            id = "$type/$id",
            position = position,
            name = tags["name"],
            operator = tags["operator"],
            brand = tags["brand"],
            network = tags["network"],
            sockets = sockets(tags),
            capacity = tags["capacity"]?.toIntOrNull(),
            openingHours = tags["opening_hours"],
            fee = when (tags["fee"]) {
                "yes" -> true
                "no" -> false
                else -> null
            },
            access = access,
            address = address(tags),
        )
    }

    private fun position(element: JsonObject): GeoPoint? {
        val point = element["center"]?.jsonObject ?: element
        val latitude = point["lat"]?.jsonPrimitive?.doubleOrNull ?: return null
        val longitude = point["lon"]?.jsonPrimitive?.doubleOrNull ?: return null
        return GeoPoint(latitude, longitude)
    }

    /** One socket per connector family, summing counts across the family's keys and keeping the highest output. */
    private fun sockets(tags: Map<String, String>): List<Socket> = ConnectorType.entries.mapNotNull { type ->
        val keys = type.osmKeys.filter { key -> tags["socket:$key"].let { it != null && it != "no" && it != "0" } }
        if (keys.isEmpty()) return@mapNotNull null
        val count = keys.sumOf { key -> tags["socket:$key"]?.toIntOrNull() ?: 1 }
        val power = keys.mapNotNull { key -> Power.kilowatts(tags["socket:$key:output"]) }.maxOrNull()
        Socket(type, count, power)
    }

    // Many stations in cities are for e-bikes; `motorcar` decides when it is tagged.
    private fun forCars(tags: Map<String, String>): Boolean = when (tags["motorcar"]) {
        "yes", "designated" -> true
        "no" -> false
        else -> tags["bicycle"] !in setOf("yes", "designated") && tags["scooter"] != "yes" ||
            ConnectorType.entries.any { type -> type != ConnectorType.DOMESTIC && type.osmKeys.any { "socket:$it" in tags } }
    }

    private fun access(value: String?): Access? = when (value) {
        null, "yes", "public", "permissive" -> Access.PUBLIC
        "customers", "destination" -> Access.CUSTOMERS
        "permit", "delivery", "permissive_restricted" -> Access.RESTRICTED
        else -> null // private, no, unknown values
    }

    private fun address(tags: Map<String, String>): String? {
        val street = listOfNotNull(tags["addr:street"], tags["addr:housenumber"]).joinToString(" ").ifBlank { null }
        return listOfNotNull(street, tags["addr:city"]).joinToString(", ").ifBlank { null }
    }
}
