package com.example.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.core.utils.DateStreakUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ServiceTimerSnapshot(
    val totalSeconds: Int = 90,
    val remainingSeconds: Int = 90,
    val isRunning: Boolean = false,
    val finishedJustNow: Boolean = false,
)

object TimerStateBus {
    private val _snapshot = MutableStateFlow(ServiceTimerSnapshot())
    val snapshot: StateFlow<ServiceTimerSnapshot> = _snapshot.asStateFlow()

    fun update(snapshot: ServiceTimerSnapshot) {
        _snapshot.value = snapshot
    }
}

class RestTimerForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var countdownJob: Job? = null
    private var endElapsedMs: Long = 0L
    private var totalSeconds: Int = 90
    private var exerciseName: String = "التمرين النشط"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        NotificationChannels.ensureChannels(this)
        when (intent?.action) {
            ACTION_START -> {
                val durationSec = intent.getIntExtra(EXTRA_DURATION_SEC, 90).coerceIn(5, 3600)
                totalSeconds = intent.getIntExtra(EXTRA_TOTAL_SEC, durationSec).coerceIn(5, 3600)
                exerciseName = intent.getStringExtra(EXTRA_EXERCISE_NAME)?.takeIf { it.isNotBlank() }
                    ?: "التمرين النشط"
                startCountdown(durationSec)
            }
            ACTION_ADD_15 -> {
                val currentRem = if (endElapsedMs > 0L) {
                    ((endElapsedMs - SystemClock.elapsedRealtime()) / 1000L).toInt().coerceAtLeast(0)
                } else {
                    TimerStateBus.snapshot.value.remainingSeconds
                }
                val newRem = (currentRem + 15).coerceIn(5, 3600)
                if (newRem > totalSeconds) totalSeconds = newRem
                startCountdown(newRem)
            }
            ACTION_PAUSE -> {
                countdownJob?.cancel()
                val remaining = ((endElapsedMs - SystemClock.elapsedRealtime()) / 1000L)
                    .toInt()
                    .coerceAtLeast(0)
                TimerStateBus.update(
                    ServiceTimerSnapshot(
                        totalSeconds = totalSeconds,
                        remainingSeconds = remaining,
                        isRunning = false,
                        finishedJustNow = false,
                    )
                )
                stopForegroundCompat()
                stopSelf()
            }
            ACTION_STOP -> {
                countdownJob?.cancel()
                TimerStateBus.update(
                    ServiceTimerSnapshot(
                        totalSeconds = totalSeconds,
                        remainingSeconds = totalSeconds,
                        isRunning = false,
                        finishedJustNow = false,
                    )
                )
                stopForegroundCompat()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startCountdown(remainingSec: Int) {
        countdownJob?.cancel()
        endElapsedMs = SystemClock.elapsedRealtime() + remainingSec * 1000L
        TimerStateBus.update(
            ServiceTimerSnapshot(
                totalSeconds = totalSeconds,
                remainingSeconds = remainingSec,
                isRunning = true,
                finishedJustNow = false,
            )
        )
        startForegroundWithNotification(remainingSec)

        countdownJob = serviceScope.launch {
            while (true) {
                val millisLeft = endElapsedMs - SystemClock.elapsedRealtime()
                val secsLeft = ((millisLeft + 999L) / 1000L).toInt().coerceAtLeast(0)
                if (millisLeft <= 0L) {
                    TimerStateBus.update(
                        ServiceTimerSnapshot(
                            totalSeconds = totalSeconds,
                            remainingSeconds = 0,
                            isRunning = false,
                            finishedJustNow = true,
                        )
                    )
                    triggerFinishAlert()
                    stopForegroundCompat()
                    stopSelf()
                    break
                } else {
                    TimerStateBus.update(
                        ServiceTimerSnapshot(
                            totalSeconds = totalSeconds,
                            remainingSeconds = secsLeft,
                            isRunning = true,
                            finishedJustNow = false,
                        )
                    )
                    updateOngoingNotification(secsLeft)
                }
                delay(500L)
            }
        }
    }

    private fun buildOngoingNotification(remainingSec: Int) =
        NotificationCompat.Builder(this, NotificationChannels.CHANNEL_TIMER_ONGOING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("مؤقت الراحة • $exerciseName")
            .setContentText("الوقت المتبقي: ${DateStreakUtils.formatTimer(remainingSec)}")
            .setSubText("اضغط للعودة للتمرين")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(System.currentTimeMillis() + remainingSec * 1000L)
            .setContentIntent(openAppPendingIntent())
            .addAction(
                0,
                "+15ث",
                serviceActionPendingIntent(ACTION_ADD_15, 101),
            )
            .addAction(
                0,
                "إيقاف",
                serviceActionPendingIntent(ACTION_PAUSE, 102),
            )
            .build()

    private fun startForegroundWithNotification(remainingSec: Int) {
        val notification = buildOngoingNotification(remainingSec)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationChannels.TIMER_ONGOING_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NotificationChannels.TIMER_ONGOING_ID, notification)
        }
    }

    private fun updateOngoingNotification(remainingSec: Int) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NotificationChannels.TIMER_ONGOING_ID, buildOngoingNotification(remainingSec))
    }

    private fun triggerFinishAlert() {
        playCompletionSound(this)
        vibrateDevice(this)

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val alertNotification = NotificationCompat.Builder(this, NotificationChannels.CHANNEL_TIMER_ALERT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("⏰ انتهت فترة الراحة!")
            .setContentText("استعد للمجموعة التالية في $exerciseName 🔥")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent())
            .build()
        nm.notify(NotificationChannels.TIMER_ALERT_ID, alertNotification)
    }

    private fun openAppPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, "timer")
        }
        return PendingIntent.getActivity(
            this,
            200,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, RestTimerForegroundService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        countdownJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.timer.ACTION_START"
        const val ACTION_PAUSE = "com.example.timer.ACTION_PAUSE"
        const val ACTION_STOP = "com.example.timer.ACTION_STOP"
        const val ACTION_ADD_15 = "com.example.timer.ACTION_ADD_15"

        const val EXTRA_DURATION_SEC = "extra_duration_sec"
        const val EXTRA_TOTAL_SEC = "extra_total_sec"
        const val EXTRA_EXERCISE_NAME = "extra_exercise_name"
        const val EXTRA_OPEN_TAB = "extra_open_tab"

        fun start(context: Context, remainingSec: Int, totalSec: Int, exerciseName: String) {
            NotificationChannels.ensureChannels(context)
            val intent = Intent(context, RestTimerForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DURATION_SEC, remainingSec)
                putExtra(EXTRA_TOTAL_SEC, totalSec)
                putExtra(EXTRA_EXERCISE_NAME, exerciseName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun pause(context: Context) {
            val intent = Intent(context, RestTimerForegroundService::class.java).apply {
                action = ACTION_PAUSE
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, RestTimerForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun add15Seconds(context: Context) {
            val intent = Intent(context, RestTimerForegroundService::class.java).apply {
                action = ACTION_ADD_15
            }
            context.startService(intent)
        }

        fun playCompletionSound(context: Context) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                val ringtone = RingtoneManager.getRingtone(context, uri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    ringtone?.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                }
                ringtone?.play()
            }
        }

        fun vibrateDevice(context: Context) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator?.vibrate(
                        VibrationEffect.createWaveform(longArrayOf(0, 240, 120, 320), -1)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator?.vibrate(
                            VibrationEffect.createWaveform(longArrayOf(0, 240, 120, 320), -1)
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator?.vibrate(400L)
                    }
                }
            }
        }
    }
}
