package com.kgma.avn.service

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
import com.kgma.avn.MainActivity
import com.kgma.avn.R
import com.kgma.avn.api.ScheduleLesson
import com.kgma.avn.data.AuthPreferences
import com.kgma.avn.util.AppLanguage
import com.kgma.avn.util.Translator
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class ClassReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val meta = intent.getStringExtra(EXTRA_META).orEmpty()
        val prefs = AuthPreferences(context)
        val (enabled, lessons, lang) = runBlocking {
            Triple(
                prefs.isNextClassAlertsEnabled(),
                prefs.getCachedScheduleLessons(),
                prefs.getLanguage()
            )
        }
        if (!enabled) return
        if (title.isNotBlank()) {
            postNotification(context, title, meta, lang)
        }
        scheduleNext(context, lessons, lang)
    }

    companion object {
        private const val CHANNEL_ID = "class_reminders"
        private const val REQ_CODE = 4001
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_META = "extra_meta"
        private val timeRegex = Regex("(\\d{1,2}):(\\d{2})")

        fun scheduleNext(context: Context, lessons: List<ScheduleLesson>, lang: AppLanguage) {
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val leadMs = 15L * 60L * 1000L

            val next = lessons.mapNotNull { lesson ->
                val date = runCatching { LocalDate.parse(lesson.dateIso) }.getOrNull() ?: return@mapNotNull null
                val m = timeRegex.find(lesson.timeRange) ?: return@mapNotNull null
                val hour = m.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                val min = m.groupValues[2].toIntOrNull() ?: return@mapNotNull null
                val startMillis = LocalDateTime.of(date, LocalTime.of(hour, min))
                    .atZone(zone).toInstant().toEpochMilli()
                val triggerAt = startMillis - leadMs
                if (startMillis <= now || triggerAt <= now) return@mapNotNull null
                lesson to triggerAt
            }.minByOrNull { it.second } ?: return

            val (lesson, triggerAt) = next
            val title = Translator.tr(lesson.title, lang)
            val meta = buildList {
                add(if (lang == AppLanguage.RU) "Через 15 мин (${lesson.timeRange})" else "In 15 min (${lesson.timeRange})")
                if (lesson.room.isNotBlank()) add(Translator.tr(lesson.room, lang))
            }.joinToString(" • ")

            val intent = Intent(context, ClassReminderReceiver::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_META, meta)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                REQ_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, ClassReminderReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                REQ_CODE,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            ) ?: return
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pi)
            pi.cancel()
        }

        private fun postNotification(context: Context, title: String, meta: String, lang: AppLanguage) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    if (lang == AppLanguage.RU) "Напоминания о парах" else "Next Class Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                nm.createNotificationChannel(ch)
            }
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", 1)
            }
            val pi = PendingIntent.getActivity(
                context,
                4002,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(meta)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            NotificationManagerCompat.from(context).notify(4001, notif)
        }
    }
}
