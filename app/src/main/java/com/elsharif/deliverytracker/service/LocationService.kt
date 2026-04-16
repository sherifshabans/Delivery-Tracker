package com.elsharif.deliverytracker.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.elsharif.deliverytracker.MainActivity
import com.elsharif.deliverytracker.R
import com.elsharif.deliverytracker.data.repository.LocationRepository
import com.elsharif.deliverytracker.domain.model.LocationPoint
import com.elsharif.deliverytracker.domain.model.TransportMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * LocationService
 *
 * Foreground service that keeps GPS tracking alive in the background.
 * Each GPS fix is broadcast via [LocalBroadcastManager] with action
 * [ACTION_LOCATION_UPDATE]. [MapViewModel] registers a receiver and
 * converts the extras back into a [LocationPoint].
 */
class LocationService : Service() {

    companion object {
        const val ACTION_START_TRACKING  = "com.elsharif.deliverytracker.START_TRACKING"
        const val ACTION_STOP_TRACKING   = "com.elsharif.deliverytracker.STOP_TRACKING"
        const val ACTION_LOCATION_UPDATE = "com.elsharif.deliverytracker.LOCATION_UPDATE"

        const val EXTRA_LATITUDE         = "lat"
        const val EXTRA_LONGITUDE        = "lng"
        const val EXTRA_ALTITUDE         = "alt"
        const val EXTRA_SPEED_KMH        = "speed"
        const val EXTRA_BEARING          = "bearing"
        const val EXTRA_ACCURACY         = "accuracy"
        const val EXTRA_TRANSPORT_MODE   = "transport_mode"
        const val EXTRA_TIMESTAMP_MS     = "timestamp_ms"

        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID     = "gps_tracking_channel"
        private const val CHANNEL_NAME   = "GPS Tracking"
    }

    private lateinit var repository: LocationRepository
    private val serviceScope  = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var trackingJob: Job? = null
    private var currentMode   = TransportMode.WALKING

    override fun onCreate() {
        super.onCreate()
        repository = LocationRepository(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_TRACKING -> stopTracking()
            else                 -> startTracking()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    // ── Tracking logic ────────────────────────────────────────────────────────

    private fun startTracking() {
        if (trackingJob?.isActive == true) return
        promoteForeground()
        trackingJob = serviceScope.launch {
            repository.locationFlow()
                .onEach { point -> broadcastLocation(point) }
                .catch { /* GPS errors are transient; keep service alive */ }
                .collect {}
        }
    }

    private fun stopTracking() {
        trackingJob?.cancel()
        trackingJob = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // ── Foreground notification ───────────────────────────────────────────────

    private fun promoteForeground() {
        val notification = buildNotification("Acquiring GPS…")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, LocationService::class.java).apply { action = ACTION_STOP_TRACKING },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("GPS Tracker")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_location_pin)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(R.drawable.ic_stop, "Stop", stopIntent)
            .build()
    }

    private fun updateNotificationText(point: LocationPoint) {
        val text = "${currentMode.icon}  ${currentMode.label}  ·  ${"%.1f".format(point.speedKmh)} km/h"
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW).apply {
                description         = "Live GPS tracking status"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    // ── Broadcast ─────────────────────────────────────────────────────────────

    private fun broadcastLocation(point: LocationPoint) {
        val rawMode = TransportMode.fromSpeedKmh(point.speedKmh)
        currentMode = repository.resolveTransportMode(rawMode)

        serviceScope.launch(Dispatchers.Main) { updateNotificationText(point) }

        val intent = Intent(ACTION_LOCATION_UPDATE).apply {
            putExtra(EXTRA_LATITUDE,       point.latLng.latitude)
            putExtra(EXTRA_LONGITUDE,      point.latLng.longitude)
            putExtra(EXTRA_ALTITUDE,       point.latLng.altitude)
            putExtra(EXTRA_SPEED_KMH,      point.speedKmh)
            putExtra(EXTRA_BEARING,        point.bearingDeg)
            putExtra(EXTRA_ACCURACY,       point.accuracyM)
            putExtra(EXTRA_TRANSPORT_MODE, currentMode.name)
            putExtra(EXTRA_TIMESTAMP_MS,   point.timestampMs)
        }
        LocalBroadcastManager.getInstance(applicationContext).sendBroadcast(intent)
    }
}
