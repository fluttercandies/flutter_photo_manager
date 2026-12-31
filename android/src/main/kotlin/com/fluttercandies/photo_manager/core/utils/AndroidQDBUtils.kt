package com.fluttercandies.photo_manager.core.utils

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.BaseColumns
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns.*
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.exifinterface.media.ExifInterface
import com.fluttercandies.photo_manager.core.PhotoManager
import com.fluttercandies.photo_manager.core.cache.ScopedCache
import com.fluttercandies.photo_manager.core.entity.AssetEntity
import com.fluttercandies.photo_manager.core.entity.AssetPathEntity
import com.fluttercandies.photo_manager.core.entity.filter.FilterOption
import com.fluttercandies.photo_manager.extension.*
import com.fluttercandies.photo_manager.util.LogUtils
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

@RequiresApi(Build.VERSION_CODES.Q)
object AndroidQDBUtils : IDBUtils {
    private const val TAG = "PhotoManagerPlugin"

    private val scopedCache = ScopedCache()
    private val shouldUseScopedCache =
        Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && !Environment.isExternalStorageLegacy()
    private val isQStorageLegacy =
        Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && Environment.isExternalStorageLegacy()

    override fun getAssetPathList(
        context: Context,
        requestType: Int,
        option: FilterOption?
    ): List<AssetPathEntity> {
        val list = ArrayList<AssetPathEntity>()
        val args = ArrayList<String>()
        val where = option?.makeWhere(requestType, args)
            ?: " AND ${RequestTypeUtils.toWhere(requestType)}"
        var selections = "$BUCKET_ID IS NOT NULL"
        selections += " $where"

        val cursor = context.contentResolver.logQuery(
            allUri,
            IDBUtils.storeBucketKeys,
            selections,
            args.toTypedArray(),
            option?.orderByCondString()
        )
        val nameMap = HashMap<String, String>()
        val countMap = HashMap<String, Int>()
        cursor.use {
            LogUtils.logCursor(it, BUCKET_ID)
            while (it.moveToNext()) {
                val pathId = it.getString(BUCKET_ID)
                if (nameMap.containsKey(pathId)) {
                    countMap[pathId] = countMap[pathId]!! + 1
                    continue
                }
                val pathName = it.getString(BUCKET_DISPLAY_NAME)
                nameMap[pathId] = pathName
                countMap[pathId] = 1
            }
        }
        nameMap.forEach {
            val id = it.key
            val name = it.value
            val assetCount = countMap[id]!!
            val entity = AssetPathEntity(id, name, assetCount, requestType, false)
            if (option?.containsPathModified == true) {
                injectModifiedDate(context, entity)
            }
            list.add(entity)
        }
        return list
    }

    override fun getMainAssetPathEntity(
        context: Context,
        requestType: Int,
        option: FilterOption?
    ): List<AssetPathEntity> {
        val list = ArrayList<AssetPathEntity>()
        val args = ArrayList<String>()
        val where = option?.makeWhere(requestType, args)
            ?: " AND ${RequestTypeUtils.toWhere(requestType)}"
        var selections = "$BUCKET_ID IS NOT NULL"
        selections += " $where"

        val cursor = context.contentResolver.logQuery(
            allUri,
            IDBUtils.storeBucketKeys,
            selections,
            args.toTypedArray(),
            option?.orderByCondString()
        )
        cursor.use {
            val assetPathEntity = AssetPathEntity(
                PhotoManager.ALL_ID,
                PhotoManager.ALL_ALBUM_NAME,
                it.count,
                requestType,
                true
            )
            list.add(assetPathEntity)
        }
        return list
    }

    override fun getSortOrder(start: Int, pageSize: Int, filterOption: FilterOption?): String? {
        if (isQStorageLegacy) {
            return super.getSortOrder(start, pageSize, filterOption)
        }
        return filterOption?.orderByCondString()
    }

    private fun cursorWithRange(
        cursor: Cursor,
        start: Int,
        pageSize: Int,
        block: (cursor: Cursor) -> Unit
    ) {
        if (!isQStorageLegacy) {
            cursor.moveToPosition(start - 1)
        }
        for (i in 0 until pageSize) {
            if (cursor.moveToNext()) {
                block(cursor)
            }
        }
    }

