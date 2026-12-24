package dev.namdev.charging.car.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import dev.namdev.charging.core.GeoPoint
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

fun Context.hasLocationPermission(): Boolean =
    checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

/**
 * The device's position: the phone's with Android Auto, the car's own on Android Automotive. Starts with the
 * last known fix, then updates every [intervalMs] or [minMetres], whichever comes later.
 *
 * It listens on every provider the device has, enabled or not, so fixes start arriving as soon as the driver
 * turns location on: registering only on the enabled ones would wait forever after that.
 */
@SuppressLint("MissingPermission") // Checked first; without it the flow ends at once.
fun Context.locationUpdates(intervalMs: Long = 10_000, minMetres: Float = 50f): Flow<GeoPoint> = callbackFlow {
    val manager = getSystemService(LocationManager::class.java)
    if (manager == null || !hasLocationPermission()) {
        close()
        return@callbackFlow
    }
    val providers = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
    }.filter { it in manager.allProviders }

    providers.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }?.let { trySend(it.toGeoPoint()) }
    val listener = LocationListener { trySend(it.toGeoPoint()) }
    try {
        providers.forEach { manager.requestLocationUpdates(it, intervalMs, minMetres, listener, Looper.getMainLooper()) }
    } catch (e: SecurityException) {
        Log.w("Locations", "Location permission was revoked", e)
        close()
    }
    awaitClose { manager.removeUpdates(listener) }
}.conflate()

private fun Location.toGeoPoint() = GeoPoint(latitude, longitude)

/** Whether the location setting is on, updated when the driver changes it. */
fun Context.locationEnabled(): Flow<Boolean> = callbackFlow {
    val manager = getSystemService(LocationManager::class.java)
    fun current() = manager != null && LocationManagerCompat.isLocationEnabled(manager)
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(current())
        }
    }
    val filter = IntentFilter(LocationManager.MODE_CHANGED_ACTION).apply { addAction(LocationManager.PROVIDERS_CHANGED_ACTION) }
    // System broadcasts still reach a receiver that is not exported.
    ContextCompat.registerReceiver(this@locationEnabled, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    trySend(current())
    awaitClose { unregisterReceiver(receiver) }
}.distinctUntilChanged()
