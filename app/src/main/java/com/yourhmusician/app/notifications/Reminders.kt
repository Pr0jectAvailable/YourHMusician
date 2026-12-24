package com.yourhmusician.app.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.yourhmusician.app.MainActivity
import com.yourhmusician.app.R
import com.yourhmusician.app.data.StudioStore
import java.util.Calendar

/** Inexact, battery-friendly daily reminder. No exact-alarm permission is required. */
object ReminderScheduler {
    const val ACTION_REMIND = "com.yourhmusician.app.action.PRACTICE_REMINDER"
    private const val REQUEST_CODE = 4107
    private const val CHANNEL_ID = "practice_reminders"
    private const val NOTIFICATION_ID = 4107

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Напоминания о занятии",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Одно мягкое напоминание в выбранное время, если практики сегодня ещё не было"
        }
        manager.createNotificationChannel(channel)
    }

    fun scheduleNext(context: Context) {
        val settings = StudioStore(context).loadSettings()
        if (!settings.remindersEnabled) {
            cancel(context)
            return
        }
        scheduleAt(context, settings.reminderMinutes)
    }

    private fun scheduleAt(context: Context, minutesOfDay: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND)
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minutesOfDay / 60)
            set(Calendar.MINUTE, minutesOfDay % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
        }
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pending)
        } catch (_: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, target.timeInMillis, pending)
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.cancel(pending)
    }

    fun showPracticeReminder(context: Context) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_guitar)
            .setContentTitle("YourHMusician")
            .setContentText("Несколько минут на гитару сегодня?")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Несколько минут на гитару сегодня? Откройте приложение, если есть настроение позаниматься."))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setColor(0xFF97563C.toInt())
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ReminderScheduler.ACTION_REMIND) return
        val store = StudioStore(context)
        val settings = store.loadSettings()
        if (!settings.remindersEnabled) return
        val calendar = Calendar.getInstance()
        val start = (calendar.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = start + 24L * 60 * 60 * 1000
        if (!store.hasPracticeBetween(start, end)) {
            ReminderScheduler.showPracticeReminder(context)
        }
        ReminderScheduler.scheduleNext(context)
    }
}

class ReminderRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_TIME_CHANGED || action == Intent.ACTION_TIMEZONE_CHANGED) {
            ReminderScheduler.scheduleNext(context)
        }
    }
}
