package com.fluttercandies.photo_manager.extension

import android.content.ContentResolver
import android.content.ContextWrapper
import android.database.Cursor
import android.provider.MediaStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.lang.reflect.Proxy

/** Exercises the real cursor conversion with synthetic MediaStore rows, not Android native decoders. */
class MissingDimensionsCursorTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private class RecordingContext : ContextWrapper(null) {
        var resolverRequests = 0
        override fun getContentResolver(): ContentResolver {
            resolverRequests++
            throw AssertionError("metadata probe was not expected")
        }
    }

    private val context = RecordingContext()

    @Test
    fun `disabled probe preserves image and video row fields including partial dimensions and orientation`() {
        val image = MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
        val video = MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
        for (type in listOf(image, video)) {
            val path = tmp.newFile("asset-$type").path
            val asset = row(path, 0, 24, type).toAssetEntity(context, probeMissingDimensions = false)!!
            assertEquals(7L, asset.id)
            assertEquals(path, asset.path)
            assertEquals(0, asset.width)
            assertEquals(24, asset.height)
            assertEquals(90, asset.orientation)
            assertEquals(123L, asset.modifiedDate)
            assertEquals("asset", asset.displayName)
            assertEquals(if (type == video) 2 else 1, asset.type)
        }
        assertEquals(0, context.resolverRequests)
    }

    @Test
    fun `default video path still invokes metadata retriever but disabled path does not`() {
        // The AGP unit-test mockable Android retriever returns null for metadata.
        // The existing default behavior therefore leaves both dimensions at zero.
        // A skipped probe must retain the row's known height instead.
        val path = tmp.newFile("video.mp4").path
        val type = MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
        val current = row(path, 0, 24, type).toAssetEntity(context)!!
        val disabled = row(path, 0, 24, type).toAssetEntity(context, probeMissingDimensions = false)!!
        assertEquals(0, current.width)
        assertEquals(0, current.height)
        assertEquals(24, disabled.height)
        assertEquals(90, disabled.orientation)
    }

    @Test
    fun `default and disabled probes produce identical assets when dimensions are already known`() {
        val path = tmp.newFile("known.jpg").path
        val current = row(path, 32, 24).toAssetEntity(context)
        val disabled = row(path, 32, 24).toAssetEntity(context, probeMissingDimensions = false)
        assertNotNull(current)
        assertEquals(current, disabled)
        assertEquals(0, context.resolverRequests)
    }

    @Test
    fun `disabling probe does not bypass required file existence checks`() {
        val missing = "${tmp.root}/missing.jpg"
        for (probe in listOf(false, true)) {
            assertThrows(RuntimeException::class.java) {
                row(missing, 0, 24).toAssetEntity(context, probeMissingDimensions = probe)
            }
            assertNull(row(missing, 0, 24).toAssetEntity(
                context, throwIfNotExists = false, probeMissingDimensions = probe,
            ))
        }
        assertEquals(0, context.resolverRequests)
    }

    @Test
    fun `stale MediaStore row remains resolvable when existence check and probing are disabled`() {
        val missing = "${tmp.root}/stale.jpg"
        val current = row(missing, 0, 24).toAssetEntity(context, checkIfExists = false)
        val disabled = row(missing, 0, 24).toAssetEntity(
            context, checkIfExists = false, probeMissingDimensions = false,
        )
        assertNotNull(current)
        assertEquals(current, disabled)
        assertEquals(7L, disabled!!.id)
        assertEquals(missing, disabled.path)
        assertEquals(90, disabled.orientation)
        assertEquals(0, context.resolverRequests)
    }

    private fun row(
        path: String, width: Int, height: Int,
        type: Int = MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE,
    ): Cursor {
        val values = mapOf<String, Any>(
            MediaStore.MediaColumns._ID to 7L,
            MediaStore.MediaColumns.DATA to path,
            MediaStore.Files.FileColumns.MEDIA_TYPE to type,
            MediaStore.MediaColumns.MIME_TYPE to if (type == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO) "video/mp4" else "image/jpeg",
            MediaStore.MediaColumns.WIDTH to width,
            MediaStore.MediaColumns.HEIGHT to height,
            MediaStore.MediaColumns.ORIENTATION to 90,
            MediaStore.MediaColumns.DATE_MODIFIED to 123L,
            MediaStore.MediaColumns.DISPLAY_NAME to "asset",
        )
        val columns = values.keys.toList()
        return Proxy.newProxyInstance(
            Cursor::class.java.classLoader,
            arrayOf(Cursor::class.java),
        ) { _, method, args ->
            val value = (args?.firstOrNull() as? Int)?.let { columns.getOrNull(it) }?.let(values::get)
            when (method.name) {
                "getColumnIndex" -> columns.indexOf(args!![0] as String)
                "getLong" -> (value as? Number)?.toLong() ?: 0L
                "getInt" -> (value as? Number)?.toInt() ?: 0
                "getString" -> value?.toString()
                else -> null
            }
        } as Cursor
    }
}
