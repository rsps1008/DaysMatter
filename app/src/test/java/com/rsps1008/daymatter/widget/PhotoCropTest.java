package com.rsps1008.daysmatter.widget;

import org.junit.Test;
import static org.junit.Assert.*;

public class PhotoCropTest {
    @Test public void portraitIsCenteredAndCovered() {
        PhotoCrop crop = new PhotoCrop(100, 200, 320, 60, 1, .5f, .5f);
        assertEquals(0f, crop.left, .001f);
        assertEquals(-290f, crop.top, .001f);
    }

    @Test public void pinchPreservesAnchor() {
        PhotoCrop original = new PhotoCrop(400, 200, 200, 100, 1, .5f, .5f);
        float x = PhotoCrop.position(original.left, 65, 10, 2, 200);
        PhotoCrop zoomed = new PhotoCrop(400, 200, 200, 100, 2, x, .5f);
        assertEquals(75f, zoomed.left + 65 * 2, .001f);
    }

    @Test public void extremeDragsStopAtEdges() {
        assertEquals(0f, PhotoCrop.position(-50, 30, 999, 1, 100), 0f);
        assertEquals(1f, PhotoCrop.position(-50, 30, -999, 1, 100), 0f);
        assertEquals(.5f, PhotoCrop.position(0, 30, 999, 1, 0), 0f);
    }

    @Test public void resizeAlwaysCoversFrame() {
        for (int w : new int[]{56, 216, 320, 720})
            for (int h : new int[]{48, 96, 320, 520})
                for (float z : new float[]{1, 1.7f, 3})
                    for (float x : new float[]{0, .5f, 1}) {
                        PhotoCrop c = new PhotoCrop(731, 1123, w, h, z, x, 1-x);
                        assertTrue(c.left <= 0 && c.top <= 0);
                        assertTrue(c.left + c.scale * 731 >= w - .001f);
                        assertTrue(c.top + c.scale * 1123 >= h - .001f);
                    }
    }
}
