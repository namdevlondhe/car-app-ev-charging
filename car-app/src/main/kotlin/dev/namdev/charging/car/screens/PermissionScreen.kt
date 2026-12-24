package dev.namdev.charging.car.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.ParkedOnlyOnClickListener
import androidx.car.app.model.Template
import dev.namdev.charging.car.Mode
import dev.namdev.charging.car.platform.hasLocationPermission

/**
 * Asks for location (and the car's energy level, where the app declares it). With Android Auto the system dialog
 * opens on the phone, so the button only works while parked. The demo area needs no permission.
 */
class PermissionScreen(carContext: CarContext) : Screen(carContext) {
    override fun onGetTemplate(): Template = MessageTemplate.Builder(
        "Allow location access to find chargers around the car. The car's battery level is used, if shared, " +
            "to tell which chargers are within range.",
    )
        .header(carContext, HeaderSpec("Find chargers", start = Action.APP_ICON))
        .addAction(
            Action.Builder()
                .setTitle("Allow")
                .setOnClickListener(ParkedOnlyOnClickListener.create { request() })
                .build(),
        )
        .addAction(Action.Builder().setTitle("Demo area").setOnClickListener { open(Mode.DEMO) }.build())
        .build()

    private fun request() {
        carContext.requestPermissions(requested()) { _, _ ->
            if (carContext.hasLocationPermission()) {
                open(Mode.LIVE)
            } else {
                CarToast.makeText(carContext, "Without location, try the demo area", CarToast.LENGTH_LONG).show()
            }
        }
    }

    private fun open(mode: Mode) {
        screenManager.push(NearbyScreen(carContext, mode))
        finish() // back from the list leaves the app instead of returning here
    }

    /** Location, plus whichever energy permission this build declares (CAR_ENERGY on AAOS, CAR_FUEL for Android Auto). */
    private fun requested(): List<String> {
        val declared = runCatching {
            carContext.packageManager.getPackageInfo(carContext.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions
        }.getOrNull().orEmpty().toSet()
        return listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION) +
            ENERGY.filter { it in declared }
    }

    private companion object {
        val ENERGY = listOf("android.car.permission.CAR_ENERGY", "com.google.android.gms.permission.CAR_FUEL")
    }
}
