package com.rsps1008.daysmatter.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.TypedValue
import android.widget.RemoteViews
import com.rsps1008.daysmatter.R
import com.rsps1008.daysmatter.data.CountdownLogic
import com.rsps1008.daysmatter.data.EventItem
import com.rsps1008.daysmatter.ui.UiText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun widgetCandidates(
    upcoming: List<Pair<EventItem, LocalDate>>,
    appearance: WidgetAppearance,
): List<Pair<EventItem, LocalDate>> {
    val fixed = upcoming.firstOrNull { it.first.id == appearance.fixedEventId }
    if (fixed != null) return listOf(fixed)
    val category = appearance.category ?: return upcoming
    return upcoming.filter { it.first.category.name == category }
}

internal fun createWidgetViews(
    context: Context,
    appearance: WidgetAppearance,
    background: Bitmap,
    selected: Pair<EventItem, LocalDate>?,
    today: LocalDate,
): RemoteViews {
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
    return remoteViews
}

internal fun createWidgetBackground(context: Context, color: Int, photoVersion: Long = 0L): Bitmap {
    val density = context.resources.displayMetrics.density
    val width = (320 * density).toInt().coerceAtLeast(320)
    val height = (96 * density).toInt().coerceAtLeast(96)
    val radius = 18f * density
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val photo = if (photoVersion != 0L) BitmapFactory.decodeFile(widgetPhotoFile(context).path) else null
        if (photo != null) {
            val scale = maxOf(width.toFloat() / photo.width, height.toFloat() / photo.height)
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate((width - photo.width * scale) / 2f, (height - photo.height * scale) / 2f)
            }
            paint.shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
            paint.alpha = Color.alpha(color)
        } else {
            paint.color = color
        }
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, paint)
        photo?.recycle()
    }
}

private fun widgetDateFormatter(): DateTimeFormatter {
    return if (Locale.getDefault().language.startsWith("en")) {
        DateTimeFormatter.ofPattern("yyyy/M/d EEE", Locale.ENGLISH)
    } else {
        DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.TAIWAN)
    }
}
