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
import com.kgma.avn.api.KgmaScheduleClient
import com.kgma.avn.data.AuthPreferences
import com.kgma.avn.util.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = AuthPreferences(context)
        val (openApp, lang, days, materialYou) = runBlocking {
            val a = prefs.isWidgetOpenAppEnabled()
            val b = prefs.getLanguage()
            val c = prefs.getWidgetScheduleDays()
            val d = prefs.isWidgetMaterialYouEnabled()
            listOf(a, b, c, d)
        }
        for (appWidgetId in appWidgetIds) {
            updateWidget(
                context,
                appWidgetManager,
                appWidgetId,
                openApp as Boolean,
                lang as AppLanguage,
                days as Int,
                materialYou as Boolean
            )
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val prefs = AuthPreferences(context)
                    val saved = prefs.getSavedKgmaSelection()
                    val groupId = saved.getOrNull(3).orEmpty()
                    if (groupId.isNotBlank()) {
                        val lessons = KgmaScheduleClient().fetchSchedule(groupId)
                        prefs.saveCachedScheduleLessons(lessons)
                    }
                    val mgr = AppWidgetManager.getInstance(context)
                    val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
                    mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_schedule_list)
                    onUpdate(context, mgr, ids)
                }
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.kgma.avn.widget.ACTION_REFRESH_SCHEDULE"

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            openApp: Boolean,
            lang: AppLanguage,
            days: Int = 3,
            materialYou: Boolean = false
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)
            val colors = WidgetUpdater.resolveColors(context, materialYou)
            WidgetUpdater.applyBgTint(views, R.id.widget_schedule_root, colors.bgTint)
            WidgetUpdater.applyBgTint(views, R.id.widget_schedule_refresh, colors.itemBgTint)
            views.setTextColor(R.id.widget_schedule_title, colors.titleColor)
            views.setTextColor(R.id.widget_schedule_refresh, colors.accentColor)
            views.setTextColor(R.id.widget_schedule_empty, colors.metaColor)
            val titleText = if (lang == AppLanguage.RU) {
                if (days <= 1) "Расписание (Сегодня)" else "Расписание (Сегодня + ${days - 1} дн.)"
            } else {
                if (days <= 1) "Schedule (Today)" else "Schedule (Today + ${days - 1} Days)"
            }
            views.setTextViewText(R.id.widget_schedule_title, titleText)
            views.setTextViewText(
                R.id.widget_schedule_empty,
                if (lang == AppLanguage.RU) "Нет занятий на ближайшие $days дн." else "No classes for the next $days day(s)."
            )

            val serviceIntent = Intent(context, ScheduleWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widget_schedule_list, serviceIntent)
            views.setEmptyView(R.id.widget_schedule_list, R.id.widget_schedule_empty)

            val refreshIntent = Intent(context, ScheduleWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPi = PendingIntent.getBroadcast(
                context,
                3001,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_schedule_refresh, refreshPi)

            if (openApp) {
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("open_tab", 1)
                }
                val openPi = PendingIntent.getActivity(
                    context,
                    3002,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_schedule_root, openPi)
                views.setPendingIntentTemplate(R.id.widget_schedule_list, openPi)
            } else {
                views.setOnClickPendingIntent(R.id.widget_schedule_root, null)
                views.setPendingIntentTemplate(R.id.widget_schedule_list, null)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
