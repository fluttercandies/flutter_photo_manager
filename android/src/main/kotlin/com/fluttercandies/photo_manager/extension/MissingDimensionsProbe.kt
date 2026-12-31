package com.fluttercandies.photo_manager.extension

/** Probe only when a caller requires missing dimensions and the referenced file can be opened. */
internal inline fun probeMissingDimensionsIfNeeded(
    width: Int,
    height: Int,
    enabled: Boolean = true,
    canOpen: () -> Boolean,
    probe: () -> Unit,
) {
    if (enabled && (width == 0 || height == 0) && canOpen()) {
        probe()
    }
}
