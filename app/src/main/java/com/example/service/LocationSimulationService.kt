package com.example.service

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
import com.example.MainActivity
import com.example.R
import com.example.data.model.SimulationStatus
import com.example.simulation.GeoMath
import com.example.simulation.SimulationController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class LocationSimulationService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateCollectorJob: Job? = null
    private var floatingJoystick: FloatingJoystickOverlay? = null

    override fun onCreate() {
        super.onCreate()
        SimulationController.init(applicationContext)
        createNotificationChannel()
        floatingJoystick = FloatingJoystickOverlay(applicationContext)
        startInForeground(buildNotification())

        stateCollectorJob = serviceScope.launch {
            SimulationController.state.collectLatest { state ->
                if (state.isFloatingJoystickVisible) {
                    floatingJoystick?.show()
                    floatingJoystick?.refresh()
                } else {
                    floatingJoystick?.hide()
                }
                val mgr = getSystemService(NotificationManager::class.java)
                mgr?.notify(NOTIFICATION_ID, buildNotification())
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                SimulationController.stopSimulation()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE_RESUME -> {
                when (SimulationController.state.value.simulationStatus) {
                    SimulationStatus.PLAYING_ROUTE -> SimulationController.pauseRoute()
                    SimulationStatus.PAUSED -> SimulationController.resumeRoute()
                    else -> Unit
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        floatingJoystick?.hide()
        stateCollectorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startInForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Live simulated GPS coordinates and route status"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val state = SimulationController.state.value
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, LocationSimulationService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val coords = GeoMath.formatLatLng(state.currentPoint)
        val statusSummary = when (state.simulationStatus) {
            SimulationStatus.PLAYING_ROUTE ->
                "Route • ${state.liveSpeedKmh.toInt()} km/h • $coords"
            SimulationStatus.PAUSED ->
                "Paused • $coords"
            SimulationStatus.HOLDING_PIN ->
                if (state.isJoystickPushing) "Joystick • ${state.liveSpeedKmh.toInt()} km/h • $coords"
                else "Pinned • $coords"
            SimulationStatus.IDLE -> "Ready • $coords"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(statusSummary)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, getString(R.string.action_stop), stopPending)

        if (state.simulationStatus == SimulationStatus.PLAYING_ROUTE ||
            state.simulationStatus == SimulationStatus.PAUSED
        ) {
            val toggleIntent = Intent(this, LocationSimulationService::class.java).apply {
                action = ACTION_PAUSE_RESUME
            }
            val togglePending = PendingIntent.getService(
                this,
                2,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val actionLabel = if (state.simulationStatus == SimulationStatus.PLAYING_ROUTE) {
                getString(R.string.action_pause)
            } else {
                getString(R.string.action_resume)
            }
            builder.addAction(0, actionLabel, togglePending)
        }

        return builder.build()
    }

    companion object {
        private const val CHANNEL_ID = "geoshift_sim_channel"
        private const val NOTIFICATION_ID = 4109
        const val ACTION_STOP = "com.example.action.STOP_SIM"
        const val ACTION_PAUSE_RESUME = "com.example.action.PAUSE_RESUME_SIM"
    }
}
