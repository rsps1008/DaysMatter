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
import android.util.TypedValue
import com.rsps1008.daysmatter.alarm.runInBackground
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
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_WIDGET_NEXT_EVENT, ACTION_WIDGET_RESET_NEAREST,
            ACTION_WIDGET_DAILY_REFRESH, Intent.ACTION_DATE_CHANGED,
            AppWidgetManager.ACTION_APPWIDGET_UPDATE -> runInBackground {
                DayMatterRepository.awaitLoaded()
                val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                val requestedIds = if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
                    intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                } else null
                render(context, requestedIds, intent.action, widgetId)
            }
            else -> super.onReceive(context, intent)
        }
    }

    override fun onDisabled(context: Context) {
        cancelDailyRefresh(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { clearSelection(context, it) }
    }

    private fun render(
        context: Context,
        requestedIds: IntArray? = null,
        action: String? = null,
        clickedId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    ) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = requestedIds ?: manager.getAppWidgetIds(ComponentName(context, javaClass))
        if (ids.isEmpty()) {
            cancelDailyRefresh(context)
            return
        }
        val today = LocalDate.now()
        val appearance = WidgetAppearanceStore.load(context)
        val events = widgetEvents(appearance, today)
        val background = roundedBackgroundBitmap(context, WidgetAppearanceStore.backgroundColor(appearance))
        ids.forEach { id ->
            val selectedId = preferences(context).getLong(selectionKey(id), 0L)
            val currentIndex = events.indexOfFirst { it.first.id == selectedId }
            val selected = when {
                events.isEmpty() -> null
                action == ACTION_WIDGET_DAILY_REFRESH -> events.first()
                id == clickedId && action == ACTION_WIDGET_RESET_NEAREST -> events.first()
                id == clickedId && action == ACTION_WIDGET_NEXT_EVENT -> events[(currentIndex + 1) % events.size]
                else -> events.getOrNull(currentIndex) ?: events.first()
            }
            if (selected == null) {
                if (selectedId != 0L) clearSelection(context, id)
            } else if (selected.first.id != selectedId) {
                saveSelection(context, id, selected.first.id)
            }
            updateWidget(context, manager, id, appearance, background, selected, today)
        }
        scheduleNextDailyRefresh(context)
    }

    private fun updateWidget(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int,
        appearance: WidgetAppearance,
        background: Bitmap,
        selected: Pair<EventItem, LocalDate>?,
        today: LocalDate,
    ) {
        val remoteViews = RemoteViews(context.packageName, R.layout.widget_daymatter)
        val scale = appearance.textScalePercent / 100f
        fun textSize(id: Int, size: Float) = remoteViews.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, size * scale)
        textSize(R.id.widgetTitle, 16f)
        textSize(R.id.widgetCategory, 11f)
        textSize(R.id.widgetSubtitle, 13f)
        textSize(R.id.widgetCountdownNumber, 21f)
        textSize(R.id.widgetCountdownUnit, 15f)
        val titleColor = Color.WHITE
        val subtitleColor = Color.parseColor("#F1F5F9")
        val categoryTextColor = Color.parseColor("#D9E2F2")
        val iconDayColor = Color.parseColor("#993A3A3A")
        val countdownNumberColor = Color.parseColor("#FF3333")
        val event = selected?.first
        remoteViews.setImageViewBitmap(R.id.widgetBackground, background)
        if (event == null) {
            remoteViews.setTextViewText(R.id.widgetTitle, UiText.widgetEmptyTitle())
            remoteViews.setTextViewText(R.id.widgetCategory, UiText.widgetEmptyCategory())
            remoteViews.setTextViewText(R.id.widgetSubtitle, UiText.widgetEmptySubtitle())
            remoteViews.setTextViewText(R.id.widgetIconDay, "")
            remoteViews.setTextViewText(R.id.widgetCountdownNumber, "0")
            remoteViews.setTextViewText(R.id.widgetCountdownUnit, UiText.widgetUnit(0))
        } else {
            val countdown = CountdownLogic.resolveCountdown(event, today, selected.second)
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

    private fun widgetEvents(appearance: WidgetAppearance, today: LocalDate): List<Pair<EventItem, LocalDate>> {
        val eligible = DayMatterRepository.currentEvents().filter { it.showInWidget }
        val fixed = eligible.firstOrNull { it.id == appearance.fixedEventId }
        if (fixed != null) {
            val date = CountdownLogic.resolveTargetDate(fixed, today)
            if (!date.isBefore(today)) return listOf(fixed to date)
        }
        return CountdownLogic.sortedTargets(
            eligible.filter { appearance.category == null || it.category.name == appearance.category },
            today,
        ).takeWhile { !it.second.isBefore(today) }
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
            DayMatterWidgetProvider().render(context)
        }

        fun refreshToNearestAndUpdate(context: Context) {
            DayMatterWidgetProvider().render(context, action = ACTION_WIDGET_DAILY_REFRESH)
        }

        fun pinEventToWidget(context: Context, eventId: Long) {
            DayMatterWidgetProvider().saveSelectionForAllWidgets(context, eventId)
            requestUpdate(context)
        }

        fun isNearestWidgetEvent(context: Context, eventId: Long): Boolean {
            return DayMatterWidgetProvider().widgetEvents(WidgetAppearanceStore.load(context), LocalDate.now()).firstOrNull()?.first?.id == eventId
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
