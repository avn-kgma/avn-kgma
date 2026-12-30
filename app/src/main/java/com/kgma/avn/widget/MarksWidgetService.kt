package com.kgma.avn.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.kgma.avn.R
import com.kgma.avn.data.AuthPreferences
import com.kgma.avn.model.WidgetMarkItem
import com.kgma.avn.util.AppLanguage
import com.kgma.avn.util.Translator
import kotlinx.coroutines.runBlocking

class MarksWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return MarksFactory(applicationContext)
    }
}

private class MarksFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<WidgetMarkItem> = emptyList()
    private var lang: AppLanguage = AppLanguage.EN
    private var openApp: Boolean = true
    private var materialYou: Boolean = false

    override fun onCreate() {}

    override fun onDataSetChanged() {
        val prefs = AuthPreferences(context)
        val (cached, selected, l) = runBlocking {
            Triple(
                prefs.getCachedWidgetMarks(),
                prefs.getWidgetMarkSubjects(),
                prefs.getLanguage()
            )
        }
        openApp = runBlocking { prefs.isWidgetOpenAppEnabled() }
        materialYou = runBlocking { prefs.isWidgetMaterialYouEnabled() }
        lang = l
        items = if (selected.isEmpty()) {
            cached
        } else {
            cached.filter { it.subject in selected }
        }
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val m = items[position]
        val views = RemoteViews(context.packageName, R.layout.widget_marks_item)
        val colors = WidgetUpdater.resolveColors(context, materialYou)
        WidgetUpdater.applyBgTint(views, R.id.widget_marks_item_root, colors.itemBgTint)
        views.setTextColor(R.id.widget_mark_subject, colors.primaryTextColor)
        views.setTextColor(R.id.widget_mark_meta, colors.metaColor)
        views.setTextViewText(R.id.widget_mark_subject, Translator.tr(m.subject, lang))

        val meta = buildList {
            if (m.visitDate.isNotBlank()) add(m.visitDate)
            if (m.lessonType.isNotBlank()) add(Translator.tr(m.lessonType, lang))
        }.joinToString(" • ")
        views.setTextViewText(R.id.widget_mark_meta, meta)

        val markLabel = Translator.tr(m.otsenka, lang).ifBlank { "${m.scoreBall.toInt()}" }
        views.setTextViewText(R.id.widget_mark_value, markLabel)

        val num = m.otsenka.trim().toIntOrNull()
        val color = when {
            num == null -> Color.parseColor("#FB7185")
            num >= 4 -> Color.parseColor("#4ADE80")
            num == 3 -> Color.parseColor("#FBBF24")
            else -> Color.parseColor("#FB7185")
        }
        views.setTextColor(R.id.widget_mark_value, color)
        if (openApp) {
            views.setOnClickFillInIntent(R.id.widget_marks_item_root, Intent())
        }
        return views
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = false
}
