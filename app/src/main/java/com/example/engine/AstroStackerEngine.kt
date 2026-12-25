package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.example.model.AstroStackMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

data class AstroStackProgress(
    val currentFrame: Int,
    val totalFrames: Int,
    val previewBitmap: Bitmap?,
)

object AstroStackerEngine {

    /**
     * Real multi-frame astrophotography stacking engine:
     * - NOISE_REDUCTION: Mean accumulation to slash ISO noise in low-light skies.
     * - STAR_TRAILS: Lighten / Max luminance projection across frames for star arc trails.
     * - DEEP_SKY_BOOST: Hybrid mean+brighten stack with automatic black-point subtraction & star stretch.
     */
    suspend fun stackFrames(
        frames: List<Bitmap>,
        mode: AstroStackMode,
        autoAlign: Boolean = true,
        skyBoostStrength: Float = 0.55f,
        onProgress: suspend (AstroStackProgress) -> Unit = {},
    ): Bitmap = withContext(Dispatchers.Default) {
        require(frames.isNotEmpty()) { "يجب اختيار صورة واحدة على الأقل للتجميع" }

        val first = frames.first()
        val maxSide = 1440
        val scale = if (maxOf(first.width, first.height) > maxSide) {
            maxSide.toFloat() / maxOf(first.width, first.height).toFloat()
        } else {
            1f
        }
        val w = (first.width * scale).toInt().coerceAtLeast(1)
        val h = (first.height * scale).toInt().coerceAtLeast(1)
        val totalPixels = w * h

        val accR = FloatArray(totalPixels)
        val accG = FloatArray(totalPixels)
        val accB = FloatArray(totalPixels)
        val maxR = IntArray(totalPixels)
        val maxG = IntArray(totalPixels)
        val maxB = IntArray(totalPixels)
        val frameBuf = IntArray(totalPixels)
        val previewBuf = IntArray(totalPixels)

        var refCentroidX = 0f
        var refCentroidY = 0f

        frames.forEachIndexed { idx, rawFrame ->
            currentCoroutineContext().ensureActive()
            val frame = if (rawFrame.width != w || rawFrame.height != h) {
                Bitmap.createScaledBitmap(rawFrame, w, h, true)
            } else {
                rawFrame
            }
            frame.getPixels(frameBuf, 0, w, 0, 0, w, h)

            var shiftX = 0
            var shiftY = 0
            if (autoAlign) {
                val (cx, cy) = estimateBrightStarCentroid(frameBuf, w, h)
                if (idx == 0) {
                    refCentroidX = cx
                    refCentroidY = cy
                } else {
                    shiftX = (refCentroidX - cx).roundToInt().coerceIn(-18, 18)
                    shiftY = (refCentroidY - cy).roundToInt().coerceIn(-18, 18)
                }
            }

            val countSoFar = (idx + 1).toFloat()
            for (y in 0 until h) {
                val srcY = (y - shiftY).coerceIn(0, h - 1)
                val dstRow = y * w
                val srcRow = srcY * w
                for (x in 0 until w) {
                    val srcX = (x - shiftX).coerceIn(0, w - 1)
                    val p = frameBuf[srcRow + srcX]
                    val r = (p ushr 16) and 0xFF
                    val g = (p ushr 8) and 0xFF
                    val b = p and 0xFF
                    val i = dstRow + x

                    accR[i] += r
                    accG[i] += g
                    accB[i] += b
                    if (r > maxR[i]) maxR[i] = r
                    if (g > maxG[i]) maxG[i] = g
                    if (b > maxB[i]) maxB[i] = b

                    // Compute preview pixel
                    previewBuf[i] = when (mode) {
                        AstroStackMode.NOISE_REDUCTION -> Color.rgb(
                            (accR[i] / countSoFar).roundToInt().coerceIn(0, 255),
                            (accG[i] / countSoFar).roundToInt().coerceIn(0, 255),
                            (accB[i] / countSoFar).roundToInt().coerceIn(0, 255),
                        )
                        AstroStackMode.STAR_TRAILS -> Color.rgb(maxR[i], maxG[i], maxB[i])
                        AstroStackMode.DEEP_SKY_BOOST -> {
                            val avgR = accR[i] / countSoFar
                            val avgG = accG[i] / countSoFar
                            val avgB = accB[i] / countSoFar
                            Color.rgb(
                                (avgR * 0.65f + maxR[i] * 0.35f).roundToInt().coerceIn(0, 255),
                                (avgG * 0.65f + maxG[i] * 0.35f).roundToInt().coerceIn(0, 255),
                                (avgB * 0.65f + maxB[i] * 0.35f).roundToInt().coerceIn(0, 255),
                            )
                        }
                    }
                }
            }

            val previewBmp = Bitmap.createBitmap(previewBuf, w, h, Bitmap.Config.ARGB_8888)
            onProgress(
                AstroStackProgress(
                    currentFrame = idx + 1,
                    totalFrames = frames.size,
                    previewBitmap = previewBmp,
                )
            )
        }

        // Final post-stretch for Deep Sky Boost so faint Milky Way details pop cleanly
        if (mode == AstroStackMode.DEEP_SKY_BOOST) {
            val n = frames.size.toFloat()
            val blackPoint = findShadowFloor(accR, accG, accB, n)
            val gain = 1.0f + skyBoostStrength * 0.55f
            val gamma = 1.0f - skyBoostStrength * 0.20f

            for (i in 0 until totalPixels) {
                val avgR = accR[i] / n
                val avgG = accG[i] / n
                val avgB = accB[i] / n

                val mixR = avgR * 0.62f + maxR[i] * 0.38f
                val mixG = avgG * 0.62f + maxG[i] * 0.38f
                val mixB = avgB * 0.62f + maxB[i] * 0.38f

                val normR = ((mixR - blackPoint) / (255f - blackPoint)).coerceIn(0f, 1f)
                val normG = ((mixG - blackPoint) / (255f - blackPoint)).coerceIn(0f, 1f)
                val normB = ((mixB - blackPoint) / (255f - blackPoint)).coerceIn(0f, 1f)

                val outR = (normR.pow(gamma) * 255f * gain).roundToInt().coerceIn(0, 255)
                val outG = (normG.pow(gamma) * 255f * gain).roundToInt().coerceIn(0, 255)
                val outB = (normB.pow(gamma) * 255f * (gain * 1.04f)).roundToInt().coerceIn(0, 255)
                previewBuf[i] = Color.rgb(outR, outG, outB)
            }
        }

        Bitmap.createBitmap(previewBuf, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Sub-sampled brightness centroid matching for small handheld drift correction between star frames.
     */
    private fun estimateBrightStarCentroid(pixels: IntArray, w: Int, h: Int): Pair<Float, Float> {
        var sumW = 0f
        var sumX = 0f
        var sumY = 0f
        val step = 6
        val threshold = 185f
        for (y in 0 until h step step) {
            val row = y * w
            for (x in 0 until w step step) {
                val p = pixels[row + x]
                val r = (p ushr 16) and 0xFF
                val g = (p ushr 8) and 0xFF
                val b = p and 0xFF
                val luma = 0.299f * r + 0.587f * g + 0.114f * b
                if (luma > threshold) {
                    val weight = luma - threshold
                    sumW += weight
                    sumX += x * weight
                    sumY += y * weight
                }
            }
        }
        return if (sumW > 1f) Pair(sumX / sumW, sumY / sumW) else Pair(w / 2f, h / 2f)
    }

    private fun findShadowFloor(
        accR: FloatArray,
        accG: FloatArray,
        accB: FloatArray,
        n: Float,
    ): Float {
        val bins = IntArray(256)
        val step = 8
        var count = 0
        for (i in accR.indices step step) {
            val luma = ((0.299f * accR[i] + 0.587f * accG[i] + 0.114f * accB[i]) / n)
                .roundToInt()
                .coerceIn(0, 255)
            bins[luma]++
            count++
        }
        val target = (count * 0.08f).toInt()
        var running = 0
        for (b in 0 until 255) {
            running += bins[b]
            if (running >= target) {
                return (b * 0.55f).coerceAtMost(32f)
            }
        }
        return 0f
    }

    fun isFrameMotionMinimal(dx: Float, dy: Float): Boolean =
        abs(dx) < 25f && abs(dy) < 25f
}
