package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "MediaStorage"

object MediaStorage {
    private fun appPhotosDir(context: Context): File =
        File(context.filesDir, "noor_photos").apply { mkdirs() }

    private fun liveFramesDir(context: Context, sessionId: String): File =
        File(context.filesDir, "noor_live/$sessionId").apply { mkdirs() }

    suspend fun saveInternalJpeg(
        context: Context,
        bitmap: Bitmap,
        prefix: String = "NOOR",
        quality: Int = 95,
    ): File = withContext(Dispatchers.IO) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val file = File(appPhotosDir(context), "${prefix}_${stamp}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        file
    }

    suspend fun saveLiveFrame(
        context: Context,
        sessionId: String,
        index: Int,
        bitmap: Bitmap,
    ): File = withContext(Dispatchers.IO) {
        val dir = liveFramesDir(context, sessionId)
        val file = File(dir, "frame_${index.toString().padStart(2, '0')}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        }
        file
    }

    fun createInternalJpegFile(
        context: Context,
        prefix: String = "HIRES",
    ): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        return File(appPhotosDir(context), "${prefix}_${stamp}.jpg")
    }

    fun readImageDimensions(path: String): Pair<Int, Int> {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val exifRot = try {
                exifOrientationToDegrees(
                    ExifInterface(path).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                )
            } catch (_: Exception) {
                0
            }
            val w = bounds.outWidth.coerceAtLeast(0)
            val h = bounds.outHeight.coerceAtLeast(0)
            if (exifRot == 90 || exifRot == 270) Pair(h, w) else Pair(w, h)
        } catch (_: Exception) {
            Pair(0, 0)
        }
    }

    suspend fun exportFileToDeviceGallery(
        context: Context,
        sourceFile: File,
        prefix: String = "NoorHiRes",
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val displayName = "${prefix}_${stamp}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DCIM}/NoorCam",
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("فشل إنشاء ملف الصورة في المعرض")

            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            } ?: throw IllegalStateException("تعذر الكتابة إلى المعرض")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }.onFailure { e ->
            Log.e(TAG, "Failed exporting high-res file to MediaStore", e)
        }
    }

    suspend fun exportToDeviceGallery(
        context: Context,
        bitmap: Bitmap,
        prefix: String = "NoorCam",
        quality: Int = 96,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val displayName = "${prefix}_${stamp}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DCIM}/NoorCam",
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("فشل إنشاء ملف الصورة في المعرض")

            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            } ?: throw IllegalStateException("تعذر الكتابة إلى المعرض")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }.onFailure { e ->
            Log.e(TAG, "Failed exporting image to MediaStore", e)
        }
    }

    suspend fun loadBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 2048,
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val rotation = readExifRotation(context, uri)
            val rotated = if (rotation != 0) rotateBitmap(decoded, rotation.toFloat()) else decoded
            downscaleIfNeeded(rotated, maxDimension)
        } catch (e: Exception) {
            Log.e(TAG, "Failed loading bitmap from uri=$uri", e)
            null
        }
    }

    suspend fun loadBitmapFromFile(
        path: String,
        maxDimension: Int = 2048,
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val file = File(path)
            if (!file.exists()) return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeFile(path, opts) ?: return@withContext null
            val rotation = try {
                val exif = ExifInterface(path)
                exifOrientationToDegrees(
                    exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                )
            } catch (_: Exception) {
                0
            }
            val rotated = if (rotation != 0) rotateBitmap(decoded, rotation.toFloat()) else decoded
            downscaleIfNeeded(rotated, maxDimension)
        } catch (e: Exception) {
            Log.e(TAG, "Failed loading bitmap from file=$path", e)
            null
        }
    }

    suspend fun loadBitmapFromDrawable(
        context: Context,
        drawableResId: Int,
        maxDimension: Int = 1600,
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            val bmp = BitmapFactory.decodeResource(context.resources, drawableResId, opts)
                ?: return@withContext null
            downscaleIfNeeded(bmp, maxDimension)
        } catch (e: Exception) {
            Log.e(TAG, "Failed decoding drawable $drawableResId", e)
            null
        }
    }

    fun downscaleIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / largest.toFloat()
        val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    fun deletePhotoFiles(entity: CapturedPhotoEntity) {
        try {
            File(entity.filePath).delete()
            entity.liveFramePaths.forEach { path -> File(path).delete() }
        } catch (e: Exception) {
            Log.w(TAG, "Cleanup warning for photo ${entity.id}", e)
        }
    }

    private fun readExifRotation(context: Context, uri: Uri): Int = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            exifOrientationToDegrees(
                exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            )
        } ?: 0
    } catch (_: Exception) {
        0
    }

    private fun exifOrientationToDegrees(orientation: Int): Int = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90
        ExifInterface.ORIENTATION_ROTATE_180 -> 180
        ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0
    }

    private fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        var largest = maxOf(width, height)
        while (largest / inSampleSize > maxDim * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }
}
