package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import com.example.model.PhotoAdjustments
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

data class HistogramData(
    val luminance: FloatArray = FloatArray(64),
    val red: FloatArray = FloatArray(64),
    val green: FloatArray = FloatArray(64),
    val blue: FloatArray = FloatArray(64),
)

object ImageProcessor {

    /**
     * Builds a fast hardware-accelerated Android ColorMatrix for live viewfinder & preview scrubbing.
     */
    fun buildColorMatrix(adj: PhotoAdjustments): ColorMatrix {
        val result = ColorMatrix()

        // Exposure (gain multiplier)
        val expGain = 2f.pow(adj.exposure * 1.15f)
        val expMatrix = ColorMatrix(
            floatArrayOf(
                expGain, 0f, 0f, 0f, 0f,
                0f, expGain, 0f, 0f, 0f,
                0f, 0f, expGain, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        result.postConcat(expMatrix)

        // Contrast + Fade matte lift
        val c = 1f + adj.contrast * 0.55f
        val fadeLift = adj.fade * 36f
        val t = (1f - c) * 127.5f + fadeLift
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        result.postConcat(contrastMatrix)

        // Warmth (temperature) + Tint
        val rShift = adj.warmth * 30f + adj.tint * 14f
        val gShift = -adj.tint * 18f
        val bShift = -adj.warmth * 30f + adj.tint * 14f
        val wbMatrix = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, rShift,
                0f, 1f, 0f, 0f, gShift,
                0f, 0f, 1f, 0f, bShift,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        result.postConcat(wbMatrix)

        // Saturation + mild Vibrance contribution
        val sat = (1f + adj.saturation + adj.vibrance * 0.35f).coerceIn(0f, 2.2f)
        val satMatrix = ColorMatrix().apply { setSaturation(sat) }
        result.postConcat(satMatrix)

        return result
    }

    /**
     * Ultra-fast native Skia C++ ColorMatrix-only pass (used for 30fps Live Photo motion frames).
     */
    fun applyColorMatrixOnly(source: Bitmap, adj: PhotoAdjustments): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(buildColorMatrix(adj))
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    /**
     * High-speed LUT-accelerated Lightroom-style rendering for final export & Studio preview.
     * Precomputes 256-entry tone/clarity lookup tables so even 2K images finish in ~80-150ms.
     */
    suspend fun applyAdjustments(
        source: Bitmap,
        adj: PhotoAdjustments,
        includeHeavyEffects: Boolean = true,
    ): Bitmap = withContext(Dispatchers.Default) {
        val w = source.width
        val h = source.height
        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(buildColorMatrix(adj))
        }
        canvas.drawBitmap(source, 0f, 0f, paint)

        val hasTonePass =
            abs(adj.highlights) > 0.01f ||
                abs(adj.shadows) > 0.01f ||
                adj.clarity > 0.02f
        val hasVib = abs(adj.vibrance) > 0.01f
        val grainStrength = if (includeHeavyEffects && adj.grain > 0.02f) (adj.grain * 24f).roundToInt() else 0

        if (hasTonePass || hasVib || grainStrength > 0) {
            val pixels = IntArray(w * h)
            output.getPixels(pixels, 0, w, 0, 0, w, h)

            // 256-entry LUT replaces millions of pow() calls!
            val toneLut = IntArray(256)
            if (hasTonePass) {
                val shadowsAmt = adj.shadows * 52f
                val highlightsAmt = adj.highlights * 52f
                val clarityAmt = adj.clarity * 0.25f
                for (l in 0..255) {
                    val luma = l / 255f
                    val inv = 1f - luma
                    val shadowWeight = inv * inv
                    val highlightWeight = luma * luma
                    var delta = shadowsAmt * shadowWeight + highlightsAmt * highlightWeight
                    if (clarityAmt > 0f) {
                        val norm = luma - 0.5f
                        delta += norm * (1f - abs(norm) * 1.4f) * clarityAmt * 110f
                    }
                    toneLut[l] = delta.roundToInt()
                }
            }

            val vibAmt = adj.vibrance * 0.45f
            val grainSpan = grainStrength * 2 + 1
            var rngState = 0x12345678

            for (i in pixels.indices) {
                val p = pixels[i]
                var r = (p ushr 16) and 0xFF
                var g = (p ushr 8) and 0xFF
                var b = p and 0xFF

                if (hasTonePass) {
                    val lumaIdx = ((77 * r + 150 * g + 29 * b) ushr 8).coerceIn(0, 255)
                    val delta = toneLut[lumaIdx]
                    r += delta
                    g += delta
                    b += delta
                }

                if (hasVib) {
                    val rc = r.coerceIn(0, 255)
                    val gc = g.coerceIn(0, 255)
                    val bc = b.coerceIn(0, 255)
                    val maxC = maxOf(rc, maxOf(gc, bc))
                    val avg = (rc + gc + bc) * 0.3333333f
                    val boost = (1f - (maxC - avg) / 255f) * vibAmt
                    r = (rc + (rc - avg) * boost).roundToInt()
                    g = (gc + (gc - avg) * boost).roundToInt()
                    b = (bc + (bc - avg) * boost).roundToInt()
                }

                if (grainStrength > 0) {
                    // Ultra-fast xorshift32 PRNG
                    rngState = rngState xor (rngState shl 13)
                    rngState = rngState xor (rngState ushr 17)
                    rngState = rngState xor (rngState shl 5)
                    val n = ((rngState ushr 1) % grainSpan) - grainStrength
                    r += n
                    g += n
                    b += n
                }

                val cr = if (r < 0) 0 else if (r > 255) 255 else r
                val cg = if (g < 0) 0 else if (g > 255) 255 else g
                val cb = if (b < 0) 0 else if (b > 255) 255 else b
                pixels[i] = -0x1000000 or (cr shl 16) or (cg shl 8) or cb
            }
            output.setPixels(pixels, 0, w, 0, 0, w, h)
        }

        // Warm analog corner light leak
        if (adj.lightLeak > 0.02f) {
            val leakPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, w * 0.65f, h * 0.55f,
                    intArrayOf(
                        Color.argb((adj.lightLeak * 125).roundToInt(), 255, 118, 42),
                        Color.argb((adj.lightLeak * 65).roundToInt(), 255, 184, 72),
                        Color.TRANSPARENT,
                    ),
                    floatArrayOf(0f, 0.35f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), leakPaint)
        }

        // Radial film vignette
        if (adj.vignette > 0.02f) {
            val radius = maxOf(w, h) * 0.72f
            val vigPaint = Paint().apply {
                shader = RadialGradient(
                    w / 2f, h / 2f, radius,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb((adj.vignette * 175).roundToInt(), 8, 8, 12),
                    ),
                    floatArrayOf(0.45f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), vigPaint)
        }

        // Classic 90s amber film date stamp
        if (adj.dateStamp) {
            drawDateStamp(canvas, w, h)
        }

        if (adj.signatureFrame) {
            return@withContext drawSignatureFrame(output, adj.presetId)
        }

        output
    }

