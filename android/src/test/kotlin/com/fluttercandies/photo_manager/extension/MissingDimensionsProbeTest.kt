package com.fluttercandies.photo_manager.extension

import org.junit.Assert.assertEquals
import org.junit.Test

class MissingDimensionsProbeTest {
    @Test
    fun `disabled probing leaves row dimensions and orientation untouched`() {
        var width = 0
        var height = 24
        var orientation = 90
        var checks = 0
        var reads = 0
        probeMissingDimensionsIfNeeded(
            width, height, enabled = false,
            canOpen = { checks++; true },
        ) {
            reads++
            width = 32
            height = 48
            orientation = 180
        }
        assertEquals(0, checks)
        assertEquals(0, reads)
        assertEquals(0, width)
        assertEquals(24, height)
        assertEquals(90, orientation)
    }

    @Test
    fun `default probing keeps existing metadata fallback for missing dimensions`() {
        var width = 0
        var height = 0
        var orientation = 0
        var checks = 0
        var reads = 0
        probeMissingDimensionsIfNeeded(width, height, canOpen = {
            checks++
            true
        }) {
            reads++
            width = 32
            height = 24
            orientation = 90
        }
        assertEquals(1, checks)
        assertEquals(1, reads)
        assertEquals(32, width)
        assertEquals(24, height)
        assertEquals(90, orientation)
    }

    @Test
    fun `default probing still runs when only one dimension is missing`() {
        for ((width, height) in listOf(0 to 24, 32 to 0)) {
            var reads = 0
            probeMissingDimensionsIfNeeded(width, height, canOpen = { true }) { reads++ }
            assertEquals(1, reads)
        }
    }

    @Test
    fun `known dimensions never need the file existence or metadata check`() {
        probeMissingDimensionsIfNeeded(32, 24,
            canOpen = { throw AssertionError("known dimensions must not inspect the file") },
        ) { throw AssertionError("known dimensions must not invoke metadata reader") }
    }

    @Test
    fun `default probing keeps existing guard against missing files`() {
        var checks = 0
        probeMissingDimensionsIfNeeded(0, 0, canOpen = {
            checks++
            false
        }) { throw AssertionError("dangling row must not invoke metadata reader") }
        assertEquals(1, checks)
    }
}
