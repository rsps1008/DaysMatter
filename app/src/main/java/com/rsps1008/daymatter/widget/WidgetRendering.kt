package com.rsps1008.daysmatter.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.ColorMatrixColorFilter
import android.os.Bundle
import android.util.Size
import kotlin.math.roundToInt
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
    photo: Bitmap?,
    selected: Pair<EventItem, LocalDate>?,
    today: LocalDate,
    size: Size,
    preview: Boolean = false,
): RemoteViews {
    val remoteViews = RemoteViews(context.packageName, R.layout.widget_daymatter)
    val scale = appearance.textScalePercent / 100f
    fun textSize(id: Int, size: Float) = remoteViews.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, size * scale)
    textSize(R.id.widgetTitle, 16f)
    textSize(R.id.widgetCategory, 11f)
    textSize(R.id.widgetSubtitle, 13f)
    textSize(R.id.widgetCountdownNumber, 21f)
    textSize(R.id.widgetCountdownUnit, 15f)
    val framed = photo != null && appearance.photo.framed
    val lightCard = framed && appearance.photo.cardOpacity >= 50 && Color.luminance(appearance.accentColor) > .42f
    val titleColor = if (lightCard) Color.BLACK else Color.WHITE
    val subtitleColor = if (lightCard) Color.DKGRAY else Color.parseColor("#F1F5F9")
    val categoryTextColor = Color.parseColor("#D9E2F2")
    val iconDayColor = Color.parseColor("#993A3A3A")
    val countdownNumberColor = if (framed) titleColor else Color.parseColor("#FF3333")
    val event = selected?.first
    val density = context.resources.displayMetrics.density
    val (dx, dy) = cardInsets(appearance, photo, size)
    val horizontal = ((8 + dx) * density).roundToInt()
    val vertical = ((1 + dy) * density).roundToInt()
    remoteViews.setViewPadding(R.id.widgetContent, horizontal, vertical, horizontal, vertical)
    if (preview) {
        remoteViews.setImageViewResource(R.id.widgetBackground, 0)
    } else {
        // Keep RemoteViews payload bounded even for full-screen tablet widgets.
        val pixelsPerDp = minOf(density, 960f / maxOf(size.width, size.height))
        val width = (size.width * pixelsPerDp).roundToInt().coerceAtLeast(1)
        val height = (size.height * pixelsPerDp).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        drawWidgetBackground(Canvas(bitmap), appearance, photo, size)
        remoteViews.setImageViewBitmap(R.id.widgetBackground, bitmap)
    }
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
    remoteViews.setTextColor(R.id.widgetCountdownUnit, titleColor)
    return remoteViews
}

internal fun widgetSize(context: Context, options: Bundle): Size {
    val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val w = if (landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
    val h = if (landscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
    val width = options.getInt(w)
    val height = options.getInt(h)
    return if (width > 0 && height > 0) Size(width, height) else Size(320, 56)
}

internal fun loadWidgetPhoto(context: Context, version: Long): Bitmap? =
    if (version == 0L) null else BitmapFactory.decodeFile(widgetPhotoFile(context).path)

private fun cardInsets(appearance: WidgetAppearance, photo: Bitmap?, size: Size): Pair<Int, Int> {
    val style = appearance.photo
    if (photo == null || !style.framed) return 0 to 0
    // Reserve space for the icon, two text rows and countdown in single-row launchers.
    fun inset(total: Int, percent: Int, minimum: Int) =
        minOf(total * (100 - percent) / 200, (total - minimum).coerceAtLeast(0) / 2)
    return inset(size.width, style.cardWidth, 216) to
        inset(size.height, style.cardHeight, maxOf(44, appearance.textScalePercent * 46 / 100))
}

internal fun drawWidgetBackground(
    canvas: Canvas, appearance: WidgetAppearance, photo: Bitmap?, size: Size,
    width: Float = canvas.width.toFloat(), height: Float = canvas.height.toFloat(),
) {
    val density = width / size.width
    val radius = 18f * density
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val color = WidgetAppearanceStore.backgroundColor(appearance)
    val style = appearance.photo
    if (photo == null) {
        paint.color = color
    } else {
        val crop = PhotoCrop(photo.width, photo.height, width, height, style.zoom, style.x, style.y)
        val matrix = Matrix().apply {
            setScale(crop.scale, crop.scale)
            postTranslate(crop.left, crop.top)
        }
        paint.shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
        paint.alpha = Color.alpha(color)
        val offset = style.brightness * 1.5f
        paint.colorFilter = ColorMatrixColorFilter(floatArrayOf(
            1f, 0f, 0f, 0f, offset,
            0f, 1f, 0f, 0f, offset,
            0f, 0f, 1f, 0f, offset,
            0f, 0f, 0f, 1f, 0f,
        ))
    }
    val rect = RectF(0f, 0f, width, height)
    canvas.drawRoundRect(rect, radius, radius, paint)
    if (photo != null && style.framed) {
        val (dx, dy) = cardInsets(appearance, photo, size)
        rect.inset(dx * density, dy * height / size.height)
        paint.shader = null
        paint.colorFilter = null
        paint.color = WidgetAppearanceStore.withAlpha(appearance.accentColor, style.cardOpacity * 255 / 100)
        canvas.drawRoundRect(rect, radius, radius, paint)
    }
}

private fun widgetDateFormatter(): DateTimeFormatter {
    return if (Locale.getDefault().language.startsWith("en")) {
        DateTimeFormatter.ofPattern("yyyy/M/d EEE", Locale.ENGLISH)
    } else {
        DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.TAIWAN)
    }
}
