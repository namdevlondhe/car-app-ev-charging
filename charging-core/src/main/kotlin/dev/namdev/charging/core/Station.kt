package dev.namdev.charging.core

import kotlinx.serialization.Serializable

@Serializable
public data class GeoPoint(val latitude: Double, val longitude: Double)

/**
 * Connector families as a driver thinks of them. [osmKeys] are the OpenStreetMap `socket:*` keys that count as the
 * family; [dc] marks rapid chargers' plugs.
 */
public enum class ConnectorType(public val label: String, public val dc: Boolean, internal val osmKeys: List<String>) {
    CCS("CCS", dc = true, listOf("type2_combo", "type1_combo")),
    CHADEMO("CHAdeMO", dc = true, listOf("chademo")),
    TESLA("Tesla", dc = true, listOf("tesla_supercharger", "nacs", "tesla_supercharger_ccs")),
    TYPE2("Type 2", dc = false, listOf("type2", "type2_cable")),
    TYPE1("Type 1", dc = false, listOf("type1", "type1_cable")),
    DOMESTIC("Domestic", dc = false, listOf("schuko", "typee", "type3c", "bs1363", "cee_blue", "nema_5_15", "nema_5_20", "as3112")),
}

/** [count] plugs of one family; [maxKilowatts] is the highest output tagged for them, if any. */
@Serializable
public data class Socket(val type: ConnectorType, val count: Int, val maxKilowatts: Double? = null)

public enum class Access { PUBLIC, CUSTOMERS, RESTRICTED }

@Serializable
public data class Station(
    /** The OpenStreetMap element, for example `node/123`. */
    val id: String,
    val position: GeoPoint,
    val name: String? = null,
    val operator: String? = null,
    val brand: String? = null,
    val network: String? = null,
    val sockets: List<Socket> = emptyList(),
    /** How many vehicles can charge at once (`capacity`). */
    val capacity: Int? = null,
    /** The raw `opening_hours` value; [OpeningHours.parse] reads the common forms. */
    val openingHours: String? = null,
    /** True if charging costs money, false if it is free, null if not tagged. */
    val fee: Boolean? = null,
    val access: Access = Access.PUBLIC,
    val address: String? = null,
) {
    val title: String get() = name ?: brand ?: operator ?: network ?: "Charging station"

    /** Who runs it, when the title does not already say. */
    val subtitle: String? get() = listOfNotNull(operator, network, brand).distinct().firstOrNull { it != title && it !in title }

    val maxKilowatts: Double? get() = sockets.mapNotNull { it.maxKilowatts }.maxOrNull()

    val connectorTypes: Set<ConnectorType> get() = sockets.mapTo(mutableSetOf()) { it.type }

    public fun hasRapid(minKilowatts: Double = RAPID_KILOWATTS): Boolean = (maxKilowatts ?: 0.0) >= minKilowatts

    public companion object {
        /** Where "rapid" starts in most of Europe's charging maps. */
        public const val RAPID_KILOWATTS: Double = 50.0
    }
}
