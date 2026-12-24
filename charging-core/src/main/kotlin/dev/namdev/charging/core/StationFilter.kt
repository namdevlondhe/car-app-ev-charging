package dev.namdev.charging.core

import java.time.LocalDateTime
import kotlinx.serialization.Serializable

/** What the driver asked to see. An empty [connectors] set means any connector. */
@Serializable
public data class StationFilter(
    val connectors: Set<ConnectorType> = emptySet(),
    val rapidOnly: Boolean = false,
    val openNow: Boolean = false,
) {
    /** True if [station] passes. Unknown opening hours pass "open now": most such stations are open around the clock. */
    public fun accepts(station: Station, at: LocalDateTime): Boolean {
        if (connectors.isNotEmpty() && station.connectorTypes.none { it in connectors }) return false
        if (rapidOnly && !station.hasRapid()) return false
        if (openNow && OpeningHours.parse(station.openingHours)?.isOpen(at) == false) return false
        return true
    }

    public val isDefault: Boolean get() = this == StationFilter()
}