    override fun getAssetListPaged(
        context: Context,
        pathId: String,
        page: Int,
        size: Int,
        requestType: Int,
        option: FilterOption?
    ): List<AssetEntity> {
        val isAll = pathId.isEmpty()
        val list = ArrayList<AssetEntity>()
        val args = ArrayList<String>()
        if (!isAll) {
            args.add(pathId)
        }
        val where = option?.makeWhere(requestType, args)
            ?: " AND ${RequestTypeUtils.toWhere(requestType)}"
        var selection = if (isAll) {
            "$BUCKET_ID IS NOT NULL"
        } else {
            "$BUCKET_ID = ?"
        }
        selection += " $where"
        val sortOrder = getSortOrder(page * size, size, option)
        val cursor = context.contentResolver.logQuery(
            allUri,
            keys(),
            selection,
            args.toTypedArray(),
            sortOrder
        )
        cursor.use {
            cursorWithRange(it, page * size, size) { cursor ->
                cursor.toAssetEntity(
                    context,
                    checkIfExists = option?.checkIfExists ?: true,
                    throwIfNotExists = false,
                )?.apply {
                    list.add(this)
                }
            }
        }
        return list
    }


    override fun getAssetListRange(
        context: Context,
        galleryId: String,
        start: Int,
        end: Int,
        requestType: Int,
        option: FilterOption?
    ): List<AssetEntity> {
        val isAll = galleryId.isEmpty()
        val list = ArrayList<AssetEntity>()
        val args = ArrayList<String>()
        if (!isAll) {
            args.add(galleryId)
        }
        val where = option?.makeWhere(requestType, args)
            ?: " AND ${RequestTypeUtils.toWhere(requestType)}"
        var selection = if (isAll) {
            "$BUCKET_ID IS NOT NULL"
        } else {
            "$BUCKET_ID = ?"
        }
        selection += " $where"
        val pageSize = end - start
        val sortOrder = getSortOrder(start, pageSize, option)
        val cursor = context.contentResolver.logQuery(
            allUri,
            keys(),
            selection,
            args.toTypedArray(),
            sortOrder
        )
        cursor.use {
            cursorWithRange(it, start, pageSize) { cursor ->
                cursor.toAssetEntity(
                    context,
                    checkIfExists = option?.checkIfExists ?: true,
                    throwIfNotExists = false,
                )?.apply {
                    list.add(this)
                }
            }
        }
        return list

    }


    override fun keys(): Array<String> {
        return (IDBUtils.storeImageKeys + IDBUtils.storeVideoKeys + IDBUtils.typeKeys + arrayOf(
            RELATIVE_PATH
        )).distinct().toTypedArray()
    }

    override fun getAssetEntity(
        context: Context,
        id: String,
        checkIfExists: Boolean,
        probeMissingDimensions: Boolean,
    ): AssetEntity? {
        val selection = "$_ID = ?"
        val args = arrayOf(id)
        val cursor = context.contentResolver.logQuery(
            allUri,
            keys(),
            selection,
            args,
            null,
            includeTrashed = true
        )
        cursor.use {
            return if (it.moveToNext()) {
                it.toAssetEntity(
                    context,
                    checkIfExists = checkIfExists,
                    probeMissingDimensions = probeMissingDimensions,
                )
            } else null
        }
    }

    override fun getAssetPathEntityFromId(
        context: Context,
        pathId: String,
        type: Int,
        option: FilterOption?
    ): AssetPathEntity? {
        val isAll = pathId == ""
        val args = ArrayList<String>()
        val where = option?.makeWhere(type, args)
            ?: " AND ${RequestTypeUtils.toWhere(type)}"
        val idSelection: String
        if (isAll) {
            idSelection = ""
        } else {
            idSelection = "AND $BUCKET_ID = ?"
            args.add(pathId)
        }
        var selection = "$BUCKET_ID IS NOT NULL"
        selection += " $where"
        selection += " $idSelection"
        val cursor = context.contentResolver.logQuery(
            allUri,
            IDBUtils.storeBucketKeys,
            selection, args.toTypedArray(),
            null
        )
        val name: String
        val assetCount: Int
        cursor.use {
            if (it.moveToNext()) {
                name = it.getString(1) ?: ""
                assetCount = it.count
            } else {
                return null
            }
        }
        return AssetPathEntity(pathId, name, assetCount, type, isAll)
    }

