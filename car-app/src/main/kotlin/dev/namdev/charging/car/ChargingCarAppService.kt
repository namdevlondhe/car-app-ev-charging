package dev.namdev.charging.car

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.validation.HostValidator
import dev.namdev.charging.car.platform.hasLocationPermission
import dev.namdev.charging.car.screens.NearbyScreen
import dev.namdev.charging.car.screens.PermissionScreen

/** The entry point the car's host binds to. */
class ChargingCarAppService : CarAppService() {
    /** Debug builds accept any host (the desktop head unit, emulators); release builds only Google's known hosts. */
    override fun createHostValidator(): HostValidator =
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext).addAllowedHosts(R.array.car_hosts_allowlist).build()
        }

    override fun onCreateSession(sessionInfo: SessionInfo): Session = ChargingSession()
}

class ChargingSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen =
        if (carContext.hasLocationPermission()) NearbyScreen(carContext, Mode.LIVE) else PermissionScreen(carContext)
}
