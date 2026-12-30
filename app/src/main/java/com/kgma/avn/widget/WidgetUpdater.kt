package com.kgma.avn.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import com.kgma.avn.R

data class WidgetThemeColors(
    val bgTint: ColorStateList?,
    val itemBgTint: ColorStateList?,
    val titleColor: Int,
    val primaryTextColor: Int,
    val metaColor: Int,
    val accentColor: Int
)

object WidgetUpdater {

    fun resolveColors(context: Context, useMaterialYou: Boolean): WidgetThemeColors {
        if (useMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val isNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val bgBase = context.getColor(
                if (isNight) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_50
            )
            val itemBase = context.getColor(
                if (isNight) android.R.color.system_neutral2_800 else android.R.color.system_accent1_100
            )
            val title = context.getColor(
                if (isNight) android.R.color.system_accent1_200 else android.R.color.system_accent1_700
            )
            val primaryText = context.getColor(
                if (isNight) android.R.color.system_neutral1_50 else android.R.color.system_neutral1_900
            )
            val meta = context.getColor(
                if (isNight) android.R.color.system_neutral2_200 else android.R.color.system_neutral2_700
            )
            return WidgetThemeColors(
                bgTint = ColorStateList.valueOf(ColorUtils.setAlphaComponent(bgBase, 240)),
                itemBgTint = ColorStateList.valueOf(ColorUtils.setAlphaComponent(itemBase, 225)),
                titleColor = title,
                primaryTextColor = primaryText,
                metaColor = meta,
                accentColor = title
            )
        }
        return WidgetThemeColors(
            bgTint = null,
            itemBgTint = null,
            titleColor = Color.parseColor("#EDE9FE"),
            primaryTextColor = Color.WHITE,
            metaColor = Color.parseColor("#C4B5FD"),
            accentColor = Color.parseColor("#D8B4FE")
        )
    }

    fun applyBgTint(views: RemoteViews, viewId: Int, tint: ColorStateList?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorStateList(viewId, "setBackgroundTintList", tint)
        }
    }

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
