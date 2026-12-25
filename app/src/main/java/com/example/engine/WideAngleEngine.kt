package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Provides digital 0.5x ultra-wide capabilities for devices without a physical ultra-wide lens:
 * 1. Optical ultra-wide perspective warp (smooth bilinear barrel/fisheye distortion).
 * 2. True wide-angle multi-shot stitching (2 or 3 overlapping shots blended into a genuinely wider FOV).
 */
object WideAngleEngine {

    /**
     * Applies a smooth bilinear-interpolated optical 0.5x ultra-wide barrel distortion.
     * Pulls the outer field gently into an action-cam / 13mm ultra-wide look with zero black corners.
     */
    suspend fun applyDigitalUltraWideEffect(
        source: Bitmap,
        strength: Float = 0.65f,
    ): Bitmap = withContext(Dispatchers.Default) {
        val w = source.width
        val h = source.height
        if (w < 8 || h < 8) return@withContext source

        val s = strength.coerceIn(0.15f, 1.0f)
        val srcPixels = IntArray(w * h)
        val dstPixels = IntArray(w * h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)

        val cx = (w - 1) * 0.5f
        val cy = (h - 1) * 0.5f
        val maxR = sqrt(cx * cx + cy * cy).coerceAtLeast(1f)
        val k = (0.48f * s).coerceIn(0.08f, 0.55f)
        val invMaxR2 = 1f / (maxR * maxR)

        for (y in 0 until h) {
            val dy = y - cy
            val dy2 = dy * dy
            val rowOffset = y * w
            for (x in 0 until w) {
                val dx = x - cx
                val r2 = (dx * dx + dy2) * invMaxR2
                // Exact barrel inverse map: slope at center is (1 - k) < 1 (magnified center),
                // hits exact corner sr = 1 at r = 1 (zero black edges), and curves outer lines like a 13mm lens.
                val scale = (1f - k) + k * r2
                val sx = (cx + dx * scale).coerceIn(0f, w - 1.001f)
                val sy = (cy + dy * scale).coerceIn(0f, h - 1.001f)

                dstPixels[rowOffset + x] = sampleBilinear(srcPixels, w, h, sx, sy)
            }
        }

        Bitmap.createBitmap(dstPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Stitches 2 or 3 overlapping shots ordered horizontally (e.g., [left, center, right])
     * into a genuine ultra-wide 0.5x panorama with automatic gradient alignment, exposure gain
     * matching across seams, and smooth cosine-feathered blending.
     */
    suspend fun stitchWidePanorama(frames: List<Bitmap>): Bitmap = withContext(Dispatchers.Default) {
        require(frames.isNotEmpty()) { "لا توجد صور للدمج" }
        if (frames.size == 1) return@withContext frames.first()

        // Normalize all frames to identical height for fast, crisp stitching
        val targetH = frames.minOf { it.height }.coerceAtMost(1280)
        val normalized = frames.map { bmp ->
            if (bmp.height == targetH) {
                bmp
            } else {
                val scale = targetH.toFloat() / bmp.height.toFloat()
                val tw = (bmp.width * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bmp, tw, targetH, true)
            }
        }

        var canvasBmp = normalized.first()
        for (i in 1 until normalized.size) {
            canvasBmp = stitchPairHorizontal(canvasBmp, normalized[i])
        }
        canvasBmp
    }

    private fun stitchPairHorizontal(left: Bitmap, right: Bitmap): Bitmap {
        val lh = left.height
        val lw = left.width
        val rh = right.height
        val rw = right.width

        val commonH = minOf(lh, rh)
        val lPix = IntArray(lw * commonH)
        val rPix = IntArray(rw * commonH)
        left.getPixels(lPix, 0, lw, 0, 0, lw, commonH)
        right.getPixels(rPix, 0, rw, 0, 0, rw, commonH)

        // Find best horizontal overlap (between 14% and 52% of right image width) + small vertical drift
        val (overlapX, dy) = findHorizontalOverlap(lPix, lw, rPix, rw, commonH)

        // Compute exposure gain multiplier on overlap so seams blend seamlessly
        val gainRatio = computeOverlapExposureGain(lPix, lw, rPix, rw, commonH, overlapX, dy)

        val outW = (lw + rw - overlapX).coerceAtLeast(maxOf(lw, rw))
        val topCrop = abs(dy).coerceAtMost(commonH / 8)
        val outH = (commonH - topCrop * 2).coerceAtLeast(commonH / 2)
        val outPix = IntArray(outW * outH)

        val rightStartX = lw - overlapX
        val blendStart = rightStartX
        val blendEnd = lw
        val blendWidth = (blendEnd - blendStart).coerceAtLeast(1)

        for (oy in 0 until outH) {
            val ly = oy + topCrop
            val ry = (ly - dy).coerceIn(0, commonH - 1)
            val dstRow = oy * outW
            val lRow = ly * lw
            val rRow = ry * rw

            for (ox in 0 until outW) {
                val inLeft = ox < lw
                val inRight = ox >= rightStartX && (ox - rightStartX) < rw

                outPix[dstRow + ox] = when {
                    inLeft && !inRight -> lPix[lRow + ox]
                    inRight && !inLeft -> {
                        val rx = ox - rightStartX
                        applyGain(rPix[rRow + rx], gainRatio)
                    }
                    inLeft && inRight -> {
                        val rx = ox - rightStartX
                        val lp = lPix[lRow + ox]
                        val rp = applyGain(rPix[rRow + rx], gainRatio)
                        val t = ((ox - blendStart).toFloat() / blendWidth.toFloat()).coerceIn(0f, 1f)
                        // Cosine feathering removes any visible seam edge
                        val wRight = (0.5f - 0.5f * cos(t * PI).toFloat()).coerceIn(0f, 1f)
                        val wLeft = 1f - wRight

                        val r = (((lp ushr 16) and 0xFF) * wLeft + ((rp ushr 16) and 0xFF) * wRight).roundToInt().coerceIn(0, 255)
                        val g = (((lp ushr 8) and 0xFF) * wLeft + ((rp ushr 8) and 0xFF) * wRight).roundToInt().coerceIn(0, 255)
                        val b = ((lp and 0xFF) * wLeft + (rp and 0xFF) * wRight).roundToInt().coerceIn(0, 255)
                        -0x1000000 or (r shl 16) or (g shl 8) or b
                    }
                    else -> -0x1000000
                }
            }
        }

        val stitched = Bitmap.createBitmap(outPix, outW, outH, Bitmap.Config.ARGB_8888)
        // Guard maximum width so memory stays light on mid-range devices
        val maxOutW = 2800
        return if (stitched.width > maxOutW) {
            val s = maxOutW.toFloat() / stitched.width.toFloat()
            val h = (stitched.height * s).roundToInt().coerceAtLeast(1)
            val result = Bitmap.createBitmap(maxOutW, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(result)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(stitched, null, android.graphics.Rect(0, 0, maxOutW, h), paint)
            result
        } else {
            stitched
        }
    }

    private fun findHorizontalOverlap(
        left: IntArray,
        lw: Int,
        right: IntArray,
        rw: Int,
        h: Int,
    ): Pair<Int, Int> {
        val minOverlap = (rw * 0.14f).roundToInt().coerceAtLeast(24)
        val maxOverlap = (rw * 0.52f).roundToInt().coerceAtMost(lw - 20)
        if (maxOverlap <= minOverlap) {
            return Pair((rw * 0.25f).roundToInt().coerceIn(1, minOf(lw, rw) - 1), 0)
        }

        val stepX = (rw / 48).coerceIn(6, 16)
        val stepY = (h / 36).coerceIn(8, 22)
        val maxDy = (h * 0.045f).roundToInt().coerceIn(6, 28)
        val dyStep = (maxDy / 5).coerceAtLeast(2)

        var bestOverlap = (rw * 0.28f).roundToInt().coerceIn(minOverlap, maxOverlap)
        var bestDy = 0
        var bestScore = Float.MAX_VALUE

        val overlapStep = ((maxOverlap - minOverlap) / 28).coerceAtLeast(4)

        for (ov in minOverlap..maxOverlap step overlapStep) {
            val startX = lw - ov
            for (dy in -maxDy..maxDy step dyStep) {
                var err = 0f
                var samples = 0
                val yStart = maxDy + 4
                val yEnd = h - maxDy - 4
                for (y in yStart until yEnd step stepY) {
                    val ry = y - dy
                    if (ry < 2 || ry >= h - 2) continue
                    val lRow = y * lw
                    val rRow = ry * rw
                    for (ox in 2 until (ov - 2) step stepX) {
                        val lp = left[lRow + startX + ox]
                        val rp = right[rRow + ox]
                        // Compare local horizontal/vertical gradient difference (exposure-invariant!)
                        val lNext = left[lRow + startX + ox - 2]
                        val rNext = right[rRow + ox - 2]
                        val lLuma = (((lp ushr 16) and 0xFF) * 77 + ((lp ushr 8) and 0xFF) * 150 + (lp and 0xFF) * 29) ushr 8
                        val lPrev = (((lNext ushr 16) and 0xFF) * 77 + ((lNext ushr 8) and 0xFF) * 150 + (lNext and 0xFF) * 29) ushr 8
                        val rLuma = (((rp ushr 16) and 0xFF) * 77 + ((rp ushr 8) and 0xFF) * 150 + (rp and 0xFF) * 29) ushr 8
                        val rPrev = (((rNext ushr 16) and 0xFF) * 77 + ((rNext ushr 8) and 0xFF) * 150 + (rNext and 0xFF) * 29) ushr 8
                        err += abs((lLuma - lPrev) - (rLuma - rPrev)) + abs(lLuma - rLuma) * 0.28f
                        samples++
                    }
                }
                if (samples > 10) {
                    val score = err / samples
                    if (score < bestScore) {
                        bestScore = score
                        bestOverlap = ov
                        bestDy = dy
                    }
                }
            }
        }

        // Fine refinement around best overlap (±overlapStep, step 2)
        val fineStart = (bestOverlap - overlapStep).coerceAtLeast(minOverlap)
        val fineEnd = (bestOverlap + overlapStep).coerceAtMost(maxOverlap)
        for (ov in fineStart..fineEnd step 2) {
            val startX = lw - ov
            for (dy in (bestDy - dyStep)..(bestDy + dyStep) step 1) {
                var err = 0f
                var samples = 0
                val yStart = abs(dy) + 4
                val yEnd = h - abs(dy) - 4
                for (y in yStart until yEnd step stepY) {
                    val ry = y - dy
                    if (ry < 2 || ry >= h - 2) continue
                    val lRow = y * lw
                    val rRow = ry * rw
                    for (ox in 2 until (ov - 2) step stepX) {
                        val lp = left[lRow + startX + ox]
                        val rp = right[rRow + ox]
                        val lLuma = (((lp ushr 16) and 0xFF) * 77 + ((lp ushr 8) and 0xFF) * 150 + (lp and 0xFF) * 29) ushr 8
                        val rLuma = (((rp ushr 16) and 0xFF) * 77 + ((rp ushr 8) and 0xFF) * 150 + (rp and 0xFF) * 29) ushr 8
                        err += abs(lLuma - rLuma)
                        samples++
                    }
                }
                if (samples > 10) {
                    val score = err / samples
                    if (score < bestScore) {
                        bestScore = score
                        bestOverlap = ov
                        bestDy = dy
                    }
                }
            }
        }

        return Pair(bestOverlap, bestDy)
    }

    private fun computeOverlapExposureGain(
        left: IntArray,
        lw: Int,
        right: IntArray,
        rw: Int,
        h: Int,
        overlapX: Int,
        dy: Int,
    ): Float {
        var lSum = 0.0
        var rSum = 0.0
        var count = 0
        val startX = lw - overlapX
        for (y in 8 until (h - 8) step 8) {
            val ry = y - dy
            if (ry < 0 || ry >= h) continue
            val lRow = y * lw
            val rRow = ry * rw
            for (ox in 0 until overlapX step 8) {
                val lp = left[lRow + startX + ox]
                val rp = right[rRow + ox]
                lSum += ((lp ushr 16) and 0xFF) * 0.299 + ((lp ushr 8) and 0xFF) * 0.587 + (lp and 0xFF) * 0.114
                rSum += ((rp ushr 16) and 0xFF) * 0.299 + ((rp ushr 8) and 0xFF) * 0.587 + (rp and 0xFF) * 0.114
                count++
            }
        }
        if (count == 0 || rSum < 5.0) return 1f
        return (lSum / rSum).toFloat().coerceIn(0.75f, 1.32f)
    }

    private fun applyGain(pixel: Int, gain: Float): Int {
        if (abs(gain - 1f) < 0.015f) return pixel
        val r = (((pixel ushr 16) and 0xFF) * gain).roundToInt().coerceIn(0, 255)
        val g = (((pixel ushr 8) and 0xFF) * gain).roundToInt().coerceIn(0, 255)
        val b = ((pixel and 0xFF) * gain).roundToInt().coerceIn(0, 255)
        return -0x1000000 or (r shl 16) or (g shl 8) or b
    }

    private fun sampleBilinear(pixels: IntArray, w: Int, h: Int, x: Float, y: Float): Int {
        val x0 = floor(x).toInt().coerceIn(0, w - 1)
        val y0 = floor(y).toInt().coerceIn(0, h - 1)
        val x1 = (x0 + 1).coerceAtMost(w - 1)
        val y1 = (y0 + 1).coerceAtMost(h - 1)
        val fx = x - x0
        val fy = y - y0
        val invFx = 1f - fx
        val invFy = 1f - fy

        val p00 = pixels[y0 * w + x0]
        val p10 = pixels[y0 * w + x1]
        val p01 = pixels[y1 * w + x0]
        val p11 = pixels[y1 * w + x1]

        val w00 = invFx * invFy
        val w10 = fx * invFy
        val w01 = invFx * fy
        val w11 = fx * fy

        val r = (((p00 ushr 16) and 0xFF) * w00 + ((p10 ushr 16) and 0xFF) * w10 +
            ((p01 ushr 16) and 0xFF) * w01 + ((p11 ushr 16) and 0xFF) * w11).roundToInt().coerceIn(0, 255)
        val g = (((p00 ushr 8) and 0xFF) * w00 + ((p10 ushr 8) and 0xFF) * w10 +
            ((p01 ushr 8) and 0xFF) * w01 + ((p11 ushr 8) and 0xFF) * w11).roundToInt().coerceIn(0, 255)
        val b = ((p00 and 0xFF) * w00 + (p10 and 0xFF) * w10 +
            (p01 and 0xFF) * w01 + (p11 and 0xFF) * w11).roundToInt().coerceIn(0, 255)

        return -0x1000000 or (r shl 16) or (g shl 8) or b
    }
}