    override fun getExif(context: Context, id: String): ExifInterface? {
        return try {
            val asset = getAssetEntity(context, id) ?: return null
            val uri = getUri(asset)
            val originalUri = MediaStore.setRequireOriginal(uri)
            val inputStream = context.contentResolver.openInputStream(originalUri) ?: return null
            ExifInterface(inputStream)
        } catch (e: Exception) {
            LogUtils.error(e)
            null
        }
    }

    override fun getFilePath(context: Context, id: String, origin: Boolean): String {
        val assetEntity = getAssetEntity(context, id, probeMissingDimensions = false)
            ?: throwIdNotFound(id)
        val filePath = if (shouldUseScopedCache) {
            val file = scopedCache.getCacheFileFromEntity(context, assetEntity, origin)
            file.absolutePath
        } else {
            assetEntity.path
        }
        return filePath
    }

    private fun getUri(asset: AssetEntity, isOrigin: Boolean = false): Uri =
        getUri(asset.id, asset.type, isOrigin)

    override fun getOriginBytes(
        context: Context,
        asset: AssetEntity,
        needLocationPermission: Boolean
    ): ByteArray {
        val uri = getUri(asset, needLocationPermission)
        val inputStream = context.contentResolver.openInputStream(uri)
        val outputStream = ByteArrayOutputStream()
        outputStream.use { os ->
            inputStream?.use { os.write(it.readBytes()) }
            val byteArray = os.toByteArray()
            LogUtils.info("The asset ${asset.id} origin byte length : ${byteArray.count()}")
            return byteArray
        }
    }

    override fun copyToGallery(context: Context, assetId: String, galleryId: String): AssetEntity {
        val (currentGalleryId, _) = getSomeInfo(context, assetId)
            ?: throwMsg("Cannot get gallery id of $assetId")
        if (galleryId == currentGalleryId) {
            throwMsg("No copy required, because the target gallery is the same as the current one.")
        }
        val asset = getAssetEntity(context, assetId) ?: throwIdNotFound(assetId)
        val copyKeys = arrayListOf(
            DISPLAY_NAME,
            TITLE,
            DATE_ADDED,
            DATE_MODIFIED,
            DATE_TAKEN,
            DURATION,
            WIDTH,
            HEIGHT,
            ORIENTATION
        )

        val mediaType = MediaStoreUtils.convertTypeToMediaType(asset.type)
        if (mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO) {
            copyKeys.add(MediaStore.Video.VideoColumns.DESCRIPTION)
        }

        val cr = context.contentResolver
        val cursor = cr.logQuery(
            allUri,
            copyKeys.toTypedArray() + arrayOf(RELATIVE_PATH),
            idSelection,
            arrayOf(assetId),
            null
        )
        if (!cursor.moveToNext()) {
            throwMsg("Cannot find asset.")
        }

        val insertUri = MediaStoreUtils.getInsertUri(mediaType)
        val relativePath = getPathRelativePath(context, galleryId)
        val cv = ContentValues().apply {
            for (key in copyKeys) {
                put(key, cursor.getString(key))
            }
            put(MediaStore.Files.FileColumns.MEDIA_TYPE, mediaType)
            put(RELATIVE_PATH, relativePath)
            // Mark pending so the half-written copy isn't visible until done.
            put(IS_PENDING, 1)
        }

        val insertedUri = cr.insert(insertUri, cv) ?: throwMsg("Cannot insert new asset.")
        try {
            val outputStream = cr.openOutputStream(insertedUri)
                ?: throwMsg("Cannot open output stream for $insertedUri.")
            val inputUri = getUri(asset, true)
            val inputStream = cr.openInputStream(inputUri)
                ?: throwMsg("Cannot open input stream for $inputUri")
            inputStream.use {
                outputStream.use {
                    inputStream.copyTo(outputStream)
                }
            }
            val published = ContentValues().apply { put(IS_PENDING, 0) }
            cr.update(insertedUri, published, null, null)
        } catch (e: Exception) {
            runCatching { cr.delete(insertedUri, null, null) }
            throw e
        } finally {
            cursor.close()
        }

        val insertedId = insertedUri.lastPathSegment
            ?: throwMsg("Cannot open output stream for $insertedUri.")
        return getAssetEntity(context, insertedId) ?: throwIdNotFound(assetId)
    }

