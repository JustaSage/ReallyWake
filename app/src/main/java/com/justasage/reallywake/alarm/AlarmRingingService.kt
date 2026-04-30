package com.justasage.reallywake.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.justasage.reallywake.R

/**
 * Holds the alarm "session" alive: looping audio at max alarm-stream volume,
 * a repeating vibration pattern, and a full-screen-intent heads-up
 * notification that bounces the user into [AlarmRingingActivity]. A partial
 * wake lock keeps the CPU running even if the user closes the activity.
 */
class AlarmRingingService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var alarmId: Long = -1L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
                startInForeground()
                acquireWakeLock()
                startSound()
                startVibration()
                AlarmStateBus.set(AlarmState.RINGING)
                launchRingingActivity()
            }
            ACTION_SUSPEND -> {
                stopSound()
                stopVibration()
                AlarmStateBus.set(AlarmState.SUSPENDED)
            }
            ACTION_RESUME -> {
                startSound()
                startVibration()
                AlarmStateBus.set(AlarmState.RINGING)
            }
            ACTION_DISMISS -> {
                AlarmStateBus.set(AlarmState.DISMISSED)
                stopSelf()
            }
            ACTION_SNOOZE -> {
                // Snooze: silence + reschedule the *same* alarm for now+N min.
                stopSound()
                stopVibration()
                val minutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 5)
                val triggerAt = System.currentTimeMillis() + minutes.coerceAtLeast(1) * 60_000L
                AlarmScheduler.schedule(this, alarmId, triggerAt)
                AlarmStateBus.set(AlarmState.DISMISSED)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun launchRingingActivity() {
        val i = Intent(this, AlarmRingingActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
        startActivity(i)
    }

    private fun startInForeground() {
        val activityIntent = Intent(this, AlarmRingingActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
        val fullScreenPi = PendingIntent.getActivity(
            this,
            alarmId.toInt(),
            activityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notif_alarm_title))
            .setContentText(getString(R.string.notif_alarm_text))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setFullScreenIntent(fullScreenPi, true)
            .setContentIntent(fullScreenPi)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "ReallyWake:RingingService",
        ).apply { acquire(WAKE_LOCK_TIMEOUT_MS) }
    }

    private fun startSound() {
        if (mediaPlayer != null) return
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            setDataSource(this@AlarmRingingService, uri)
            isLooping = true
            prepare()
            start()
        }
        // Pin the alarm stream to its maximum so a previously-muted stream
        // doesn't swallow the wake-up sound.
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.setStreamVolume(
            AudioManager.STREAM_ALARM,
            am.getStreamMaxVolume(AudioManager.STREAM_ALARM),
            0,
        )
    }

    private fun stopSound() {
        mediaPlayer?.runCatching { stop(); release() }
        mediaPlayer = null
    }

    private fun startVibration() {
        if (vibrator == null) {
            vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
        }
        val pattern = longArrayOf(0L, 800L, 400L, 800L, 400L)
        val effect = VibrationEffect.createWaveform(pattern, /* repeatIndex = */ 0)
        vibrator?.vibrate(effect)
    }

    private fun stopVibration() {
        vibrator?.cancel()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_alarm_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = getString(R.string.notif_channel_alarm_description)
                setBypassDnd(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                setSound(null, null) // service owns audio
                enableVibration(false) // service owns vibration
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        stopSound()
        stopVibration()
        wakeLock?.runCatching { if (isHeld) release() }
        wakeLock = null
        AlarmStateBus.set(AlarmState.IDLE)
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.justasage.reallywake.action.RING_START"
        const val ACTION_SUSPEND = "com.justasage.reallywake.action.RING_SUSPEND"
        const val ACTION_RESUME = "com.justasage.reallywake.action.RING_RESUME"
        const val ACTION_DISMISS = "com.justasage.reallywake.action.RING_DISMISS"
        const val ACTION_SNOOZE = "com.justasage.reallywake.action.RING_SNOOZE"
        const val EXTRA_SNOOZE_MINUTES = "snooze_minutes"

        private const val CHANNEL_ID = "rw_alarm_ringing"
        private const val NOTIF_ID = 7001
        private const val WAKE_LOCK_TIMEOUT_MS = 10 * 60 * 1000L

        fun suspend(context: Context) = sendCommand(context, ACTION_SUSPEND)
        fun resume(context: Context) = sendCommand(context, ACTION_RESUME)
        fun dismiss(context: Context) = sendCommand(context, ACTION_DISMISS)
        fun snooze(context: Context, minutes: Int) {
            val i = Intent(context, AlarmRingingService::class.java)
                .setAction(ACTION_SNOOZE)
                .putExtra(EXTRA_SNOOZE_MINUTES, minutes)
            context.startService(i)
        }

        private fun sendCommand(context: Context, action: String) {
            val i = Intent(context, AlarmRingingService::class.java).setAction(action)
            context.startService(i)
        }
    }
}
