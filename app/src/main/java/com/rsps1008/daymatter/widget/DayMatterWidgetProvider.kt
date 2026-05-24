package com.rsps1008.daysmatter.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import com.rsps1008.daysmatter.MainActivity
import com.rsps1008.daysmatter.R
import com.rsps1008.daysmatter.data.CountdownLogic
import com.rsps1008.daysmatter.data.DayMatterRepository
import com.rsps1008.daysmatter.data.EventItem
import com.rsps1008.daysmatter.ui.UiText
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class DayMatterWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateWidget(context, appWidgetManager, it) }
        scheduleNextDailyRefresh(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleNextDailyRefresh(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelDailyRefresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        when (action) {
            ACTION_WIDGET_NEXT_EVENT -> {
                val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    advanceWidgetSelection(context, widgetId)
                }
                requestUpdate(context)
            }
            ACTION_WIDGET_RESET_NEAREST -> {
                val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    resetWidgetSelection(context, widgetId)
                }
                requestUpdate(context)
            }
            ACTION_WIDGET_DAILY_REFRESH -> {
                refreshToNearestAndUpdate(context)
            }
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AppWidgetManager.ACTION_APPWIDGET_UPDATE -> {
                refreshToNearestAndUpdate(context)
            }
        }
    }

    private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val remoteViews = RemoteViews(context.packageName, R.layout.widget_daymatter)
        val appearance = WidgetAppearanceStore.load(context)
        val backgroundColor = WidgetAppearanceStore.backgroundColor(appearance)
        val titleColor = Color.WHITE
        val subtitleColor = Color.parseColor("#F1F5F9")
        val categoryTextColor = Color.parseColor("#D9E2F2")
        val iconDayColor = Color.parseColor("#993A3A3A")
        val countdownNumberColor = Color.parseColor("#FF3333")
        val event = resolveCurrentEvent(context, widgetId)
        remoteViews.setImageViewBitmap(R.id.widgetBackground, roundedBackgroundBitmap(context, backgroundColor))
        if (event == null) {
            remoteViews.setTextViewText(R.id.widgetTitle, UiText.widgetEmptyTitle())
            remoteViews.setTextViewText(R.id.widgetCategory, UiText.widgetEmptyCategory())
            remoteViews.setTextViewText(R.id.widgetSubtitle, UiText.widgetEmptySubtitle())
            remoteViews.setTextViewText(R.id.widgetIconDay, "")
            remoteViews.setTextViewText(R.id.widgetCountdownNumber, "0")
            remoteViews.setTextViewText(R.id.widgetCountdownUnit, UiText.widgetUnit(0))
        } else {
            val countdown = CountdownLogic.resolveCountdown(event)
            val countNumber = when {
                countdown.days == 0L -> "0"
                else -> kotlin.math.abs(countdown.days).toString()
            }
            remoteViews.setTextViewText(R.id.widgetTitle, event.title)
            remoteViews.setTextViewText(R.id.widgetCategory, event.category.label)
            remoteViews.setTextViewText(R.id.widgetSubtitle, countdown.targetDate.format(widgetDateFormatter()))
            remoteViews.setTextViewText(R.id.widgetIconDay, event.date.dayOfMonth.toString())
            remoteViews.setTextViewText(R.id.widgetCountdownNumber, countNumber)
            remoteViews.setTextViewText(R.id.widgetCountdownUnit, UiText.widgetUnit(countdown.days))
        }
        remoteViews.setTextColor(R.id.widgetTitle, titleColor)
        remoteViews.setTextColor(R.id.widgetSubtitle, subtitleColor)
        remoteViews.setTextColor(R.id.widgetCategory, categoryTextColor)
        remoteViews.setTextColor(R.id.widgetIconDay, iconDayColor)
        remoteViews.setTextColor(R.id.widgetCountdownNumber, countdownNumberColor)
        remoteViews.setTextColor(R.id.widgetCountdownUnit, Color.WHITE)
        val launchIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val nextIntent = widgetBroadcastIntent(context, widgetId, ACTION_WIDGET_NEXT_EVENT)
        val resetIntent = widgetBroadcastIntent(context, widgetId, ACTION_WIDGET_RESET_NEAREST)
        remoteViews.setOnClickPendingIntent(
            R.id.widgetIcon,
            launchIntent
        )
        remoteViews.setOnClickPendingIntent(
            R.id.widgetIconContainer,
            launchIntent
        )
        remoteViews.setOnClickPendingIntent(
            R.id.widgetIconDay,
            launchIntent
        )
        remoteViews.setOnClickPendingIntent(
            R.id.widgetRoot,
            nextIntent
        )
        remoteViews.setOnClickPendingIntent(
            R.id.widgetTitle,
            nextIntent
        )
        remoteViews.setOnClickPendingIntent(
            R.id.widgetCategory,
            nextIntent
        )
        remoteViews.setOnClickPendingIntent(
            R.id.widgetSubtitle,
            nextIntent
        )
        remoteViews.setOnClickPendingIntent(
            R.id.widgetCountdownNumber,
            resetIntent
        )
        remoteViews.setOnClickPendingIntent(
            R.id.widgetCountdownUnit,
            resetIntent
        )
        manager.updateAppWidget(widgetId, remoteViews)
    }

    private fun roundedBackgroundBitmap(context: Context, color: Int): Bitmap {
        val density = context.resources.displayMetrics.density
        val width = (320 * density).toInt().coerceAtLeast(320)
        val height = (96 * density).toInt().coerceAtLeast(96)
        val radius = 18f * density
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
            }
            canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, paint)
        }
    }

    private fun resolveCurrentEvent(context: Context, widgetId: Int): EventItem? {
        val events = widgetEvents()
        if (events.isEmpty()) {
            clearSelection(context, widgetId)
            return null
        }

        val selectedId = preferences(context).getLong(selectionKey(widgetId), 0L)
        val selected = events.firstOrNull { it.id == selectedId }
        if (selected != null) {
            return selected
        }

        val nearest = events.first()
        saveSelection(context, widgetId, nearest.id)
        return nearest
    }

    private fun advanceWidgetSelection(context: Context, widgetId: Int): EventItem? {
        val events = widgetEvents()
        if (events.isEmpty()) {
            clearSelection(context, widgetId)
            return null
        }

        val currentId = preferences(context).getLong(selectionKey(widgetId), 0L)
        val currentIndex = events.indexOfFirst { it.id == currentId }
        val nextIndex = if (currentIndex >= 0) {
            (currentIndex + 1) % events.size
        } else {
            0
        }
        val next = events[nextIndex]
        saveSelection(context, widgetId, next.id)
        return next
    }

    private fun resetWidgetSelection(context: Context, widgetId: Int): EventItem? {
        val events = widgetEvents()
        if (events.isEmpty()) {
            clearSelection(context, widgetId)
            return null
        }

        val nearest = events.first()
        saveSelection(context, widgetId, nearest.id)
        return nearest
    }

    private fun widgetEvents(): List<EventItem> {
        return DayMatterRepository.currentEvents()
            .filter { it.showInWidget }
            .filter { CountdownLogic.resolveCountdown(it).days >= 0L }
            .sortedWith(compareBy<EventItem> { CountdownLogic.resolveCountdown(it).days }.thenBy { it.title })
    }

    private fun widgetBroadcastIntent(context: Context, widgetId: Int, action: String): PendingIntent {
        val intent = Intent(context, DayMatterWidgetProvider::class.java).apply {
            this.action = action
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
        val requestCode = widgetRequestCode(widgetId, action)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun preferences(context: Context): SharedPreferences {
        return context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
    }

    private fun saveSelection(context: Context, widgetId: Int, eventId: Long) {
        preferences(context).edit().putLong(selectionKey(widgetId), eventId).apply()
    }

    private fun saveSelectionForAllWidgets(context: Context, eventId: Long) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, DayMatterWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        ids.forEach { widgetId ->
            saveSelection(context, widgetId, eventId)
        }
    }

    private fun clearSelection(context: Context, widgetId: Int) {
        preferences(context).edit().remove(selectionKey(widgetId)).apply()
    }

    private fun selectionKey(widgetId: Int): String {
        return "${SELECTION_PREFIX}_$widgetId"
    }

    private fun widgetRequestCode(widgetId: Int, action: String): Int {
        return 31 * widgetId + action.hashCode()
    }

    private fun widgetDateFormatter(): DateTimeFormatter {
        return if (Locale.getDefault().language.startsWith("en")) {
            DateTimeFormatter.ofPattern("yyyy/M/d EEE", Locale.ENGLISH)
        } else {
            DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.TAIWAN)
        }
    }

    companion object {
        private const val WIDGET_PREFS = "daymatter_widget_state"
        private const val SELECTION_PREFIX = "selected_event_id"
        private const val DAILY_REFRESH_REQUEST_CODE = 2801
        private const val DAILY_REFRESH_WINDOW_MILLIS = 15 * 60 * 1000L
        private const val ACTION_WIDGET_NEXT_EVENT = "com.rsps1008.daysmatter.widget.ACTION_WIDGET_NEXT_EVENT"
        private const val ACTION_WIDGET_RESET_NEAREST = "com.rsps1008.daysmatter.widget.ACTION_WIDGET_RESET_NEAREST"
        private const val ACTION_WIDGET_DAILY_REFRESH = "com.rsps1008.daysmatter.widget.ACTION_WIDGET_DAILY_REFRESH"

        fun requestUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, DayMatterWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                DayMatterWidgetProvider().onUpdate(context, manager, ids)
            } else {
                cancelDailyRefresh(context)
            }
        }

        fun refreshToNearestAndUpdate(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, DayMatterWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) {
                cancelDailyRefresh(appContext)
                return
            }

            val provider = DayMatterWidgetProvider()
            ids.forEach { widgetId ->
                provider.resetWidgetSelection(appContext, widgetId)
            }
            provider.onUpdate(appContext, manager, ids)
        }

        fun pinEventToWidget(context: Context, eventId: Long) {
            DayMatterWidgetProvider().saveSelectionForAllWidgets(context, eventId)
            requestUpdate(context)
        }

        fun isNearestWidgetEvent(context: Context, eventId: Long): Boolean {
            return DayMatterWidgetProvider().widgetEvents().firstOrNull()?.id == eventId
        }

        fun scheduleNextDailyRefresh(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, DayMatterWidgetProvider::class.java)
            if (manager.getAppWidgetIds(component).isEmpty()) {
                cancelDailyRefresh(appContext)
                return
            }

            val triggerAt = LocalDate.now()
                .plusDays(1)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            val alarmManager = appContext.getSystemService(AlarmManager::class.java)
            alarmManager.setWindow(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                DAILY_REFRESH_WINDOW_MILLIS,
                dailyRefreshIntent(appContext),
            )
        }

        private fun cancelDailyRefresh(context: Context) {
            val alarmManager = context.getSystemService(AlarmManager::class.java)
            alarmManager.cancel(dailyRefreshIntent(context.applicationContext))
        }

        private fun dailyRefreshIntent(context: Context): PendingIntent {
            val intent = Intent(context, DayMatterWidgetProvider::class.java).apply {
                action = ACTION_WIDGET_DAILY_REFRESH
            }
            return PendingIntent.getBroadcast(
                context,
                DAILY_REFRESH_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
