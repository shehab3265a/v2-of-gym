package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build

object NotificationChannels {
    const val CHANNEL_TIMER_ONGOING = "fitpulse_timer_ongoing"
    const val CHANNEL_TIMER_ALERT = "fitpulse_timer_alert"
    const val CHANNEL_DAILY_REMINDER = "fitpulse_daily_reminder"

    const val TIMER_ONGOING_ID = 4001
    const val TIMER_ALERT_ID = 4002
    const val DAILY_REMINDER_ID = 4003

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val ongoingChannel = NotificationChannel(
            CHANNEL_TIMER_ONGOING,
            "مؤقت الراحة النشط",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "يعرض العد التنازلي لمؤقت الراحة على شاشة القفل أثناء التمرين"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_ALARM)
            .build()

        val timerAlertChannel = NotificationChannel(
            CHANNEL_TIMER_ALERT,
            "انتهاء مؤقت الراحة",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "تنبيه صوتي عند انتهاء وقت الراحة بين المجموعات"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 240, 120, 320)
            setSound(soundUri, audioAttributes)
        }

        val reminderChannel = NotificationChannel(
            CHANNEL_DAILY_REMINDER,
            "تذكير التمرين اليومي",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "إشعارات تذكير يومية بموعد تمرين الجيم"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .build(),
            )
        }

        manager.createNotificationChannel(ongoingChannel)
        manager.createNotificationChannel(timerAlertChannel)
        manager.createNotificationChannel(reminderChannel)
    }
}
