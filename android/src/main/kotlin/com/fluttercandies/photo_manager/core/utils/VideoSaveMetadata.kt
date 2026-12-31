package com.fluttercandies.photo_manager.core.utils

// ExifInterface does not support video containers. Preserve the existing defaults
// and API 29+ caller-supplied coordinates without parsing a video as an image.
internal fun videoSaveMetadata(
    orientation: Int?,
    latitude: Double?,
    longitude: Double?,
    isAboveAndroidQ: Boolean,
): Pair<Int, DoubleArray?> {
    val latLong = if (isAboveAndroidQ && latitude != null && longitude != null) {
        doubleArrayOf(latitude, longitude)
    } else null
    return Pair(orientation ?: 0, latLong)
}
