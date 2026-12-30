package com.example.learning.notifications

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
import androidx.work.WorkManager
import com.example.learning.LearningApp
import com.example.learning.MainActivity
import com.example.learning.R
import com.example.learning.domain.StreakCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

object ReminderScheduler {
    const val CHANNEL_DAILY = "daily_reminder"
    const val CHANNEL_STREAK = "streak_risk"
    const val CHANNEL_WEEKLY = "weekly_summary"
    const val EXTRA_QUICK_REVIEW = "extra_quick_review"

    const val ACTION_DAILY = "com.example.learning.ACTION_DAILY_REMINDER"
    const val ACTION_STREAK = "com.example.learning.ACTION_STREAK_RISK"
    const val ACTION_WEEKLY = "com.example.learning.ACTION_WEEKLY_SUMMARY"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_DAILY, context.getString(R.string.notif_channel_daily), NotificationManager.IMPORTANCE_DEFAULT),
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_STREAK, context.getString(R.string.notif_channel_streak), NotificationManager.IMPORTANCE_HIGH),
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WEEKLY, context.getString(R.string.notif_channel_weekly), NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    fun scheduleAll(context: Context) {
        runCatching {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork("daily_reminder")
            wm.cancelUniqueWork("streak_risk")
            wm.cancelUniqueWork("weekly_summary")
        }

        val app = context.applicationContext as? LearningApp ?: return
        CoroutineScope(Dispatchers.IO).launch {
            val settings = app.container.prefs.current()
            if (settings.reminderEnabled) {
                scheduleExact(context, ACTION_DAILY, 201, nextTriggerMillis(settings.reminderHour, settings.reminderMinute))
            } else {
                cancelAlarm(context, ACTION_DAILY, 201)
            }

            if (settings.streakAlertEnabled) {
                scheduleExact(context, ACTION_STREAK, 202, nextTriggerMillis(21, 0))
            } else {
                cancelAlarm(context, ACTION_STREAK, 202)
            }

            if (settings.weeklySummaryEnabled) {
                scheduleExact(context, ACTION_WEEKLY, 203, nextSundayTriggerMillis(20, 0))
            } else {
                cancelAlarm(context, ACTION_WEEKLY, 203)
            }
        }
    }

    private fun alarmPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun scheduleExact(context: Context, action: String, reqCode: Int, triggerAtMillis: Long) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarmPendingIntent(context, action, reqCode)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        runCatching {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }
    }

    private fun cancelAlarm(context: Context, action: String, reqCode: Int) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(alarmPendingIntent(context, action, reqCode))
    }

    private fun nextTriggerMillis(hour: Int, minute: Int): Long {
        val now = LocalDateTime.now()
        var target = now.withHour(hour.coerceIn(0, 23)).withMinute(minute.coerceIn(0, 59)).withSecond(0).withNano(0)
        if (!target.isAfter(now.plusSeconds(10))) {
            target = target.plusDays(1)
        }
        return target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun nextSundayTriggerMillis(hour: Int, minute: Int): Long {
        val now = LocalDateTime.now()
        var target = now.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            .withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!target.isAfter(now.plusSeconds(10))) {
            target = target.plusWeeks(1)
        }
        return target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun canNotify(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    fun openAppPendingIntent(context: Context, quickReview: Boolean = false, reqCode: Int = 1): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_QUICK_REVIEW, quickReview)
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            ReminderScheduler.scheduleAll(context)
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? LearningApp ?: return@launch
                if (ReminderScheduler.canNotify(context)) {
                    when (action) {
                        ReminderScheduler.ACTION_DAILY -> sendDaily(context, app)
                        ReminderScheduler.ACTION_STREAK -> sendStreakRisk(context, app)
                        ReminderScheduler.ACTION_WEEKLY -> sendWeekly(context, app)
                    }
                }
            } finally {
                ReminderScheduler.scheduleAll(context)
                pendingResult.finish()
            }
        }
    }

    private suspend fun sendDaily(context: Context, app: LearningApp) {
        val settings = app.container.prefs.current()
        if (!settings.reminderEnabled) return
        val stats = app.container.userDb.userDao().getAllDailyStats()
        val streak = StreakCalculator.compute(stats, settings.dailyGoalXp)
        if (streak.todayGoalMet) return

        val dueCount = app.container.userDb.userDao().getDueCards(System.currentTimeMillis(), 200).size
        val remainingXp = (settings.dailyGoalXp - streak.todayXp).coerceAtLeast(0)

        val notif = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_DAILY)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.notif_daily_title))
            .setContentText(context.getString(R.string.notif_daily_body, dueCount, remainingXp))
            .setContentIntent(ReminderScheduler.openAppPendingIntent(context, quickReview = false, reqCode = 101))
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(101, notif) }
    }

    private suspend fun sendStreakRisk(context: Context, app: LearningApp) {
        val settings = app.container.prefs.current()
        if (!settings.streakAlertEnabled) return
        val stats = app.container.userDb.userDao().getAllDailyStats()
        val streak = StreakCalculator.compute(stats, settings.dailyGoalXp)
        if (streak.todayGoalMet || streak.currentStreak < 3) return

        val quickIntent = ReminderScheduler.openAppPendingIntent(context, quickReview = true, reqCode = 102)
        val notif = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_STREAK)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.notif_streak_title, streak.currentStreak))
            .setContentText(context.getString(R.string.notif_streak_body))
            .setContentIntent(quickIntent)
            .addAction(0, context.getString(R.string.notif_streak_action), quickIntent)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(102, notif) }
    }

    private suspend fun sendWeekly(context: Context, app: LearningApp) {
        val settings = app.container.prefs.current()
        if (!settings.weeklySummaryEnabled) return
        val stats = app.container.userDb.userDao().getAllDailyStats().takeLast(7)
        val reviews = stats.sumOf { it.reviewed }
        if (reviews == 0) return
        val correct = stats.sumOf { it.correct }
        val xp = stats.sumOf { it.xp }
        val acc = (correct * 100 / reviews).coerceIn(0, 100)

        val notif = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_WEEKLY)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.notif_weekly_title))
            .setContentText(context.getString(R.string.notif_weekly_body, reviews, acc, xp))
            .setContentIntent(ReminderScheduler.openAppPendingIntent(context, quickReview = false, reqCode = 103))
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(103, notif) }
    }
}
