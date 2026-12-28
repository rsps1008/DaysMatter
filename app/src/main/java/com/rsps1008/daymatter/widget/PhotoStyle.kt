package com.rsps1008.daysmatter.widget

import java.io.Serializable

data class PhotoStyle(
    val zoom: Float = 1f,
    val x: Float = .5f,
    val y: Float = .5f,
    val brightness: Int = 0,
    val framed: Boolean = false,
    val cardWidth: Int = 88,
    val cardHeight: Int = 50,
    val cardOpacity: Int = 82,
) : Serializable {
    fun transform(
        sourceWidth: Int, sourceHeight: Int, width: Float, height: Float,
        centerX: Float, centerY: Float, panX: Float, panY: Float, factor: Float,
    ): PhotoStyle {
        val nextZoom = (zoom * factor).coerceIn(1f, 3f)
        val old = PhotoCrop(sourceWidth, sourceHeight, width, height, zoom, x, y)
        val next = PhotoCrop(sourceWidth, sourceHeight, width, height, nextZoom, x, y)
        val ratio = nextZoom / zoom
        return copy(
            zoom = nextZoom,
            x = PhotoCrop.position(old.left, centerX, panX, ratio, next.overflowX),
            y = PhotoCrop.position(old.top, centerY, panY, ratio, next.overflowY),
        )
    }
}
