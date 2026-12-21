package com.pingalarm.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.pingalarm.data.SettingsStore
import com.pingalarm.model.AlarmProfile

/** Plays the contact's alarm as a foreground media service so it survives a locked screen. */
class AlarmService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var playbackGeneration = 0
    private var vibrator: Vibrator? = null
    private var playsDone = 0
    private var playsTotal = 1
    private var pendingStart: Runnable? = null
    private var pendingStop: Runnable? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "آلارم پیام", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val i = intent ?: return START_NOT_STICKY
        when (i.action) {
            ACTION_START -> {
                // Must enter foreground promptly after startForegroundService.
                goForeground("آلارم")
                val contact = i.getStringExtra(EXTRA_CONTACT_ID)
                    ?.let { id -> SettingsStore(this).load().contacts.find { it.id == id } }
                if (contact == null) {
                    stopAlarm()
                    return START_NOT_STICKY
                }
                goForeground(contact.name)
                schedule(contact.profile)
            }
            else -> stopAlarm()
        }
        return START_NOT_STICKY
    }

    /** A new alarm replaces a running one (no stacking). */
    private fun schedule(profile: AlarmProfile) {
        cancelPending()
        releasePlayer()
        vibrator?.cancel()
        vibrator = null
        playsDone = 0
        playsTotal = if (profile.repeatCount <= 0) Int.MAX_VALUE else profile.repeatCount
        val delay = profile.delayMs.coerceAtLeast(0L)
        pendingStart = Runnable { startPlayback(profile) }.also { handler.postDelayed(it, delay) }
        if (profile.durationSec > 0) {
            pendingStop = Runnable { stopAlarm() }
                .also { handler.postDelayed(it, delay + profile.durationSec * 1000L) }
        }
    }

    private fun startPlayback(profile: AlarmProfile) {
        val uri: Uri = profile.soundUri?.let { Uri.parse(it) }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val mp = MediaPlayer()
        val generation = ++playbackGeneration
        player = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(this, uri)
            mp.setVolume(profile.volume, profile.volume)
            mp.setOnPreparedListener {
                if (player !== mp || generation != playbackGeneration) {
                    runCatching { mp.release() }
                    return@setOnPreparedListener
                }
                runCatching {
                    mp.start()
                    RuntimeState.soundError = false
                    if (profile.vibrate) startVibration()
                }.onFailure {
                    RuntimeState.soundError = true
                    stopAlarm()
                }
            }
            mp.setOnCompletionListener {
                if (player === mp && generation == playbackGeneration) onPlayCompleted(profile)
            }
            mp.setOnErrorListener { _, _, _ ->
                if (player === mp && generation == playbackGeneration) {
                    RuntimeState.soundError = true
                    stopAlarm()
                }
                true
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            if (player === mp) player = null
            runCatching { mp.release() }
            RuntimeState.soundError = true
            stopAlarm()
        }
    }

    private fun onPlayCompleted(profile: AlarmProfile) {
        playsDone++
        if (playsDone < playsTotal) {
            runCatching { player?.seekTo(0); player?.start() }
                .onFailure { RuntimeState.soundError = true; stopAlarm() }
            if (profile.vibrate && player != null) startVibration()
        } else {
            stopAlarm()
        }
    }

    private fun startVibration() {
        val v = getSystemService(Vibrator::class.java) ?: return
        vibrator = v
        v.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 700L, 300L), 0))
    }

    private fun goForeground(name: String) {
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(name), type)
    }

    private fun buildNotification(name: String): Notification {
        val stopIntent = PendingIntent.getService(
            this, 0,
            Intent(this, AlarmService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("پیام از $name")
            .setContentText("برای توقف آلارم دکمه توقف را بزن")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .addAction(0, "توقف", stopIntent)
            .build()
    }

    private fun stopAlarm() {
        playbackGeneration++
        cancelPending()
        releasePlayer()
        vibrator?.cancel()
        vibrator = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releasePlayer() {
        val current = player
        player = null
        current?.let {
            runCatching { it.stop() }
            runCatching { it.release() }
        }
    }

    private fun cancelPending() {
        pendingStart?.let { handler.removeCallbacks(it) }
        pendingStop?.let { handler.removeCallbacks(it) }
        pendingStart = null
        pendingStop = null
    }

    override fun onDestroy() {
        cancelPending()
        releasePlayer()
        vibrator?.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.pingalarm.action.START"
        const val ACTION_STOP = "com.pingalarm.action.STOP"
        const val EXTRA_CONTACT_ID = "contact_id"
        private const val CHANNEL_ID = "ping_alarm_alarm"
        private const val NOTIF_ID = 1001

        fun start(context: Context, contactId: String) {
            val intent = Intent(context, AlarmService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_CONTACT_ID, contactId)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, AlarmService::class.java).setAction(ACTION_STOP))
        }
    }
}
