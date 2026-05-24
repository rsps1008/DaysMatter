package com.rsps1008.daysmatter.widget

import android.content.Context
import android.graphics.Color

data class WidgetAppearance(
    val backgroundTransparencyPercent: Int,
    val accentColor: Int,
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
        )
    }

    fun save(context: Context, appearance: WidgetAppearance) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BACKGROUND_TRANSPARENCY, appearance.backgroundTransparencyPercent.coerceIn(0, 100))
            .putInt(KEY_ACCENT_COLOR, appearance.accentColor)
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
