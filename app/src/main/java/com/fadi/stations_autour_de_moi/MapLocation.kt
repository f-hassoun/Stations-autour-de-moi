package com.fadi.stations_autour_de_moi

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import androidx.lifecycle.compose.LifecycleStartEffect

internal sealed interface MapLocation {
    data object PermissionRequired : MapLocation
    data object Searching : MapLocation
    data object Unavailable : MapLocation
    data class Available(val latitude: Double, val longitude: Double) : MapLocation
}

internal class MapLocationControls(
    val location: MapLocation,
    val requestPermission: () -> Unit,
    val openLocationSettings: () -> Unit,
)

@Composable
internal fun rememberMapLocation(): MapLocationControls {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var access by remember(context) { mutableStateOf(context.locationAccess()) }
    var requested by rememberSaveable { mutableStateOf(false) }
    var location by remember { mutableStateOf<MapLocation>(MapLocation.Searching) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        access = context.locationAccess()
    }

    val requestSystemPermission = {
        requested = true
        launcher.launch(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION))
    }

    LaunchedEffect(Unit) {
        if (access == LocationAccess.None && !requested) requestSystemPermission()
    }

    LifecycleStartEffect(context) {
        access = context.locationAccess()
        onStopOrDispose {}
    }

    LifecycleStartEffect(context, access) {
        val stopUpdates = if (access == LocationAccess.None) {
            null
        } else {
            context.observeLocation(access) { location = it }
        }
        onStopOrDispose { stopUpdates?.invoke() }
    }

    return MapLocationControls(
        location = if (access == LocationAccess.None) MapLocation.PermissionRequired else location,
        requestPermission = {
            val canAskAgain = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, ACCESS_COARSE_LOCATION)
            } == true
            if (requested && !canAskAgain) {
                val packageUri = Uri.fromParts("package", context.packageName, null)
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri))
            } else {
                requestSystemPermission()
            }
        },
        openLocationSettings = {
            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        },
    )
}

private enum class LocationAccess { None, Approximate, Precise }

private fun Context.locationAccess(): LocationAccess = when {
    ContextCompat.checkSelfPermission(this, ACCESS_FINE_LOCATION) == PERMISSION_GRANTED ->
        LocationAccess.Precise
    ContextCompat.checkSelfPermission(this, ACCESS_COARSE_LOCATION) == PERMISSION_GRANTED ->
        LocationAccess.Approximate
    else -> LocationAccess.None
}

// The activity checks permission before registering. Android can revoke it while registering.
@SuppressLint("MissingPermission")
private fun Context.observeLocation(
    access: LocationAccess,
    onLocation: (MapLocation) -> Unit,
): () -> Unit {
    val manager = getSystemService(LocationManager::class.java)
    val request = LocationRequestCompat.Builder(1_000L).build()
    val listener = LocationListenerCompat { location: Location ->
        onLocation(MapLocation.Available(location.latitude, location.longitude))
    }
    val providers = buildList {
        if (access == LocationAccess.Precise) add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
    }
    var activeProvider: String? = null

    fun updateProvider() {
        val provider = if (LocationManagerCompat.isLocationEnabled(manager)) {
            providers.firstOrNull { it in manager.allProviders && manager.isProviderEnabled(it) }
        } else {
            null
        }
        if (provider != null && provider == activeProvider) return

        manager.removeUpdates(listener)
        activeProvider = null
        if (provider == null) {
            onLocation(MapLocation.Unavailable)
            return
        }

        try {
            LocationManagerCompat.requestLocationUpdates(
                manager, provider, request, ContextCompat.getMainExecutor(this), listener,
            )
            activeProvider = provider
            onLocation(MapLocation.Searching)
        } catch (_: SecurityException) {
            onLocation(MapLocation.PermissionRequired)
        } catch (_: IllegalArgumentException) {
            onLocation(MapLocation.Unavailable)
        }
    }

    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = updateProvider()
    }
    val providerChanges = IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION).apply {
        addAction(LocationManager.MODE_CHANGED_ACTION)
    }
    ContextCompat.registerReceiver(this, receiver, providerChanges, ContextCompat.RECEIVER_NOT_EXPORTED)
    updateProvider()

    return {
        unregisterReceiver(receiver)
        manager.removeUpdates(listener)
    }
}
