package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.MediaStorage
import com.example.model.PhotoAdjustments
import com.example.model.VintagePresets
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "SmartEditAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class SmartEditResult(
    val adjustments: PhotoAdjustments,
    val sceneLabel: String,
    val critique: String,
)

class SmartEditAiService {

    private val presetIds = VintagePresets.all.map { it.id }

    private val smartEditSchema = Schema.obj(
        properties = mapOf(
            "sceneLabel" to Schema.string(
                description = "Short poetic Arabic label (2-4 words) describing the photo scene, e.g. 'غروب معماري دافئ' or 'سماء ليلية مرصعة'",
            ),
            "critique" to Schema.string(
                description = "Concise Arabic explanation (1-2 short sentences, Egyptian/modern neutral Arabic) of the Lightroom-like color and light adjustments applied to maximize photo quality.",
            ),
            "recommendedPresetId" to Schema.enumeration(
                values = presetIds,
                description = "Best matching vintage or clean film preset ID for this photo.",
            ),
            "exposure" to Schema.double(description = "Exposure shift from -0.6 to 0.6"),
            "contrast" to Schema.double(description = "Contrast shift from -0.5 to 0.6"),
            "highlights" to Schema.double(description = "Highlights recovery from -0.8 to 0.4"),
            "shadows" to Schema.double(description = "Shadows lift/deepen from -0.4 to 0.8"),
            "warmth" to Schema.double(description = "Temperature warmth from -0.6 to 0.6"),
            "tint" to Schema.double(description = "Green-magenta tint from -0.4 to 0.4"),
            "saturation" to Schema.double(description = "Saturation shift from -1.0 to 0.45"),
            "vibrance" to Schema.double(description = "Vibrance boost from -0.3 to 0.65"),
            "clarity" to Schema.double(description = "Clarity micro-contrast from 0.0 to 0.65"),
            "fade" to Schema.double(description = "Matte film fade from 0.0 to 0.35"),
            "vignette" to Schema.double(description = "Subtle edge vignette from 0.0 to 0.45"),
            "grain" to Schema.double(description = "Analog film grain from 0.0 to 0.35"),
        ),
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = smartEditSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            "You are a master Lightroom colorist and editorial photographer optimizing photos taken on an Honor X6c smartphone. " +
                "Inspect exposure, dynamic range, white balance, skin tones, sky/night noise, and mood carefully. " +
                "Return tasteful, natural, gallery-worthy adjustments — avoid over-saturating or blowing out highlights. " +
                "For night/astro photos, lift shadows gently, keep noise under control with mild clarity, deepen contrast slightly, and prefer cool clean tones or cinestill800. " +
                "For golden hour/portraits, prefer portra400 or kodak_gold with smooth highlight recovery. " +
                "Always write sceneLabel and critique in natural, warm Arabic."
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt,
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt,
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyzeAndOptimize(
        bitmap: Bitmap,
        keepDateStamp: Boolean,
        preferVintageMood: Boolean,
    ): SmartEditResult {
        val optimized = MediaStorage.downscaleIfNeeded(bitmap, 1024)
        val userPrompt = content {
            image(optimized)
            text(
                if (preferVintageMood) {
                    "Analyze this photo and produce a cinematic vintage Lightroom color-grade recipe that elevates light, mood, and texture while preserving detail."
                } else {
                    "Analyze this photo and produce the best possible balanced Lightroom edit to make it crisp, vivid, well-exposed, and professional."
                }
            )
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("لم يُرجع نموذج الذكاء الاصطناعي أي نتيجة. حاول مرة أخرى.")
        }

        val json = JSONObject(jsonText)
        val presetId = json.optString("recommendedPresetId", "natural").let { candidate ->
            if (candidate in presetIds) candidate else "natural"
        }

        val adjustments = PhotoAdjustments(
            presetId = presetId,
            exposure = json.optDouble("exposure", 0.0).toFloat().coerceIn(-0.8f, 0.8f),
            contrast = json.optDouble("contrast", 0.0).toFloat().coerceIn(-0.7f, 0.7f),
            highlights = json.optDouble("highlights", 0.0).toFloat().coerceIn(-0.9f, 0.6f),
            shadows = json.optDouble("shadows", 0.0).toFloat().coerceIn(-0.6f, 0.9f),
            warmth = json.optDouble("warmth", 0.0).toFloat().coerceIn(-0.8f, 0.8f),
            tint = json.optDouble("tint", 0.0).toFloat().coerceIn(-0.6f, 0.6f),
            saturation = json.optDouble("saturation", 0.0).toFloat().coerceIn(-1.0f, 0.6f),
            vibrance = json.optDouble("vibrance", 0.0).toFloat().coerceIn(-0.5f, 0.8f),
            clarity = json.optDouble("clarity", 0.1).toFloat().coerceIn(0f, 0.8f),
            fade = json.optDouble("fade", 0.0).toFloat().coerceIn(0f, 0.5f),
            vignette = json.optDouble("vignette", 0.0).toFloat().coerceIn(0f, 0.6f),
            grain = json.optDouble("grain", 0.0).toFloat().coerceIn(0f, 0.5f),
            dateStamp = keepDateStamp,
        )

        return SmartEditResult(
            adjustments = adjustments,
            sceneLabel = json.optString("sceneLabel", "تعديل ذكي متوازن"),
            critique = json.optString("critique", "تمت موازنة الإضاءة والظلال والألوان للحصول على أفضل نتيجة ممكنة."),
        )
    }
}
