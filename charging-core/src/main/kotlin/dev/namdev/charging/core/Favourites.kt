package dev.namdev.charging.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Saved stations, kept whole so they show without a network. [persist] receives the encoded list after each
 * change; the app writes it to SharedPreferences.
 */
public class Favourites(initial: String? = null, private val persist: (String) -> Unit = {}) {
    private val _stations = MutableStateFlow(decode(initial))
    public val stations: StateFlow<List<Station>> = _stations.asStateFlow()

    public fun contains(id: String): Boolean = _stations.value.any { it.id == id }

    /** Adds [station] if it is not saved, removes it if it is. Returns true if it is now saved. */
    public fun toggle(station: Station): Boolean {
        var saved = false
        _stations.update { list ->
            if (list.any { it.id == station.id }) {
                list.filterNot { it.id == station.id }
            } else {
                saved = true
                listOf(station) + list
            }
        }
        persist(encode(_stations.value))
        return saved
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        val serializer = ListSerializer(Station.serializer())

        fun decode(text: String?): List<Station> = text?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }.orEmpty()

        fun encode(stations: List<Station>): String = json.encodeToString(serializer, stations)
    }
}
