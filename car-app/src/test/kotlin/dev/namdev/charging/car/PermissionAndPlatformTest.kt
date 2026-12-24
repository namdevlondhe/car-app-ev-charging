package dev.namdev.charging.car

import android.Manifest
import androidx.car.app.hardware.common.CarUnit
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.info.EnergyLevel
import androidx.car.app.model.Distance
import androidx.car.app.model.MessageTemplate
import androidx.car.app.testing.ScreenController
import androidx.lifecycle.Lifecycle
import dev.namdev.charging.car.platform.toCarEnergy
import dev.namdev.charging.car.screens.NearbyScreen
import dev.namdev.charging.car.screens.PermissionScreen
import dev.namdev.charging.car.screens.distance
import dev.namdev.charging.car.screens.localUnits
import dev.namdev.charging.core.Energy
import dev.namdev.charging.core.Units
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermissionAndPlatformTest {
    private val context = carContext()

    private fun permissionScreen() = PermissionScreen(context).also { ScreenController(it).moveToState(Lifecycle.State.STARTED) }

    @Test
    fun `allow asks for location, and a grant opens the live list`() {
        val screen = permissionScreen()
        (screen.onGetTemplate() as MessageTemplate).actions.first { it.title.text == "Allow" }.click()
        val request = context.lastPermissionRequestInfo!!
        assertTrue(Manifest.permission.ACCESS_FINE_LOCATION in request.permissionsRequested)

        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        request.listener.onRequestPermissionsResult(listOf(Manifest.permission.ACCESS_FINE_LOCATION), emptyList())
        assertTrue(context.screens.screensPushed.last() is NearbyScreen)
        assertTrue(screen in context.screens.screensRemoved)
    }

    @Test
    fun `the demo area needs no permission`() {
        (permissionScreen().onGetTemplate() as MessageTemplate).actions.first { it.title.text == "Demo area" }.click()
        assertTrue(context.screens.screensPushed.last() is NearbyScreen)
        assertEquals(null, context.lastPermissionRequestInfo)
    }

    @Test
    fun `energy level from the car, with its distance unit`() {
        fun <T : Any> ok(value: T) = CarValue(value, 0L, CarValue.STATUS_SUCCESS)
        val level = EnergyLevel.Builder()
            .setBatteryPercent(ok(42f))
            .setRangeRemainingMeters(ok(123_000f))
            .setEnergyIsLow(ok(false))
            .setDistanceDisplayUnit(ok(CarUnit.MILE))
            .build()
        assertEquals(Energy(rangeMetres = 123_000.0, batteryPercent = 42.0, low = false), level.toCarEnergy().energy)
        assertEquals(Units.IMPERIAL, level.toCarEnergy().units)

        val unknown = EnergyLevel.Builder().setRangeRemainingMeters(CarValue(0f, 0L, CarValue.STATUS_UNAVAILABLE)).build()
        assertEquals(Energy(), unknown.toCarEnergy().energy)
        assertEquals(null, unknown.toCarEnergy().units)
    }

    @Test
    fun `distances for the host to format`() {
        assertEquals(Distance.create(420.0, Distance.UNIT_METERS), distance(423.0, Units.METRIC))
        assertEquals(Distance.create(940.0, Distance.UNIT_METERS), distance(940.4, Units.METRIC))
        assertEquals(Distance.create(0.96, Distance.UNIT_KILOMETERS_P1), distance(960.0, Units.METRIC))
        assertEquals(Distance.create(1.234, Distance.UNIT_KILOMETERS_P1), distance(1_234.0, Units.METRIC))
        assertEquals(Distance.create(15.4, Distance.UNIT_KILOMETERS), distance(15_400.0, Units.METRIC))
        assertEquals(Distance.UNIT_MILES_P1, distance(1_609.344, Units.IMPERIAL).displayUnit)
        assertEquals(Units.IMPERIAL, localUnits(Locale.US))
        assertEquals(Units.METRIC, localUnits(Locale("nb", "NO")))
    }
}
