package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.core.database.AppDatabase
import com.example.core.preferences.UserPreferencesRepository
import com.example.core.utils.DateStreakUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

object WorkoutReminderScheduler {
    private const val REQUEST_CODE = 5101

    fun scheduleDaily(context: Context, hour: Int, minute: Int) {
        NotificationChannels.ensureChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = reminderPendingIntent(context)

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pi,
        )
    }

    fun cancelDaily(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(reminderPendingIntent(context))
    }

    fun showReminderNotificationNow(context: Context, userName: String) {
        NotificationChannels.ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(RestTimerForegroundService.EXTRA_OPEN_TAB, "timer")
        }
        val contentPi = PendingIntent.getActivity(
            context,
            5102,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val greeting = if (userName.isNotBlank()) "يا كابتن $userName" else "يا بطل"
        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_DAILY_REMINDER)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("🏋️ حان موعد تمرينك اليوم $greeting!")
            .setContentText("لسه مسجلتش تمرين النهاردة — ابدأ جلستك الآن وحافظ على سلسلة الالتزام 🔥")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "لسه مسجلتش تمرين النهاردة — ابدأ جلستك الآن وحافظ على سلسلة الالتزام 🔥"
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .build()

        nm.notify(NotificationChannels.DAILY_REMINDER_ID, notification)
    }

    private fun reminderPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, WorkoutReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class WorkoutReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = UserPreferencesRepository(context)
                val enabled = prefs.reminderEnabled.first()
                if (!enabled) return@launch

                val uid = prefs.cachedAuthUserId.first()
                val db = AppDatabase.getInstance(context)
                val today = DateStreakUtils.todayIso()
                val isRest = db.restDayDao().isRestDayOnce(today, uid)
                val todaySets = db.workoutDao().observeSetsForDate(today, uid).first()
                val hasDoneToday = todaySets.any { it.isDone }

                if (!isRest && !hasDoneToday) {
                    val name = prefs.userName.first()
                    WorkoutReminderScheduler.showReminderNotificationNow(context, name)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = UserPreferencesRepository(context)
                if (prefs.reminderEnabled.first()) {
                    val h = prefs.reminderHour.first()
                    val m = prefs.reminderMinute.first()
                    WorkoutReminderScheduler.scheduleDaily(context, h, m)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
