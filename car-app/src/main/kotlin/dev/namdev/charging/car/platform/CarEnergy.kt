package dev.namdev.charging.car.platform

import android.util.Log
import androidx.car.app.CarContext
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarUnit
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.EnergyLevel
import androidx.car.app.versioning.CarAppApiLevels
import androidx.core.content.ContextCompat
import dev.namdev.charging.core.Energy
import dev.namdev.charging.core.Units
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** The car's energy and preferred distance unit, as the car reports them. */
data class CarEnergy(val energy: Energy, val units: Units?)

/**
 * EnergyLevel from the Car App Library's CarHardwareManager: the vehicle HAL on Android Automotive, the car's data
 * through Android Auto otherwise. Ends without a value if the host is older than car API 3, has no hardware
 * manager, or the permission (CAR_ENERGY on Android Automotive, CAR_FUEL with Android Auto) is missing.
 */
fun CarContext.energyUpdates(): Flow<CarEnergy> = callbackFlow {
    val info = if (carAppApiLevel >= CarAppApiLevels.LEVEL_3) {
        runCatching { getCarService(CarHardwareManager::class.java).carInfo }.getOrNull()
    } else {
        null
    }
    if (info == null) {
        close()
        return@callbackFlow
    }
    val listener = OnCarDataAvailableListener<EnergyLevel> { level -> trySend(level.toCarEnergy()) }
    try {
        info.addEnergyLevelListener(ContextCompat.getMainExecutor(this@energyUpdates), listener)
    } catch (e: SecurityException) {
        Log.i("CarEnergy", "No permission for the energy level", e)
        close()
        return@callbackFlow
    }
    awaitClose { info.removeEnergyLevelListener(listener) }
}

internal fun EnergyLevel.toCarEnergy() = CarEnergy(
    energy = Energy(
        rangeMetres = rangeRemainingMeters.valueOrNull()?.toDouble(),
        batteryPercent = batteryPercent.valueOrNull()?.toDouble(),
        low = energyIsLow.valueOrNull() == true,
    ),
    units = when (distanceDisplayUnit.valueOrNull()) {
        CarUnit.MILE -> Units.IMPERIAL
        CarUnit.KILOMETER, CarUnit.METER -> Units.METRIC
        else -> null
    },
)

private fun <T : Any> CarValue<T>.valueOrNull(): T? = if (status == CarValue.STATUS_SUCCESS) value else null
