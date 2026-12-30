package com.kgma.avn.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.kgma.avn.R

object WidgetUpdater {

    fun refreshScheduleWidgets(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val cn = ComponentName(context, ScheduleWidgetProvider::class.java)
        val ids = mgr.getAppWidgetIds(cn)
        if (ids.isEmpty()) return
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_schedule_list)
        val intent = Intent(context, ScheduleWidgetProvider::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        }
        context.sendBroadcast(intent)
    }

    fun refreshMarksWidgets(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val cn = ComponentName(context, MarksWidgetProvider::class.java)
        val ids = mgr.getAppWidgetIds(cn)
        if (ids.isEmpty()) return
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_marks_list)
        val intent = Intent(context, MarksWidgetProvider::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        }
        context.sendBroadcast(intent)
    }

    fun refreshAllWidgets(context: Context) {
        refreshScheduleWidgets(context)
        refreshMarksWidgets(context)
    }
}
