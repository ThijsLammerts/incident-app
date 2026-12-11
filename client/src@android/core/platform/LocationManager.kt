package incident.client.core.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import com.google.android.gms.tasks.CancellationTokenSource
import kotlin.coroutines.resume
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine

object LocationManager {

    fun hasLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * The current location: a fresh fix, or a recent one (at most [MAX_LOCATION_AGE_MS] old).
     * The "last known location" is deliberately not used on its own: it can be hours old, e.g. from
     * before the user travelled, while a report needs the place where the user is now.
     */
    @Suppress("MissingPermission")
    suspend fun getCurrentLocation(context: Context): Result<Pair<Double, Double>> {
        if (!hasLocationPermission(context)) {
            return Result.failure(SecurityException("Location permission not granted"))
        }

        val client = LocationServices.getFusedLocationProviderClient(context)
        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setMaxUpdateAgeMillis(MAX_LOCATION_AGE_MS)
            .setDurationMillis(LOCATION_TIMEOUT_MS)
            .build()

        val location = suspendCancellableCoroutine<Location?> { continuation ->
            val cancellation = CancellationTokenSource()
            client.getCurrentLocation(request, cancellation.token)
                .addOnSuccessListener { continuation.resume(it) }
                .addOnFailureListener { continuation.resume(null) }
            continuation.invokeOnCancellation { cancellation.cancel() }
        }

        // null: no fix within LOCATION_TIMEOUT_MS, e.g. because location (GPS) is turned off
        return location?.let { Result.success(it.latitude to it.longitude) }
            ?: Result.failure(IllegalStateException("No location fix within $LOCATION_TIMEOUT_MS ms"))
    }

    private const val MAX_LOCATION_AGE_MS = 30_000L
    private const val LOCATION_TIMEOUT_MS = 15_000L

    //Observes location updates as a Flow
    @Suppress("MissingPermission")
    fun observeLocationUpdates(
        context: Context,
        interval: Long = 10000L
    ): Flow<Location> = callbackFlow {
        if (!hasLocationPermission(context)) {
            close(SecurityException("Location permission not granted"))
            return@callbackFlow
        }

        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            interval
        ).apply {
            setMinUpdateIntervalMillis(interval / 2)
        }.build()

        val locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { location ->
                    trySend(location)
                }
            }
        }

        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            locationCallback,
            Looper.getMainLooper()
        )

        awaitClose {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
    }
}