    override fun moveToGallery(context: Context, assetId: String, galleryId: String): AssetEntity {
        val (currentGalleryId, _) = getSomeInfo(context, assetId)
            ?: throwMsg("Cannot get gallery id of $assetId")

        if (galleryId == currentGalleryId) {
            throwMsg("No move required, because the target gallery is the same as the current one.")
        }

        val cr = context.contentResolver
        val targetPath = getPathRelativePath(context, galleryId)
        val contentValues = ContentValues().apply {
            put(RELATIVE_PATH, targetPath)
        }
        val count = cr.update(allUri, contentValues, idSelection, arrayOf(assetId))
        if (count > 0) {
            return getAssetEntity(context, assetId) ?: throwIdNotFound(assetId)
        }
        throwMsg("Cannot update $assetId relativePath")
    }

    private val deleteLock = ReentrantLock()

    override fun removeAllExistsAssets(context: Context): Boolean {
        if (deleteLock.isLocked) {
            Log.i(TAG, "The removeAllExistsAssets is running.")
            return false
        }
        deleteLock.withLock {
            Log.i(TAG, "The removeAllExistsAssets is starting.")
            val removedList = ArrayList<String>()
            val cr = context.contentResolver
            val cursor = cr.logQuery(
                allUri,
                arrayOf(
                    BaseColumns._ID,
                    MediaStore.Files.FileColumns.MEDIA_TYPE,
                    DATA
                ),
                "${MediaStore.Files.FileColumns.MEDIA_TYPE} in ( ?,?,? )",
                arrayOf(
                    MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO,
                    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO,
                    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
                ).map { it.toString() }
                    .toTypedArray(),
                null
            )
            cursor.use {
                var count = 0
                while (it.moveToNext()) {
                    val id = it.getString(BaseColumns._ID)
                    val mediaType = it.getInt(MediaStore.Files.FileColumns.MEDIA_TYPE)
                    val path = it.getStringOrNull(DATA)
                    val type = MediaStoreUtils.convertMediaTypeToType(mediaType)
                    val uri = getUri(id.toLong(), type)
                    val exists = try {
                        cr.openInputStream(uri)?.close()
                        true
                    } catch (_: Exception) {
                        false
                    }
                    if (!exists) {
                        removedList.add(id)
                        Log.i(TAG, "The $id, $path media was not exists. ")
                    }
                    count++
                    if (count % 300 == 0) {
                        Log.i(TAG, "Current checked count == $count")
                    }
                }
                Log.i(
                    TAG,
                    "The removeAllExistsAssets was stopped, will be delete ids = $removedList"
                )
            }
            val idWhere = removedList.joinToString(",") { "?" }
            // Remove exists rows.
            val deleteRowCount = cr.delete(
                allUri,
                "${BaseColumns._ID} in ( $idWhere )",
                removedList.toTypedArray()
            )
            Log.i("PhotoManagerPlugin", "Delete rows: $deleteRowCount")
        }
        return true
    }

    override fun getPathRelativePath(context: Context, galleryId: String): String? {
        if (galleryId == PhotoManager.ALL_ID) {
            return null
        }
        val cursor = context.contentResolver.logQuery(
            allUri,
            arrayOf(BUCKET_ID, RELATIVE_PATH),
            "$BUCKET_ID = ?",
            arrayOf(galleryId),
            null
        )
        cursor.use {
            if (!cursor.moveToNext()) {
                return null
            }
            return cursor.getString(1)
        }
    }

    override fun getSomeInfo(context: Context, assetId: String): Pair<String, String?>? {
        val cr = context.contentResolver
        val cursor = cr.logQuery(
            allUri,
            arrayOf(BUCKET_ID, RELATIVE_PATH),
            "$_ID = ?",
            arrayOf(assetId),
            null
        )
        cursor.use {
            if (!cursor.moveToNext()) {
                return null
            }
            val galleryID = cursor.getString(0)
            val path = cursor.getString(1)
            return Pair(galleryID, File(path).parent)
        }
    }

    override fun clearFileCache(context: Context) {
        super.clearFileCache(context)
        scopedCache.clearFileCache(context)
    }
}
