package com.justasage.reallywake.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.justasage.reallywake.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.runBlocking

/**
 * Pure-AOSP geofence watcher. Listens to GPS + NETWORK providers via
 * [LocationManager] and emits a [GeofenceEvent] on the in-process [events]
 * flow when the device crosses the configured radius in the configured
 * direction. No Google Play Services, no fused provider — F-Droid clean.
 */
class GeofenceForegroundService : Service() {

    data class GeofenceEvent(
        val ruleId: String,
        val triggered: Boolean,
        val reason: String? = null,
    )

    companion object {
        private const val CHANNEL_ID = "rw_geofence"
        private const val NOTIF_ID = 9091

        const val EXTRA_RULE_ID = "ruleId"
        const val EXTRA_LAT = "lat"
        const val EXTRA_LNG = "lng"
        const val EXTRA_RADIUS = "radius"
        const val EXTRA_ENTER = "enter"

        private val _events = MutableSharedFlow<GeofenceEvent>(extraBufferCapacity = 16)
        val events = _events.asSharedFlow()

        suspend fun publish(e: GeofenceEvent) = _events.emit(e)

        fun start(
            ctx: Context,
            ruleId: String,
            lat: Double,
            lng: Double,
            radiusM: Float,
            mustEnter: Boolean,
        ) {
            val intent = Intent(ctx, GeofenceForegroundService::class.java)
                .putExtra(EXTRA_RULE_ID, ruleId)
                .putExtra(EXTRA_LAT, lat)
                .putExtra(EXTRA_LNG, lng)
                .putExtra(EXTRA_RADIUS, radiusM)
                .putExtra(EXTRA_ENTER, mustEnter)
            ContextCompat.startForegroundService(ctx, intent)
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, GeofenceForegroundService::class.java))
        }
    }

    private lateinit var lm: LocationManager
    private val listeners = mutableListOf<LocationListener>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        lm = getSystemService(LOCATION_SERVICE) as LocationManager
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf(); return START_NOT_STICKY
        }
        val ruleId = intent.getStringExtra(EXTRA_RULE_ID) ?: run {
            stopSelf(); return START_NOT_STICKY
        }
        val lat = intent.getDoubleExtra(EXTRA_LAT, 0.0)
        val lng = intent.getDoubleExtra(EXTRA_LNG, 0.0)
        val radius = intent.getFloatExtra(EXTRA_RADIUS, 50f)
        val enter = intent.getBooleanExtra(EXTRA_ENTER, true)

        startInForeground(lat, lng, radius, enter)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            runBlocking { publish(GeofenceEvent(ruleId, false, "ACCESS_FINE_LOCATION not granted")) }
            stopSelf(); return START_NOT_STICKY
        }

        val listener = LocationListener { loc -> handle(loc, ruleId, lat, lng, radius, enter) }
        listeners += listener

        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter {
                runCatching { lm.isProviderEnabled(it) }.getOrDefault(false)
            }
            .forEach { provider ->
                runCatching {
                    lm.requestLocationUpdates(
                        provider,
                        /* minTimeMs = */ 3000L,
                        /* minDistanceM = */ 2f,
                        listener,
                    )
                }
            }

        return START_STICKY
    }

    private fun handle(
        loc: Location,
        ruleId: String,
        lat: Double,
        lng: Double,
        radius: Float,
        mustEnter: Boolean,
    ) {
        val out = FloatArray(1)
        Location.distanceBetween(loc.latitude, loc.longitude, lat, lng, out)
        val inside = out[0] <= radius
        if (inside == mustEnter) {
            runBlocking { publish(GeofenceEvent(ruleId, true)) }
            stopSelf()
        }
    }

    private fun startInForeground(lat: Double, lng: Double, radius: Float, enter: Boolean) {
        val title = if (enter) "Walk to your dismiss point" else "Leave the configured zone"
        val text = "%.5f, %.5f  ±%.0fm".format(lat, lng, radius)
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_geofence)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Geofence",
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }
    }

    override fun onDestroy() {
        listeners.forEach { runCatching { lm.removeUpdates(it) } }
        listeners.clear()
        super.onDestroy()
    }
}
