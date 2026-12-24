package dev.namdev.charging.core

object Fixtures {
    fun text(name: String): String = requireNotNull(javaClass.getResource("/$name")) { "missing $name" }.readText()

    /** A real Overpass response: charging stations within 4 km of central Oslo, December 2026 (© OpenStreetMap contributors, ODbL). */
    val oslo: List<Station> by lazy { OsmStations.parse(text("overpass-oslo.json")) }

    val osloCentre = GeoPoint(59.9139, 10.7522)
}
