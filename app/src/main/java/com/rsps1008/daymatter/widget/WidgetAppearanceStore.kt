package com.rsps1008.daysmatter.widget

import android.content.Context
import android.graphics.Color

data class WidgetAppearance(
    val backgroundTransparencyPercent: Int,
    val accentColor: Int,
    val category: String? = null,
    val fixedEventId: Long = 0L,
    val textScalePercent: Int = 100,
    val photoVersion: Long = 0L,
    val photo: PhotoStyle = PhotoStyle(),
)

object WidgetAppearanceStore {
    private const val PREFS = "daymatter_widget_appearance"
    private const val KEY_BACKGROUND_TRANSPARENCY = "background_transparency"
    private const val KEY_ACCENT_COLOR = "accent_color"

    private const val DEFAULT_BACKGROUND_TRANSPARENCY = 18
    private const val DEFAULT_ACCENT_COLOR = 0xFFFF3333.toInt()

    fun load(context: Context): WidgetAppearance {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return WidgetAppearance(
            backgroundTransparencyPercent = prefs.getInt(KEY_BACKGROUND_TRANSPARENCY, DEFAULT_BACKGROUND_TRANSPARENCY)
                .coerceIn(0, 100),
            accentColor = prefs.getInt(KEY_ACCENT_COLOR, DEFAULT_ACCENT_COLOR),
            category = prefs.getString("category", null),
            fixedEventId = prefs.getLong("fixed_event", 0L),
            textScalePercent = prefs.getInt("text_scale", 100).coerceIn(85, 115),
            photo = PhotoStyle(
                zoom = prefs.getFloat("photo_zoom", 1f).coerceIn(1f, 3f),
                x = prefs.getFloat("photo_x", .5f).coerceIn(0f, 1f),
                y = prefs.getFloat("photo_y", .5f).coerceIn(0f, 1f),
                brightness = prefs.getInt("photo_light", 0).coerceIn(-100, 100),
                framed = prefs.getBoolean("photo_frame", false),
                cardWidth = prefs.getInt("card_width", 88).coerceIn(60, 98),
                cardHeight = prefs.getInt("card_height", 50).coerceIn(20, 95),
                cardOpacity = prefs.getInt("card_opacity", 82).coerceIn(0, 100),
            ),
            photoVersion = prefs.getLong("photo_version", 0L),
        )
    }

    fun save(context: Context, appearance: WidgetAppearance) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BACKGROUND_TRANSPARENCY, appearance.backgroundTransparencyPercent.coerceIn(0, 100))
            .putInt(KEY_ACCENT_COLOR, appearance.accentColor)
            .putString("category", appearance.category)
            .putLong("fixed_event", appearance.fixedEventId)
            .putInt("text_scale", appearance.textScalePercent)
            .putLong("photo_version", appearance.photoVersion)
            .putFloat("photo_zoom", appearance.photo.zoom)
            .putFloat("photo_x", appearance.photo.x)
            .putFloat("photo_y", appearance.photo.y)
            .putInt("photo_light", appearance.photo.brightness)
            .putBoolean("photo_frame", appearance.photo.framed)
            .putInt("card_width", appearance.photo.cardWidth)
            .putInt("card_height", appearance.photo.cardHeight)
            .putInt("card_opacity", appearance.photo.cardOpacity)
            .apply()
    }

    fun backgroundColor(appearance: WidgetAppearance): Int {
        val opacity = 100 - appearance.backgroundTransparencyPercent.coerceIn(0, 100)
        val alpha = (255 * opacity / 100.0).toInt().coerceIn(0, 255)
        return Color.argb(alpha, Color.red(appearance.accentColor), Color.green(appearance.accentColor), Color.blue(appearance.accentColor))
    }

    fun categoryBackgroundColor(appearance: WidgetAppearance): Int {
        return withAlpha(appearance.accentColor, 220)
    }

    fun iconDayColor(appearance: WidgetAppearance): Int {
        return withAlpha(appearance.accentColor, 180)
    }

    fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }
}