    private fun drawSignatureFrame(source: Bitmap, presetId: String): Bitmap {
        val w = source.width
        val h = source.height
        val sidePad = (minOf(w, h) * 0.032f).roundToInt().coerceAtLeast(16)
        val bottomPad = (minOf(w, h) * 0.145f).roundToInt().coerceAtLeast(88)
        val outW = w + sidePad * 2
        val outH = h + sidePad + bottomPad

        val framed = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(framed)
        canvas.drawColor(Color.rgb(246, 245, 241))
        canvas.drawBitmap(source, sidePad.toFloat(), sidePad.toFloat(), null)

        val baseY = h + sidePad + bottomPad * 0.52f
        val titleSize = (bottomPad * 0.25f).coerceIn(18f, 44f)
        val subSize = (bottomPad * 0.16f).coerceIn(12f, 28f)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 20, 24)
            textSize = titleSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 76, 48)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(110, 114, 124)
            textSize = subSize
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }

        val leftX = sidePad.toFloat() + 4f
        canvas.drawCircle(leftX + titleSize * 0.35f, baseY - titleSize * 0.32f, titleSize * 0.32f, dotPaint)
        canvas.drawText("HONOR X6c · NOOR CAM", leftX + titleSize * 0.95f, baseY, brandPaint)

        val dateStr = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())
        val presetCode = com.example.model.VintagePresets.findById(presetId).code
        canvas.drawText("$presetCode  ·  50MP  ·  $dateStr", outW - sidePad.toFloat() - 4f, baseY, metaPaint)

        return framed
    }

    private fun drawDateStamp(canvas: Canvas, w: Int, h: Int) {
        val dateText = SimpleDateFormat("''yy  MM  dd", Locale.US).format(Date())
        val textSize = (minOf(w, h) * 0.042f).coerceIn(18f, 92f)
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(135, 255, 76, 18)
            this.textSize = textSize
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.08f
            textAlign = Paint.Align.RIGHT
        }
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 168, 62)
            this.textSize = textSize
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.08f
            textAlign = Paint.Align.RIGHT
        }
        val x = w - w * 0.055f
        val y = h - h * 0.05f
        canvas.drawText(dateText, x + 1.5f, y + 1.5f, glowPaint)
        canvas.drawText(dateText, x, y, corePaint)
    }

    /**
     * Multi-exposure HDR fusion with 2-stage handheld motion alignment and per-pixel anti-ghosting.
     * Frame 0 is treated as the sharp anchor exposure; secondary brackets are aligned to it and
     * any blurred or moving pixels are automatically rejected back to the crisp anchor.
     */
    suspend fun fuseHdrFrames(frames: List<Bitmap>): Bitmap = withContext(Dispatchers.Default) {
        if (frames.isEmpty()) throw IllegalArgumentException("No frames to fuse")
        if (frames.size == 1) return@withContext frames.first()

        val anchor = frames.first()
        val w = anchor.width
        val h = anchor.height
        val n = w * h

        val anchorPixels = IntArray(n)
        anchor.getPixels(anchorPixels, 0, w, 0, 0, w, h)

        val anchorLuma = FloatArray(n)
        val sumR = FloatArray(n)
        val sumG = FloatArray(n)
        val sumB = FloatArray(n)
        val sumW = FloatArray(n)

        var anchorMeanSum = 0.0
        for (i in 0 until n) {
            val p = anchorPixels[i]
            val r = ((p ushr 16) and 0xFF).toFloat()
            val g = ((p ushr 8) and 0xFF).toFloat()
            val b = (p and 0xFF).toFloat()
            val luma = 0.299f * r + 0.587f * g + 0.114f * b
            anchorLuma[i] = luma
            anchorMeanSum += luma

            val diff = luma / 255f - 0.5f
            // Boost anchor weight so crisp detail is preserved over softer brackets
            val w0 = (kotlin.math.exp(-(diff * diff) / (2f * 0.25f * 0.25f)) + 0.08f) * 1.45f
            sumR[i] = r * w0
            sumG[i] = g * w0
            sumB[i] = b * w0
            sumW[i] = w0
        }
        val anchorMean = (anchorMeanSum / n.coerceAtLeast(1)).toFloat().coerceAtLeast(8f)
        val anchorGradMap = buildNormalizedGradientMap(anchorLuma, w, h, targetWidth = 144)

        val framePixels = IntArray(n)
        val frameLuma = FloatArray(n)

        for (frameIdx in 1 until frames.size) {
            val raw = frames[frameIdx]
            val scaled = if (raw.width != w || raw.height != h) {
                Bitmap.createScaledBitmap(raw, w, h, true)
            } else {
                raw
            }
            scaled.getPixels(framePixels, 0, w, 0, 0, w, h)

            var frameMeanSum = 0.0
            for (i in 0 until n) {
                val p = framePixels[i]
                val r = (p ushr 16) and 0xFF
                val g = (p ushr 8) and 0xFF
                val b = p and 0xFF
                val luma = 0.299f * r + 0.587f * g + 0.114f * b
                frameLuma[i] = luma
                frameMeanSum += luma
            }
            val frameMean = (frameMeanSum / n.coerceAtLeast(1)).toFloat().coerceAtLeast(8f)
            val gainRatio = (anchorMean / frameMean).coerceIn(0.22f, 4.5f)

            // Stage 1: Coarse alignment via normalized edge-gradient map (handles large hand drift)
            val frameGradMap = buildNormalizedGradientMap(frameLuma, w, h, targetWidth = 144)
            val (coarseDx, coarseDy) = findCoarseShift(anchorGradMap, frameGradMap, w, h)

            // Stage 2: Fine 1px-accurate alignment using exposure-normalized local gradients
            val (dx, dy) = refineShiftFine(
                anchorLuma = anchorLuma,
                frameLuma = frameLuma,
                w = w,
                h = h,
                gainRatio = gainRatio,
                startDx = coarseDx,
                startDy = coarseDy,
            )

            for (y in 0 until h) {
                val sy = y - dy
                if (sy < 0 || sy >= h) continue
                val dstRow = y * w
                val srcRow = sy * w
                for (x in 0 until w) {
                    val sx = x - dx
                    if (sx < 0 || sx >= w) continue
                    val dstIdx = dstRow + x
                    val srcIdx = srcRow + sx

                    val p = framePixels[srcIdx]
                    val r = ((p ushr 16) and 0xFF).toFloat()
                    val g = ((p ushr 8) and 0xFF).toFloat()
                    val b = (p and 0xFF).toFloat()
                    val luma = frameLuma[srcIdx]
                    val aLuma = anchorLuma[dstIdx]

                    // Anti-ghosting check: allow genuine highlight recovery & shadow lift, reject motion/blur
                    val expectedLuma = (luma * gainRatio).coerceIn(0f, 255f)
                    val highlightAllowance = if (aLuma > 228f && luma < 245f) 78f else 0f
                    val shadowAllowance = if (aLuma < 26f && luma > 8f) 58f else 0f
                    val motionDiff = (abs(expectedLuma - aLuma) - highlightAllowance - shadowAllowance)
                        .coerceAtLeast(0f)

                    if (motionDiff > 40f) continue

                    val ghostWeight = kotlin.math.exp(-(motionDiff * motionDiff) / (2f * 16f * 16f))
                    val expDiff = luma / 255f - 0.5f
                    val expWeight = kotlin.math.exp(-(expDiff * expDiff) / (2f * 0.24f * 0.24f)) + 0.04f
                    val weight = expWeight * ghostWeight

                    sumR[dstIdx] += r * weight
                    sumG[dstIdx] += g * weight
                    sumB[dstIdx] += b * weight
                    sumW[dstIdx] += weight
                }
            }
        }

        val outPixels = IntArray(n)
        for (i in 0 until n) {
            val inv = 1f / sumW[i]
            val r = (sumR[i] * inv).roundToInt().coerceIn(0, 255)
            val g = (sumG[i] * inv).roundToInt().coerceIn(0, 255)
            val b = (sumB[i] * inv).roundToInt().coerceIn(0, 255)
            outPixels[i] = -0x1000000 or (r shl 16) or (g shl 8) or b
        }
        Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private data class GradientGrid(
        val gw: Int,
        val gh: Int,
        val values: FloatArray,
    )

    private fun buildNormalizedGradientMap(
        luma: FloatArray,
        w: Int,
        h: Int,
        targetWidth: Int,
    ): GradientGrid {
        val gw = targetWidth.coerceAtMost(w).coerceAtLeast(32)
        val gh = ((h.toFloat() / w.toFloat()) * gw).roundToInt().coerceAtLeast(32)
        val sampled = FloatArray(gw * gh)
        val stepX = w.toFloat() / gw
        val stepY = h.toFloat() / gh

        for (gy in 0 until gh) {
            val sy = (gy * stepY).toInt().coerceIn(0, h - 1)
            val srcRow = sy * w
            val dstRow = gy * gw
            for (gx in 0 until gw) {
                val sx = (gx * stepX).toInt().coerceIn(0, w - 1)
                sampled[dstRow + gx] = luma[srcRow + sx]
            }
        }

        val grad = FloatArray(gw * gh)
        var sum = 0f
        var count = 0
        for (gy in 1 until gh - 1) {
            val row = gy * gw
            for (gx in 1 until gw - 1) {
                val i = row + gx
                val gxVal = abs(sampled[i + 1] - sampled[i - 1])
                val gyVal = abs(sampled[i + gw] - sampled[i - gw])
                val mag = gxVal + gyVal
                grad[i] = mag
                sum += mag
                count++
            }
        }
        val invMean = if (count > 0 && sum > 1f) count / sum else 1f
        for (i in grad.indices) {
            grad[i] = (grad[i] * invMean).coerceAtMost(6f)
        }
        return GradientGrid(gw, gh, grad)
    }

    private fun findCoarseShift(
        anchor: GradientGrid,
        target: GradientGrid,
        fullW: Int,
        fullH: Int,
    ): Pair<Int, Int> {
        val gw = anchor.gw
        val gh = anchor.gh
        val maxShift = minOf(14, (gw - 6) / 3, (gh - 6) / 3).coerceAtLeast(1)
        val marginX = maxShift + 1
        val marginY = maxShift + 1

        var bestDx = 0
        var bestDy = 0
        var bestErr = Float.MAX_VALUE

        for (dy in -maxShift..maxShift) {
            for (dx in -maxShift..maxShift) {
                var err = 0f
                var samples = 0
                for (y in marginY until (gh - marginY) step 2) {
                    val aRow = y * gw
                    val tRow = (y - dy) * gw
                    for (x in marginX until (gw - marginX) step 2) {
                        err += abs(anchor.values[aRow + x] - target.values[tRow + (x - dx)])
                        samples++
                    }
                }
                if (samples > 0 && err < bestErr) {
                    bestErr = err
                    bestDx = dx
                    bestDy = dy
                }
            }
        }

        val scaleX = fullW.toFloat() / gw
        val scaleY = fullH.toFloat() / gh
        return Pair((bestDx * scaleX).roundToInt(), (bestDy * scaleY).roundToInt())
    }

    private fun refineShiftFine(
        anchorLuma: FloatArray,
        frameLuma: FloatArray,
        w: Int,
        h: Int,
        gainRatio: Float,
        startDx: Int,
        startDy: Int,
    ): Pair<Int, Int> {
        val marginX = (abs(startDx) + 24).coerceAtMost(w / 5)
        val marginY = (abs(startDy) + 24).coerceAtMost(h / 5)
        val stride = (minOf(w, h) / 70).coerceIn(8, 18)

        fun scoreShift(dx: Int, dy: Int): Float {
            var err = 0f
            var count = 0
            for (y in marginY until (h - marginY - 4) step stride) {
                val sy = y - dy
                if (sy < 0 || sy >= h - 4) continue
                val aRow = y * w
                val fRow = sy * w
                for (x in marginX until (w - marginX - 4) step stride) {
                    val sx = x - dx
                    if (sx < 0 || sx >= w - 4) continue
                    val aIdx = aRow + x
                    val fIdx = fRow + sx
                    // Compare local edge differences rather than raw exposure brightness
                    val aGx = anchorLuma[aIdx + 4] - anchorLuma[aIdx]
                    val aGy = anchorLuma[aIdx + 4 * w] - anchorLuma[aIdx]
                    val fGx = (frameLuma[fIdx + 4] - frameLuma[fIdx]) * gainRatio
                    val fGy = (frameLuma[fIdx + 4 * w] - frameLuma[fIdx]) * gainRatio
                    err += abs(aGx - fGx) + abs(aGy - fGy)
                    count++
                }
            }
            return if (count > 0) err / count else Float.MAX_VALUE
        }

        var bestDx = startDx
        var bestDy = startDy
        var bestScore = scoreShift(bestDx, bestDy)

        // Medium search (±8px, step 2)
        for (dy in (startDy - 8)..(startDy + 8) step 2) {
            for (dx in (startDx - 8)..(startDx + 8) step 2) {
                val s = scoreShift(dx, dy)
                if (s < bestScore) {
                    bestScore = s
                    bestDx = dx
                    bestDy = dy
                }
            }
        }

        // Exact 1px search (±2px, step 1)
        val midDx = bestDx
        val midDy = bestDy
        for (dy in (midDy - 2)..(midDy + 2)) {
            for (dx in (midDx - 2)..(midDx + 2)) {
                val s = scoreShift(dx, dy)
                if (s < bestScore) {
                    bestScore = s
                    bestDx = dx
                    bestDy = dy
                }
            }
        }

        return Pair(bestDx, bestDy)
    }

    /**
     * Computes a 64-bin RGB + Luminance histogram for the Lightroom-style Studio view.
     */
    suspend fun computeHistogram(bitmap: Bitmap): HistogramData = withContext(Dispatchers.Default) {
        val sample = if (bitmap.width > 140 || bitmap.height > 140) {
            val scale = 140f / maxOf(bitmap.width, bitmap.height)
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                false,
            )
        } else {
            bitmap
        }
        val pixels = IntArray(sample.width * sample.height)
        sample.getPixels(pixels, 0, sample.width, 0, 0, sample.width, sample.height)
        val lum = FloatArray(64)
        val red = FloatArray(64)
        val grn = FloatArray(64)
        val blu = FloatArray(64)

        for (p in pixels) {
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val l = ((77 * r + 150 * g + 29 * b) ushr 8).coerceIn(0, 255)
            red[r ushr 2]++
            grn[g ushr 2]++
            blu[b ushr 2]++
            lum[l ushr 2]++
        }

        val maxVal = maxOf(
            lum.maxOrNull() ?: 1f,
            red.maxOrNull() ?: 1f,
            grn.maxOrNull() ?: 1f,
            blu.maxOrNull() ?: 1f,
        ).coerceAtLeast(1f)

        for (i in 0 until 64) {
            lum[i] /= maxVal
            red[i] /= maxVal
            grn[i] /= maxVal
            blu[i] /= maxVal
        }
        HistogramData(lum, red, grn, blu)
    }

    /**
     * Fast integer-arithmetic HD sharpening pass (~8x faster than float loop).
     */
    suspend fun applyHdSharpen(source: Bitmap): Bitmap = withContext(Dispatchers.Default) {
        val w = source.width
        val h = source.height
        val src = IntArray(w * h)
        val dst = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        System.arraycopy(src, 0, dst, 0, src.size)

        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                val c = src[i]
                val u = src[i - w]
                val d = src[i + w]
                val l = src[i - 1]
                val r = src[i + 1]

                val cr = (c ushr 16) and 0xFF
                val cg = (c ushr 8) and 0xFF
                val cb = c and 0xFF

                val avgR = (((u ushr 16) and 0xFF) + ((d ushr 16) and 0xFF) + ((l ushr 16) and 0xFF) + ((r ushr 16) and 0xFF)) ushr 2
                val avgG = (((u ushr 8) and 0xFF) + ((d ushr 8) and 0xFF) + ((l ushr 8) and 0xFF) + ((r ushr 8) and 0xFF)) ushr 2
                val avgB = ((u and 0xFF) + (d and 0xFF) + (l and 0xFF) + (r and 0xFF)) ushr 2

                val outR = (cr + ((cr - avgR) * 3 shr 3)).coerceIn(0, 255)
                val outG = (cg + ((cg - avgG) * 3 shr 3)).coerceIn(0, 255)
                val outB = (cb + ((cb - avgB) * 3 shr 3)).coerceIn(0, 255)
                dst[i] = -0x1000000 or (outR shl 16) or (outG shl 8) or outB
            }
        }
        Bitmap.createBitmap(dst, w, h, Bitmap.Config.ARGB_8888)
    }
}
