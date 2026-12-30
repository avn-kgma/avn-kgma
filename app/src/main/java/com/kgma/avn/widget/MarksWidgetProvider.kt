package com.kgma.avn.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.kgma.avn.MainActivity
import com.kgma.avn.R
import com.kgma.avn.api.AvnApiClient
import com.kgma.avn.api.VmApiClient
import com.kgma.avn.data.AuthPreferences
import com.kgma.avn.model.WidgetMarkItem
import com.kgma.avn.util.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MarksWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = AuthPreferences(context)
        val (openApp, lang, materialYou) = runBlocking {
            Triple(
                prefs.isWidgetOpenAppEnabled(),
                prefs.getLanguage(),
                prefs.isWidgetMaterialYouEnabled()
            )
        }
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId, openApp, lang, materialYou)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val prefs = AuthPreferences(context)
                    val (studentId, password, _) = prefs.getSavedCredentials()
                    val selectedSubjects = prefs.getWidgetMarkSubjects()
                    if (studentId.isNotBlank() && password.isNotBlank()) {
                        val avnApi = AvnApiClient()
                        val vmApi = VmApiClient()
                        if (avnApi.login(studentId, password).isSuccess && vmApi.login(studentId, password).isSuccess) {
                            val dashboard = prefs.getCachedDashboardFor(studentId)
                                ?: avnApi.fetchAllDashboardData().getOrNull()
                            val groups = dashboard?.groups.orEmpty()
                            val groupId = groups.maxByOrNull { it.rate }?.idGroup
                                ?: groups.firstOrNull()?.idGroup
                                ?: 0
                            if (groupId != 0) {
                                val years = vmApi.getYears()
                                val yr = years.firstOrNull { it.isDefault } ?: years.firstOrNull()
                                val halfYears = vmApi.getHalfYears()
                                val ws = halfYears.firstOrNull { it.isDefault } ?: halfYears.firstOrNull()
                                if (yr != null && ws != null) {
                                    val sems = vmApi.getSemesters(yr.id, ws.id, groupId)
                                    val sem = sems.firstOrNull { it.isDefault } ?: sems.lastOrNull()
                                    if (sem != null) {
                                        val discs = vmApi.getDisciplines(yr.id, ws.id, groupId, sem.id)
                                        val targetDiscs = if (selectedSubjects.isEmpty()) {
                                            discs
                                        } else {
                                            discs.filter { it.label in selectedSubjects }
                                        }
                                        val collected = coroutineScope {
                                            targetDiscs.map { disc ->
                                                async {
                                                    val list = mutableListOf<WidgetMarkItem>()
                                                    val types = runCatching {
                                                        vmApi.getLessonTypes(yr.id, ws.id, groupId, sem.id, disc.id)
                                                    }.getOrElse { emptyList() }
                                                    for (lt in types) {
                                                        val teachers = runCatching {
                                                            vmApi.getTeachers(yr.id, ws.id, groupId, sem.id, disc.id, lt.id)
                                                        }.getOrElse { emptyList() }
                                                        for (t in teachers) {
                                                            val entries = runCatching {
                                                                vmApi.getJournal(yr.id, ws.id, groupId, sem.id, disc.id, lt.id, t.id)
                                                            }.getOrElse { emptyList() }
                                                            for (e in entries) {
                                                                if (e.otsenka.isNotBlank() || e.scoreBall > 0.0) {
                                                                    list += WidgetMarkItem(
                                                                        subject = disc.label,
                                                                        visitDate = e.visitDate.trim(),
                                                                        otsenka = e.otsenka.trim(),
                                                                        scoreBall = e.scoreBall,
                                                                        lessonType = lt.label
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                    list
                                                }
                                            }.awaitAll().flatten()
                                        }.sortedByDescending { parseDate(it.visitDate) ?: LocalDate.MIN }.take(25)
                                        prefs.saveCachedWidgetMarks(collected)
                                    }
                                }
                            }
                        }
                    }
                    val mgr = AppWidgetManager.getInstance(context)
                    val ids = mgr.getAppWidgetIds(ComponentName(context, MarksWidgetProvider::class.java))
                    mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_marks_list)
                    onUpdate(context, mgr, ids)
                }
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.kgma.avn.widget.ACTION_REFRESH_MARKS"

        private fun parseDate(raw: String): LocalDate? {
            val s = raw.trim()
            if (s.isBlank()) return null
            val formats = listOf(
                DateTimeFormatter.ofPattern("dd.MM.yy"),
                DateTimeFormatter.ofPattern("dd.MM.yyyy"),
                DateTimeFormatter.ISO_LOCAL_DATE
            )
            for (fmt in formats) {
                val parsed = runCatching { LocalDate.parse(s, fmt) }.getOrNull()
                if (parsed != null) return parsed
            }
            return null
        }

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            openApp: Boolean,
            lang: AppLanguage,
            materialYou: Boolean = false
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_marks)
            val colors = WidgetUpdater.resolveColors(context, materialYou)
            WidgetUpdater.applyBgTint(views, R.id.widget_marks_root, colors.bgTint)
            WidgetUpdater.applyBgTint(views, R.id.widget_marks_refresh, colors.itemBgTint)
            views.setTextColor(R.id.widget_marks_title, colors.titleColor)
            views.setTextColor(R.id.widget_marks_refresh, colors.accentColor)
            views.setTextColor(R.id.widget_marks_empty, colors.metaColor)
            views.setTextViewText(
                R.id.widget_marks_title,
                if (lang == AppLanguage.RU) "Последние оценки" else "Recent Marks"
            )
            views.setTextViewText(
                R.id.widget_marks_empty,
                if (lang == AppLanguage.RU) "Оценок пока нет. Нажмите обновить."
                else "No marks loaded yet. Tap refresh."
            )

            val serviceIntent = Intent(context, MarksWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widget_marks_list, serviceIntent)
            views.setEmptyView(R.id.widget_marks_list, R.id.widget_marks_empty)

            val refreshIntent = Intent(context, MarksWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPi = PendingIntent.getBroadcast(
                context,
                3011,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_marks_refresh, refreshPi)

            if (openApp) {
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("open_tab", 2)
                }
                val openPi = PendingIntent.getActivity(
                    context,
                    3012,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_marks_root, openPi)
                views.setPendingIntentTemplate(R.id.widget_marks_list, openPi)
            } else {
                views.setOnClickPendingIntent(R.id.widget_marks_root, null)
                views.setPendingIntentTemplate(R.id.widget_marks_list, null)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
