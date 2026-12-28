package com.rsps1008.daysmatter.widget;

/** Offsets are fractions of the overflow, so a resize cannot expose a blank edge. */
public final class PhotoCrop {
    public final float scale, overflowX, overflowY, left, top;

    public PhotoCrop(int sourceWidth, int sourceHeight, float width, float height,
                     float zoom, float x, float y) {
        scale = Math.max(width / sourceWidth, height / sourceHeight) * clamp(zoom, 1f, 3f);
        overflowX = Math.max(0f, sourceWidth * scale - width);
        overflowY = Math.max(0f, sourceHeight * scale - height);
        left = -overflowX * clamp(x, 0f, 1f);
        top = -overflowY * clamp(y, 0f, 1f);
    }

    /** Keep the source point under the previous pinch centroid under the new centroid. */
    public static float position(float oldOrigin, float centroid, float pan, float ratio, float overflow) {
        if (overflow < 0.001f) return 0.5f;
        return clamp(((centroid - oldOrigin) * ratio - centroid - pan) / overflow, 0f, 1f);
    }

    private static float clamp(float value, float min, float max) {
        return Math.min(max, Math.max(min, value));
    }
}
