package dev.namdev.charging.core

import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

public enum class Units { METRIC, IMPERIAL }

/** The words the car and phone screens show for a station. Plain strings, so they are tested on the JVM. */
public object StationText {
    private const val METRES_PER_MILE = 1609.344
    private const val METRES_PER_KM = 1000.0
    private const val FEW = 10.0
    private const val SHORT_METRES = 950.0
    private const val SUMMARY_FAMILIES = 2
    private const val MARKER_CHARS = 3
    private const val ROUND_METRES = 10

    /** The most powerful families first: `CCS 250 kW · CHAdeMO 62 kW`, then `+1` for any more. */
    public fun sockets(station: Station): String {
        if (station.sockets.isEmpty()) return "Connectors not mapped"
        val sorted = station.sockets.sortedByDescending { it.maxKilowatts ?: 0.0 }
        val shown = sorted.take(SUMMARY_FAMILIES).joinToString(" · ") { socket ->
            socket.maxKilowatts?.let { "${socket.type.label} ${power(it)}" } ?: socket.type.label
        }
        val more = sorted.size - SUMMARY_FAMILIES
        return if (more > 0) "$shown · +$more" else shown
    }

    /** One line per family: `CCS: 18 × 250 kW`. */
    public fun socketLines(station: Station): List<String> = station.sockets
        .sortedByDescending { it.maxKilowatts ?: 0.0 }
        .map { socket -> "${socket.type.label}: ${socket.count} × ${socket.maxKilowatts?.let(::power) ?: "power not mapped"}" }

    public fun power(kilowatts: Double): String =
        if (kilowatts < FEW && kilowatts % 1.0 != 0.0) String.format(Locale.ROOT, "%.1f kW", kilowatts) else "${kilowatts.roundToInt()} kW"

    /** Up to three characters for the map marker: the top output in kW. */
    public fun markerLabel(station: Station): String {
        val kw = station.maxKilowatts ?: return "?"
        return if (kw < FEW && kw % 1.0 != 0.0) String.format(Locale.ROOT, "%.1f", kw) else kw.roundToInt().toString().take(MARKER_CHARS)
    }

    public fun hours(station: Station, at: LocalDateTime): String {
        val hours = OpeningHours.parse(station.openingHours)
            ?: return station.openingHours?.let { "Hours: $it" } ?: "Opening hours not mapped"
        if (hours == OpeningHours.Always) return "Open 24/7"
        if (!hours.isOpen(at)) return "Closed now"
        val closes = hours.closesAt(at) ?: return "Open now"
        val time = String.format(Locale.ROOT, "%02d:%02d", closes.hour, closes.minute)
        return if (closes.toLocalDate() == at.toLocalDate()) {
            "Open until $time"
        } else {
            "Open until ${closes.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} $time"
        }
    }

    public fun reach(reach: Reach): String? = when (reach) {
        Reach.EASY -> "Within range"
        Reach.TIGHT -> "Little range left on arrival"
        Reach.OUT_OF_RANGE -> "Beyond the remaining range"
        Reach.UNKNOWN -> null
    }

    public fun distance(metres: Double, units: Units): String = when (units) {
        Units.METRIC -> when {
            metres < SHORT_METRES -> "${(metres / ROUND_METRES).roundToInt() * ROUND_METRES} m"
            metres < FEW * METRES_PER_KM -> String.format(Locale.ROOT, "%.1f km", metres / METRES_PER_KM)
            else -> "${(metres / METRES_PER_KM).roundToInt()} km"
        }
        Units.IMPERIAL -> (metres / METRES_PER_MILE).let { miles ->
            if (miles < FEW) String.format(Locale.ROOT, "%.1f mi", miles) else "${miles.roundToInt()} mi"
        }
    }

    /** Fee and access, for the detail screen: `Paid · Customers only`. */
    public fun terms(station: Station): String? = listOfNotNull(
        when (station.fee) {
            true -> "Paid"
            false -> "Free"
            null -> null
        },
        when (station.access) {
            Access.PUBLIC -> null
            Access.CUSTOMERS -> "Customers only"
            Access.RESTRICTED -> "Permit needed"
        },
    ).joinToString(" · ").ifEmpty { null }

    /** `Rapid only · CCS, Type 2 · Open now`, or `All chargers`. */
    public fun filter(filter: StationFilter): String = listOfNotNull(
        "Rapid only".takeIf { filter.rapidOnly },
        filter.connectors.sortedBy { it.ordinal }.joinToString(", ") { it.label }.ifEmpty { null },
        "Open now".takeIf { filter.openNow },
    ).joinToString(" · ").ifEmpty { "All chargers" }

    public const val ATTRIBUTION: String = "Data © OpenStreetMap contributors"
}
