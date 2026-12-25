package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream

/**
 * Reliable, zero-corruption circular ring buffer for Live Photo motion frames.
 * Uses CameraX's native `image.toBitmap()` (handles RGBA_8888 / YUV strides safely
 * across all Honor/MediaTek/Qualcomm hardware without green/stride artifacts),
 * downscales immediately to 540px, and stores compact JPEG bytes (~18KB/frame).
 */
class LivePhotoRingBuffer(
    private val capacity: Int = 26,
) {
    data class EncodedFrame(
        val jpegBytes: ByteArray,
        val timestampMs: Long,
    )

    private val lock = Any()
    private val buffer = ArrayDeque<EncodedFrame>(capacity)
    private var lastFrameTimeMs = 0L

    fun clear() {
        synchronized(lock) {
            buffer.clear()
        }
    }

    fun count(): Int = synchronized(lock) { buffer.size }

    fun pushFromImageProxy(image: ImageProxy, mirror: Boolean) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastFrameTimeMs < 33L) return
        lastFrameTimeMs = now

        val jpeg = encodeOrientedThumbnailJpeg(image, mirror, maxSide = 540, quality = 74) ?: return
        synchronized(lock) {
            if (buffer.size >= capacity) {
                buffer.removeFirst()
            }
            buffer.addLast(EncodedFrame(jpeg, now))
        }
    }

    fun pushBitmapDirect(bitmap: Bitmap, mirror: Boolean) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastFrameTimeMs < 33L) return
        lastFrameTimeMs = now

        val scaled = scaleDown(bitmap, 540, mirror)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 74, out)
        synchronized(lock) {
            if (buffer.size >= capacity) {
                buffer.removeFirst()
            }
            buffer.addLast(EncodedFrame(out.toByteArray(), now))
        }
    }

    fun snapshotBitmaps(): List<Bitmap> {
        val copy = synchronized(lock) { buffer.toList() }
        if (copy.isEmpty()) return emptyList()
        return copy.mapNotNull { entry ->
            try {
                BitmapFactory.decodeByteArray(entry.jpegBytes, 0, entry.jpegBytes.size)
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun encodeOrientedThumbnailJpeg(
        image: ImageProxy,
        mirror: Boolean,
        maxSide: Int,
        quality: Int,
    ): ByteArray? {
        return try {
            val raw = image.toBitmap()
            val rot = image.imageInfo.rotationDegrees.toFloat()
            val largest = maxOf(raw.width, raw.height)
            val scale = if (largest > maxSide) maxSide.toFloat() / largest.toFloat() else 1f
            val matrix = Matrix().apply {
                if (scale < 1f) postScale(scale, scale)
                if (rot != 0f) postRotate(rot)
                if (mirror) postScale(-1f, 1f)
            }
            val oriented = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            val out = ByteArrayOutputStream()
            oriented.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDown(source: Bitmap, maxSide: Int, mirror: Boolean): Bitmap {
        val largest = maxOf(source.width, source.height)
        val scale = if (largest > maxSide) maxSide.toFloat() / largest.toFloat() else 1f
        if (scale >= 1f && !mirror) return source
        val matrix = Matrix().apply {
            if (scale < 1f) postScale(scale, scale)
            if (mirror) postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }
}
