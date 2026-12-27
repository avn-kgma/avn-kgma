package com.kgma.avn.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kgma.avn.MainActivity
import com.kgma.avn.R
import com.kgma.avn.api.JournalEntry
import com.kgma.avn.api.VmApiClient
import com.kgma.avn.api.VmOption
import com.kgma.avn.data.AuthPreferences
import com.kgma.avn.model.MarkNotification
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.UUID

object MarkTracker {

    private const val CHANNEL_ID = "mark_updates"
    private const val MAX_NOTIFICATIONS = 100

    private data class ScannedEntry(
        val key: String,
        val sig: String,
        val disc: VmOption,
        val lt: VmOption,
        val teacher: VmOption,
        val entry: JournalEntry
    )

    suspend fun checkForMarkUpdates(
        vmApi: VmApiClient,
        prefs: AuthPreferences,
        studentId: String,
        yrId: Int,
        wsId: Int,
        groupId: Int,
        semId: Int,
        disciplines: List<VmOption>
    ): List<MarkNotification> {
        if (studentId.isBlank() || groupId == 0 || disciplines.isEmpty()) return emptyList()

        val scanned = coroutineScope {
            disciplines.map { disc ->
                async {
                    val items = mutableListOf<ScannedEntry>()
                    val types = runCatching {
                        vmApi.getLessonTypes(yrId, wsId, groupId, semId, disc.id)
                    }.getOrElse { emptyList() }
                    for (lt in types) {
                        val teachers = runCatching {
                            vmApi.getTeachers(yrId, wsId, groupId, semId, disc.id, lt.id)
                        }.getOrElse { emptyList() }
                        for (t in teachers) {
                            val entries = runCatching {
                                vmApi.getJournal(yrId, wsId, groupId, semId, disc.id, lt.id, t.id)
                            }.getOrElse { emptyList() }
                            for (e in entries) {
                                val vd = e.visitDate.trim()
                                val tc = e.timesCount.trim()
                                val key = "${disc.id}|${lt.id}|${t.id}|$vd|$tc"
                                val sig = "${e.otsenka.trim()}|${e.scoreBall}|${e.missedHours}|${e.attempt}"
                                items += ScannedEntry(key, sig, disc, lt, t, e)
                            }
                        }
                    }
                    items
                }
            }.awaitAll().flatten()
        }

        if (scanned.isEmpty()) return emptyList()

        val currentMap = LinkedHashMap<String, String>(scanned.size)
        for (item in scanned) {
            currentMap[item.key] = item.sig
        }

        val semKey = "${yrId}_${wsId}_${semId}"
        val previousMap = prefs.getMarkSnapshot(studentId, semKey)
        if (previousMap == null) {
            prefs.saveMarkSnapshot(studentId, semKey, currentMap)
            return emptyList()
        }

        val now = System.currentTimeMillis()
        val detected = mutableListOf<MarkNotification>()
        for (item in scanned) {
            val prevSig = previousMap[item.key]
            if (prevSig == item.sig) continue

            val oldMark = prevSig?.substringBefore("|")?.trim().orEmpty()
            val newMark = item.entry.otsenka.trim()
            if (oldMark.isBlank() && newMark.isBlank() && item.entry.scoreBall == 0.0) continue

            val wasPresent = prevSig != null
            val isRework = wasPresent && (
                (oldMark.isNotBlank() && oldMark != newMark) || item.entry.attempt > 1
                )

            detected += MarkNotification(
                id = UUID.randomUUID().toString(),
                subjectId = item.disc.id,
                subjectName = item.disc.label,
                lessonTypeId = item.lt.id,
                lessonType = item.lt.label,
                teacherId = item.teacher.id,
                teacher = item.teacher.label,
                visitDate = item.entry.visitDate.trim(),
                oldMark = oldMark,
                newMark = newMark,
                scoreBall = item.entry.scoreBall,
                isRework = isRework,
                timestampMillis = now,
                isRead = false
            )
        }

        prefs.saveMarkSnapshot(studentId, semKey, currentMap)

        if (detected.isNotEmpty()) {
            val existing = prefs.getMarkNotifications(studentId)
            val merged = (detected + existing).take(MAX_NOTIFICATIONS)
            prefs.saveMarkNotifications(studentId, merged)
        }

        return detected
    }

    fun postSystemNotification(
        context: Context,
        newNotifs: List<MarkNotification>,
        lang: AppLanguage
    ) {
        if (newNotifs.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                if (lang == AppLanguage.RU) "Обновления оценок" else "Mark & Rework Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            nm.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_notifications", true)
        }
        val pi = PendingIntent.getActivity(
            context,
            2001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title: String
        val text: String
        if (newNotifs.size == 1) {
            val n = newNotifs.first()
            val subj = Translator.tr(n.subjectName, lang)
            val tag = if (n.isRework) {
                if (lang == AppLanguage.RU) " (Отработка)" else " (Rework)"
            } else ""
            title = "$subj$tag"
            val markStr = if (n.oldMark.isNotBlank()) {
                "${n.oldMark} → ${n.newMark.ifBlank { n.scoreBall.toString() }}"
            } else {
                n.newMark.ifBlank { n.scoreBall.toString() }
            }
            text = "${n.visitDate}: $markStr"
        } else {
            title = if (lang == AppLanguage.RU) {
                "Обновления оценок (${newNotifs.size})"
            } else {
                "${newNotifs.size} Mark Updates"
            }
            text = newNotifs.take(3).joinToString(", ") {
                Translator.tr(it.subjectName, lang)
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        NotificationManagerCompat.from(context).notify(2001, notification)
    }
}
