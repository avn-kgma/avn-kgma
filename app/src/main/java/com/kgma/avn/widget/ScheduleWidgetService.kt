package com.kgma.avn.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.kgma.avn.R
import com.kgma.avn.api.ScheduleLesson
import com.kgma.avn.data.AuthPreferences
import com.kgma.avn.util.AppLanguage
import com.kgma.avn.util.Translator
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class ScheduleWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return ScheduleFactory(applicationContext)
    }
}

private class ScheduleFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<ScheduleLesson> = emptyList()
    private var lang: AppLanguage = AppLanguage.EN
    private var openApp: Boolean = true
    private var materialYou: Boolean = false
    private val dateFmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)

    override fun onCreate() {}

    override fun onDataSetChanged() {
        val prefs = AuthPreferences(context)
        val (all, l, days) = runBlocking {
            Triple(
                prefs.getCachedScheduleLessons(),
                prefs.getLanguage(),
                prefs.getWidgetScheduleDays()
            )
        }
        openApp = runBlocking { prefs.isWidgetOpenAppEnabled() }
        materialYou = runBlocking { prefs.isWidgetMaterialYouEnabled() }
        lang = l
        val today = LocalDate.now()
        val allowed = (0 until days).map { today.plusDays(it.toLong()).toString() }.toSet()
        items = all.filter { it.dateIso in allowed }
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val lesson = items[position]
        val views = RemoteViews(context.packageName, R.layout.widget_schedule_item)
        val colors = WidgetUpdater.resolveColors(context, materialYou)
        WidgetUpdater.applyBgTint(views, R.id.widget_schedule_item_root, colors.itemBgTint)
        views.setTextColor(R.id.widget_item_time, colors.accentColor)
        views.setTextColor(R.id.widget_item_subject, colors.primaryTextColor)
        views.setTextColor(R.id.widget_item_meta, colors.metaColor)
        views.setTextViewText(R.id.widget_item_time, lesson.timeRange.replace("-", "\n"))
        views.setTextViewText(R.id.widget_item_subject, Translator.tr(lesson.title, lang))

        val today = LocalDate.now()
        val d = runCatching { LocalDate.parse(lesson.dateIso) }.getOrNull()
        val dayStr = when (d) {
            today -> if (lang == AppLanguage.RU) "СЕГОДНЯ" else "TODAY"
            today.plusDays(1) -> if (lang == AppLanguage.RU) "ЗАВТРА" else "TOMORROW"
            null -> lesson.dateIso
            else -> d.format(dateFmt)
        }
        val meta = buildList {
            add(dayStr)
            if (lesson.lessonType.isNotBlank()) add(Translator.tr(lesson.lessonType, lang))
            if (lesson.room.isNotBlank()) add(Translator.tr(lesson.room, lang))
        }.joinToString(" • ")
        views.setTextViewText(R.id.widget_item_meta, meta)
        if (openApp) {
            views.setOnClickFillInIntent(R.id.widget_schedule_item_root, Intent())
        }
        return views
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = false
}
