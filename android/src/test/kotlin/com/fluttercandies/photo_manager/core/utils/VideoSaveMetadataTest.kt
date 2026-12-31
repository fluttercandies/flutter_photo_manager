package com.fluttercandies.photo_manager.core.utils

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoSaveMetadataTest {
    @Test
    fun usesDefaultOrientationWithoutExifOnBothApiLevels() {
        for (isAboveAndroidQ in listOf(false, true)) {
            val (rotation, location) = videoSaveMetadata(null, null, null, isAboveAndroidQ)
            assertEquals(0, rotation)
            assertNull(location)
        }
    }

    @Test
    fun preservesExplicitOrientationOnBothApiLevels() {
        for (isAboveAndroidQ in listOf(false, true)) {
            for (orientation in listOf(0, 90, 180, 270)) {
                val (rotation, _) = videoSaveMetadata(orientation, null, null, isAboveAndroidQ)
                assertEquals(orientation, rotation)
            }
        }
    }

    @Test
    fun keepsCompleteCallerCoordinatesOnAndroidQAndLater() {
        val (_, location) = videoSaveMetadata(90, 0.0, -122.084, true)
        assertArrayEquals(doubleArrayOf(0.0, -122.084), location, 0.0)
    }

    @Test
    fun ignoresIncompleteCallerCoordinatesOnAndroidQAndLater() {
        assertNull(videoSaveMetadata(null, 37.4219, null, true).second)
        assertNull(videoSaveMetadata(null, null, -122.084, true).second)
    }

    @Test
    fun doesNotIntroduceCallerCoordinatesOnPreAndroidQ() {
        assertNull(videoSaveMetadata(270, 37.4219, -122.084, false).second)
        assertNull(videoSaveMetadata(null, 37.4219, null, false).second)
        assertNull(videoSaveMetadata(null, null, -122.084, false).second)
    }
}
