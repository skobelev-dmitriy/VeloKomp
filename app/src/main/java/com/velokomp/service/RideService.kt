package com.velokomp.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.velokomp.MainActivity
import com.velokomp.R
import com.velokomp.VeloApp
import com.velokomp.data.Fmt
import com.velokomp.data.LiveRide
import com.velokomp.widget.RideWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** App-wide view of the recording, read by the UI and the widget. */
object RideSession {
    internal val live = MutableStateFlow(LiveRide())
    val state: StateFlow<LiveRide> = live

    /** Id of the ride that was just finished and saved; the UI opens its summary. */
    val justFinished = MutableStateFlow<Long?>(null)
}

/**
 * Foreground service that records GPS while the phone is locked or the app is in the background.
 * It never touches audio focus, so music from other apps keeps playing.
 */
class RideService : Service(), LocationListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tracker: RideTracker? = null
    private var tickJob: Job? = null
    private lateinit var lm: LocationManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        lm = getSystemService(LocationManager::class.java)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startRide()
            ACTION_PAUSE -> tracker?.setManualPause(true)
            ACTION_RESUME -> tracker?.setManualPause(false)
            ACTION_STOP -> stopRide()
            else -> if (tracker == null) stopSelf()
        }
        tracker?.let { RideSession.live.value = it.state.value }
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startRide() {
        if (tracker != null) return
        // Whatever was left from an earlier ride is gone: a new ride always starts from zero.
        RideSession.live.value = LiveRide()
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) { stopSelf(); return }

        ServiceCompat.startForeground(
            this, NOTIF_ID, buildNotification(LiveRide(recording = true)),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
        )

        val t = RideTracker(VeloApp.instance.settings.prefs.value.autoPause)
        tracker = t
        running = true
        t.start(System.currentTimeMillis())
        RideSession.justFinished.value = null
        RideSession.live.value = t.state.value

        lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper())

        tickJob = scope.launch {
            var n = 0
            while (isActive) {
                delay(1000)
                t.tick(System.currentTimeMillis())
                val s = t.state.value
                RideSession.live.value = s
                if (n % 15 == 14) autosave(t)
                if (n % 5 == 0) {
                    getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(s))
                    RideWidget.updateAll(this@RideService)
                }
                n++
            }
        }
        RideWidget.updateAll(this)
    }

    private fun stopRide() {
        val t = tracker ?: run {
            // Nothing is recording here (e.g. the system restarted the service): clear any stale state.
            RideSession.live.value = LiveRide()
            running = false
            RideWidget.updateAll(this)
            stopSelf()
            return
        }
        tracker = null
        running = false
        tickJob?.cancel()
        lm.removeUpdates(this)
        val ride = t.finish(System.currentTimeMillis())
        RideSession.live.value = LiveRide()
        liveFile(this).delete()
        // Very short accidental starts are not worth keeping.
        if (keep(ride)) {
            VeloApp.instance.store.save(ride)
            RideSession.justFinished.value = ride.id
        } else {
            RideSession.justFinished.value = -1L
        }
        RideWidget.updateAll(this)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onLocationChanged(location: Location) {
        val t = tracker ?: return
        t.onLocation(location)
        RideSession.live.value = t.state.value
    }

    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}

    /** Writes the ride so far to disk, so it survives if Android kills the app mid-ride. */
    private fun autosave(t: RideTracker) {
        runCatching {
            val f = liveFile(this)
            val tmp = java.io.File(f.parentFile, "live_ride.tmp")
            tmp.writeText(t.snapshot(System.currentTimeMillis()).toJson(true).toString())
            tmp.renameTo(f)
        }
    }

    override fun onDestroy() {
        // Destroyed without a Stop (system or swipe-away): keep what was recorded.
        tracker?.let { t ->
            tracker = null
            val ride = t.finish(System.currentTimeMillis())
            if (keep(ride)) VeloApp.instance.store.save(ride)
            liveFile(this).delete()
        }
        running = false
        RideSession.live.value = LiveRide()
        RideWidget.updateAll(this)
        lm.removeUpdates(this)
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        val ch = NotificationChannel(CHANNEL, "Запись заезда", NotificationManager.IMPORTANCE_LOW).apply {
            setShowBadge(false)
            setSound(null, null)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    private fun buildNotification(s: LiveRide): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val status = when {
            s.manualPause -> "Пауза"
            s.autoPaused -> "Автопауза"
            !s.hasFix -> "Ищу GPS…"
            else -> "${Fmt.kmhFromMps(s.speedMps)} км/ч"
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_bike)
            .setContentTitle("${Fmt.km(s.distanceM)} км · ${Fmt.duration(s.movingMs)}")
            .setContentText(status)
            .setContentIntent(open)
            .addAction(0, "Стоп", stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        const val ACTION_START = "com.velokomp.START"
        const val ACTION_STOP = "com.velokomp.STOP"
        const val ACTION_PAUSE = "com.velokomp.PAUSE"
        const val ACTION_RESUME = "com.velokomp.RESUME"
        private const val CHANNEL = "ride"
        private const val NOTIF_ID = 7

        /** True while this process really has a recording service. */
        @Volatile var running = false
            private set

        private fun keep(ride: com.velokomp.data.Ride) = ride.distanceM >= 30 || ride.movingMs >= 20_000

        private fun liveFile(context: Context) = java.io.File(context.filesDir, "live_ride.json")

        /** At app start: a ride left on disk means the process died mid-ride; save it as a normal ride. */
        fun recoverOrphan(context: Context) {
            if (running) return
            val f = liveFile(context)
            if (!f.exists()) return
            runCatching {
                val ride = com.velokomp.data.Ride.fromJson(org.json.JSONObject(f.readText()))
                if (keep(ride)) VeloApp.instance.store.save(ride)
            }
            f.delete()
        }

        fun send(context: Context, action: String) {
            val i = Intent(context, RideService::class.java).setAction(action)
            if (action == ACTION_START) ContextCompat.startForegroundService(context, i)
            else context.startService(i)
        }
    }
}
