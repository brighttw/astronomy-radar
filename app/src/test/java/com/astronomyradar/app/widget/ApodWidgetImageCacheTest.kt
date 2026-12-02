package com.astronomyradar.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApodWidgetImageCacheTest {

    @Test
    fun calculateInSampleSize_returnsOneForSmallOrInvalidInputs() {
        assertEquals(1, ApodWidgetImageCache.calculateInSampleSize(400, 300, 640))
        assertEquals(1, ApodWidgetImageCache.calculateInSampleSize(640, 640, 640))
        assertEquals(1, ApodWidgetImageCache.calculateInSampleSize(0, 640, 640))
        assertEquals(1, ApodWidgetImageCache.calculateInSampleSize(-100, 300, 640))
        assertEquals(1, ApodWidgetImageCache.calculateInSampleSize(1000, 1000, 0))
    }

    @Test
    fun calculateInSampleSize_returnsPowerOfTwoForLargeImages() {
        val sampleLandscape = ApodWidgetImageCache.calculateInSampleSize(4096, 2048, 640)
        assertEquals(4, sampleLandscape)
        assertTrue(4096 / sampleLandscape in 640..1280)

        val samplePortrait = ApodWidgetImageCache.calculateInSampleSize(1800, 3600, 640)
        assertEquals(4, samplePortrait)
        assertTrue(3600 / samplePortrait in 640..1280)
    }

    @Test
    fun computeTargetDimensions_preservesAspectRatioAndClampsToMax() {
        assertEquals(640 to 320, ApodWidgetImageCache.computeTargetDimensions(1600, 800, 640))
        assertEquals(320 to 640, ApodWidgetImageCache.computeTargetDimensions(800, 1600, 640))
        assertEquals(400 to 300, ApodWidgetImageCache.computeTargetDimensions(400, 300, 640))
        assertEquals(640 to 1, ApodWidgetImageCache.computeTargetDimensions(6400, 10, 640))
    }

    @Test
    fun isCacheHit_matchesExactNonBlankUrlOnly() {
        val url = "https://apod.nasa.gov/apod/image/orion.jpg"
        assertTrue(ApodWidgetImageCache.isCacheHit(url, url))
        assertFalse(ApodWidgetImageCache.isCacheHit(url, "https://apod.nasa.gov/apod/image/other.jpg"))
        assertFalse(ApodWidgetImageCache.isCacheHit(null, url))
        assertFalse(ApodWidgetImageCache.isCacheHit("", ""))
    }
}
