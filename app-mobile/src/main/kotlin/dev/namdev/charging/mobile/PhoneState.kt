package dev.namdev.charging.mobile

import dev.namdev.charging.core.Station
import dev.namdev.charging.core.StationFilter

/** What the phone screen shows: the permission, the saved chargers (newest first) and the car's filter. */
data class PhoneState(val locationAllowed: Boolean, val saved: List<Station>, val filter: StationFilter)
