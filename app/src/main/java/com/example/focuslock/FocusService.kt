package com.example.focuslock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat

class FocusService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: FocusPrefs
    private var noisePlayer: BrownNoisePlayer? = null
    private var previousDndFilter: Int = NotificationManager.INTERRUPTION_FILTER_ALL
    private var sessionDurationMin = 25

    companion object {
        const val ACTION_START = "com.example.focuslock.START"
        const val ACTION_STOP = "com.example.focuslock.STOP"
        const val EXTRA_MINUTES = "extra_minutes"
        private const val CHANNEL_ID = "focus_lock_channel"
        private const val NOTIF_ID = 7071
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        prefs = FocusPrefs(this)
        if (intent?.action == ACTION_STOP) {
            stopSession(completed = false)
            return START_NOT_STICKY
        }

        sessionDurationMin = intent?.getIntExtra(EXTRA_MINUTES, 25) ?: 25
        createChannel()

        val lockIntent = Intent(this, FocusLockActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pi = PendingIntent.getActivity(this, 0, lockIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("وضع التركيز شغّال — ${prefs.sessionSubject}")
            .setContentText("الموبايل مقفول لحد ما المؤقت يخلص")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setContentIntent(pi)
            .build()

        startForeground(NOTIF_ID, notif)
        enableDndIfAllowed()

        if (prefs.enableBrownNoise) {
            noisePlayer = BrownNoisePlayer().also { it.start() }
        }

        startActivity(lockIntent)
        startWatchdogLoop()

        return START_STICKY
    }

    private fun startWatchdogLoop() {
        handler.removeCallbacksAndMessages(null)
        handler.post(object : Runnable {
            override fun run() {
                if (!prefs.isSessionActive) {
                    stopSelf()
                    return
                }
                val remaining = prefs.sessionEndMillis - System.currentTimeMillis()
                if (remaining <= 0L) {
                    stopSession(completed = true)
                    return
                }

                if (prefs.strictMode && Settings.canDrawOverlays(this@FocusService)) {
                    val topPkg = getForegroundPackage()
                    val allowed = setOf(
                        packageName,
                        "com.android.dialer",
                        "com.google.android.dialer",
                        "com.android.incallui"
                    )
                    if (topPkg != null && !allowed.contains(topPkg)) {
                        val lockIntent = Intent(this@FocusService, FocusLockActivity::class.java).apply {
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                            )
                        }
                        startActivity(lockIntent)
                    }
                }
                handler.postDelayed(this, 650)
            }
        })
    }

    private fun getForegroundPackage(): String? {
        return try {
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val end = System.currentTimeMillis()
            val begin = end - 5000
            val events = usm.queryEvents(begin, end)
            val event = UsageEvents.Event()
            var lastPkg: String? = null
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                    lastPkg = event.packageName
                }
            }
            lastPkg
        } catch (_: Exception) {
            null
        }
    }

    private fun enableDndIfAllowed() {
        if (!prefs.enableDnd) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.isNotificationPolicyAccessGranted) {
            previousDndFilter = nm.currentInterruptionFilter
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
        }
    }

    private fun restoreDndIfNeeded() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.isNotificationPolicyAccessGranted) {
            nm.setInterruptionFilter(previousDndFilter)
        }
    }

    private fun stopSession(completed: Boolean) {
        handler.removeCallbacksAndMessages(null)
        noisePlayer?.stop()
        noisePlayer = null
        restoreDndIfNeeded()
        prefs.isSessionActive = false
        if (completed) {
            prefs.recordCompletedSession(sessionDurationMin)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(CHANNEL_ID, "وضع التركيز وقفل الموبايل", NotificationManager.IMPORTANCE_LOW)
        nm.createNotificationChannel(ch)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        noisePlayer?.stop()
        restoreDndIfNeeded()
        super.onDestroy()
    }
}
