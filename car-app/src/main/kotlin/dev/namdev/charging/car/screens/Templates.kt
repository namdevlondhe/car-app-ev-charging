package dev.namdev.charging.car.screens

import android.text.SpannableString
import android.text.Spanned
import androidx.annotation.DrawableRes
import androidx.car.app.CarContext
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Distance
import androidx.car.app.model.DistanceSpan
import androidx.car.app.versioning.CarAppApiLevels
import androidx.core.graphics.drawable.IconCompat
import dev.namdev.charging.core.Units
import java.util.Locale
import kotlin.math.round

internal fun CarContext.icon(@DrawableRes id: Int, tint: CarColor? = null): CarIcon =
    CarIcon.Builder(IconCompat.createWithResource(this, id)).also { builder -> tint?.let(builder::setTint) }.build()

/** How many rows the host allows in this kind of list while driving (car API 2+), or the classic six. */
internal fun CarContext.contentLimit(type: Int): Int = if (carAppApiLevel >= CarAppApiLevels.LEVEL_2) {
    getCarService(ConstraintManager::class.java).getContentLimit(type)
} else {
    DEFAULT_LIMIT
}

private const val DEFAULT_LIMIT = 6

/**
 * Text that starts with a distance the host formats and localises itself (a DistanceSpan), then [rest]:
 * `1.2 km · CCS 150 kW`.
 */
internal fun distanceText(metres: Double, units: Units, rest: String): CharSequence {
    val text = SpannableString("  · $rest")
    text.setSpan(DistanceSpan.create(distance(metres, units)), 0, 1, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
    return text
}

internal fun distance(metres: Double, units: Units): Distance = when (units) {
    // Hosts print metres as given ("940.4 m"): round to 10 m, and from 950 m on use kilometres, like StationText.
    Units.METRIC -> if (metres < SHORT_METRES) {
        Distance.create(round(metres / ROUND_METRES) * ROUND_METRES, Distance.UNIT_METERS)
    } else {
        Distance.create(metres / METRES_PER_KM, if (metres < TEN_KM) Distance.UNIT_KILOMETERS_P1 else Distance.UNIT_KILOMETERS)
    }
    Units.IMPERIAL -> (metres / METRES_PER_MILE).let { miles ->
        Distance.create(miles, if (miles < TEN) Distance.UNIT_MILES_P1 else Distance.UNIT_MILES)
    }
}

/** Without a unit from the car: miles where the road signs use them. */
internal fun localUnits(locale: Locale = Locale.getDefault()): Units =
    if (locale.country in setOf("US", "GB", "LR", "MM")) Units.IMPERIAL else Units.METRIC

private const val METRES_PER_KM = 1000.0
private const val SHORT_METRES = 950.0
private const val ROUND_METRES = 10.0
private const val TEN_KM = 10_000.0
private const val METRES_PER_MILE = 1609.344
private const val TEN = 10.0
