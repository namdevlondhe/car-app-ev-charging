package dev.namdev.charging.mobile

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.namdev.charging.car.ChargingGraph
import dev.namdev.charging.car.platform.hasLocationPermission
import dev.namdev.charging.core.StationFilter

/** The phone side of the Android Auto app. */
class MainActivity : ComponentActivity() {
    private var locationAllowed by mutableStateOf(false)

    private val askLocation = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        locationAllowed = hasLocationPermission()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val graph = ChargingGraph.get(this)
        setContent {
            val saved by graph.favourites.stations.collectAsStateWithLifecycle()
            val filter by graph.filter.collectAsStateWithLifecycle()
            PhoneScreen(
                state = PhoneState(locationAllowed, saved, filter),
                onAllowLocation = {
                    askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                },
                onRemove = graph.favourites::toggle,
                onResetFilter = { graph.setFilter(StationFilter()) },
                onOpenCopyright = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(COPYRIGHT_URL))) },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        locationAllowed = hasLocationPermission() // may have changed in the car or in Settings
    }

    private companion object {
        const val COPYRIGHT_URL = "https://www.openstreetmap.org/copyright"
    }
}
