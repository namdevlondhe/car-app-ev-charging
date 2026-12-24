package dev.namdev.charging.core

/**
 * Reads an OpenStreetMap power value such as `50 kW`, `3.6kW`, `22 kW;11 kW`, `11000 W` or a bare `150`, and
 * returns the highest value in kilowatts. Bare numbers above 1000 are watts, as mappers write them; anything else
 * unreadable is null.
 */
public object Power {
    private val value = Regex("""(\d+(?:[.,]\d+)?)\s*(kw|w|mw)?""", RegexOption.IGNORE_CASE)

    public fun kilowatts(text: String?): Double? {
        if (text.isNullOrBlank()) return null
        return text.split(';', '/')
            .mapNotNull { part -> value.matchEntire(part.trim())?.let(::toKilowatts) }
            .maxOrNull()
    }

    private fun toKilowatts(match: MatchResult): Double {
        val number = match.groupValues[1].replace(',', '.').toDouble()
        return when (match.groupValues[2].lowercase()) {
            "kw" -> number
            "w" -> number / WATTS_PER_KILOWATT
            "mw" -> number * WATTS_PER_KILOWATT
            else -> if (number > WATTS_PER_KILOWATT) number / WATTS_PER_KILOWATT else number
        }
    }

    private const val WATTS_PER_KILOWATT = 1000.0
}
