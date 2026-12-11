package io.github.khaerldev.lyricradar.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.khaerldev.lyricradar.R

/**
 * Keeps the process alive (and the microphone in use) while a scan runs.
 *
 * Android 14 requires a foreground service of type `microphone` before the
 * microphone is opened, so the engine starts this before recording. It also
 * lets a scan finish with the screen off.
 */
class CaptureService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isForeground = false
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                isForeground = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }

            else -> start()
        }
        return START_NOT_STICKY
    }

    private fun start() {
        createChannel()

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_listen)
            .setContentTitle("Lyric Radar")
            .setContentText("Listening for the song around you…")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isForeground = true
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Listening",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shown while the microphone is identifying a song."
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "lyricradar.capture"
        private const val NOTIFICATION_ID = 4711
        private const val ACTION_START = "io.github.khaerldev.lyricradar.CAPTURE_START"
        private const val ACTION_STOP = "io.github.khaerldev.lyricradar.CAPTURE_STOP"

        /** True while the foreground service is up; used only for diagnostics. */
        @Volatile
        var isForeground: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, CaptureService::class.java).setAction(ACTION_START)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            runCatching {
                val intent = Intent(context, CaptureService::class.java).setAction(ACTION_STOP)
                context.startService(intent)
                context.stopService(Intent(context, CaptureService::class.java))
            }
        }
    }
}
