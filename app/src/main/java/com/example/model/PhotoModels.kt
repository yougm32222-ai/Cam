package com.example.model

import androidx.compose.ui.graphics.Color

enum class AppTab(val label: String) {
    CAMERA("الكاميرا"),
    ASTRO("النجوم"),
    STUDIO("الاستوديو"),
    GALLERY("المعرض"),
}

enum class CaptureFlashMode(val label: String) {
    OFF("إيقاف"),
    AUTO("تلقائي"),
    ON("تشغيل"),
    TORCH("كشاف"),
}

enum class GridOverlayMode(val label: String) {
    NONE("بدون"),
    RULE_OF_THIRDS("3×3"),
    GOLDEN_RATIO("ذهبية"),
    CROSSHAIR("تقاطع"),
}

enum class AspectRatioOption(val label: String, val ratio: Float) {
    RATIO_4_3("4:3", 3f / 4f),
    RATIO_3_2("3:2", 2f / 3f),
    RATIO_16_9("16:9", 9f / 16f),
    RATIO_1_1("1:1", 1f),
}

enum class AstroStackMode(
    val label: String,
    val description: String,
) {
    NOISE_REDUCTION(
        label = "تقليل الضوضاء",
        description = "دمج متوسط الإطارات للحصول على سماء صافية بأقل تشويش.",
    ),
    STAR_TRAILS(
        label = "مسار النجوم",
        description = "أخذ أعلى إضاءة لكل بكسل لصناعة أقواس ضوئية للنجوم.",
    ),
    DEEP_SKY_BOOST(
        label = "تعزيز المجرة",
        description = "دمج ذكي مع رفع التباين وإبراز النجوم الخافتة ودرب التبانة.",
    ),
}

data class PhotoAdjustments(
    val presetId: String = "natural",
    val exposure: Float = 0f,       // -1f .. +1f
    val contrast: Float = 0f,       // -1f .. +1f
    val highlights: Float = 0f,     // -1f .. +1f
    val shadows: Float = 0f,        // -1f .. +1f
    val warmth: Float = 0f,         // -1f .. +1f
    val tint: Float = 0f,           // -1f .. +1f
    val saturation: Float = 0f,     // -1f .. +1f
    val vibrance: Float = 0f,       // -1f .. +1f
    val clarity: Float = 0f,        // 0f .. 1f
    val fade: Float = 0f,           // 0f .. 1f
    val vignette: Float = 0f,       // 0f .. 1f
    val grain: Float = 0f,          // 0f .. 1f
    val lightLeak: Float = 0f,      // 0f .. 1f
    val dateStamp: Boolean = false,
    val signatureFrame: Boolean = false,
) {
    fun scaled(intensity: Float): PhotoAdjustments {
        val f = intensity.coerceIn(0f, 1f)
        return copy(
            exposure = exposure * f,
            contrast = contrast * f,
            highlights = highlights * f,
            shadows = shadows * f,
            warmth = warmth * f,
            tint = tint * f,
            saturation = saturation * f,
            vibrance = vibrance * f,
            clarity = clarity * f,
            fade = fade * f,
            vignette = vignette * f,
            grain = grain * f,
            lightLeak = lightLeak * f,
        )
    }

    fun isDefault(): Boolean =
        presetId == "natural" &&
            exposure == 0f &&
            contrast == 0f &&
            highlights == 0f &&
            shadows == 0f &&
            warmth == 0f &&
            tint == 0f &&
            saturation == 0f &&
            vibrance == 0f &&
            clarity == 0f &&
            fade == 0f &&
            vignette == 0f &&
            grain == 0f &&
            lightLeak == 0f &&
            !dateStamp &&
            !signatureFrame
}

data class VintagePreset(
    val id: String,
    val nameAr: String,
    val code: String,
    val swatchColor: Color,
    val baseAdjustments: PhotoAdjustments,
)

object VintagePresets {
    val all: List<VintagePreset> = listOf(
        VintagePreset(
            id = "natural",
            nameAr = "أصلي",
            code = "STD",
            swatchColor = Color(0xFFD8D5CC),
            baseAdjustments = PhotoAdjustments(presetId = "natural"),
        ),
        VintagePreset(
            id = "portra400",
            nameAr = "بورترا 400",
            code = "P400",
            swatchColor = Color(0xFFE9BA87),
            baseAdjustments = PhotoAdjustments(
                presetId = "portra400",
                exposure = 0.08f,
                contrast = -0.06f,
                highlights = -0.18f,
                shadows = 0.22f,
                warmth = 0.22f,
                tint = 0.05f,
                saturation = -0.08f,
                vibrance = 0.14f,
                fade = 0.12f,
                grain = 0.18f,
            ),
        ),
        VintagePreset(
            id = "kodak_gold",
            nameAr = "كوداك جولد",
            code = "KG200",
            swatchColor = Color(0xFFF3B249),
            baseAdjustments = PhotoAdjustments(
                presetId = "kodak_gold",
                exposure = 0.05f,
                contrast = 0.14f,
                highlights = -0.10f,
                shadows = 0.10f,
                warmth = 0.42f,
                tint = 0.08f,
                saturation = 0.16f,
                vibrance = 0.20f,
                vignette = 0.22f,
                grain = 0.24f,
            ),
        ),
        VintagePreset(
            id = "fuji_classic",
            nameAr = "فوجي كلاسيك",
            code = "CC",
            swatchColor = Color(0xFF7CA4A0),
            baseAdjustments = PhotoAdjustments(
                presetId = "fuji_classic",
                exposure = -0.04f,
                contrast = 0.20f,
                highlights = -0.24f,
                shadows = 0.08f,
                warmth = -0.08f,
                tint = -0.06f,
                saturation = -0.18f,
                vibrance = 0.10f,
                clarity = 0.22f,
                fade = 0.14f,
                grain = 0.16f,
            ),
        ),
        VintagePreset(
            id = "cinestill800",
            nameAr = "سينستيل 800",
            code = "800T",
            swatchColor = Color(0xFF4CA9D9),
            baseAdjustments = PhotoAdjustments(
                presetId = "cinestill800",
                exposure = 0.02f,
                contrast = 0.22f,
                highlights = -0.12f,
                shadows = 0.25f,
                warmth = -0.34f,
                tint = 0.16f,
                saturation = 0.12f,
                vibrance = 0.26f,
                vignette = 0.34f,
                grain = 0.28f,
                lightLeak = 0.25f,
            ),
        ),
        VintagePreset(
            id = "ilford_bw",
            nameAr = "أبيض وأسود",
            code = "HP5",
            swatchColor = Color(0xFF8E9299),
            baseAdjustments = PhotoAdjustments(
                presetId = "ilford_bw",
                exposure = 0.02f,
                contrast = 0.34f,
                highlights = -0.15f,
                shadows = 0.15f,
                saturation = -1.0f,
                clarity = 0.38f,
                fade = 0.16f,
                vignette = 0.28f,
                grain = 0.34f,
            ),
        ),
        VintagePreset(
            id = "polaroid90",
            nameAr = "بولارويد 90",
            code = "POL",
            swatchColor = Color(0xFFB6C6A4),
            baseAdjustments = PhotoAdjustments(
                presetId = "polaroid90",
                exposure = 0.10f,
                contrast = -0.18f,
                highlights = -0.20f,
                shadows = 0.28f,
                warmth = 0.18f,
                tint = -0.12f,
                saturation = -0.22f,
                fade = 0.38f,
                vignette = 0.30f,
                grain = 0.26f,
                lightLeak = 0.32f,
            ),
        ),
        VintagePreset(
            id = "vintage70s",
            nameAr = "السبعينات",
            code = "70S",
            swatchColor = Color(0xFFC98B55),
            baseAdjustments = PhotoAdjustments(
                presetId = "vintage70s",
                exposure = 0.04f,
                contrast = 0.08f,
                warmth = 0.56f,
                tint = 0.14f,
                saturation = -0.24f,
                fade = 0.30f,
                vignette = 0.44f,
                grain = 0.42f,
                lightLeak = 0.38f,
                dateStamp = true,
            ),
        ),
        VintagePreset(
            id = "tokyo_neon",
            nameAr = "نيون نايت",
            code = "NEON",
            swatchColor = Color(0xFFC25AFF),
            baseAdjustments = PhotoAdjustments(
                presetId = "tokyo_neon",
                exposure = 0.06f,
                contrast = 0.28f,
                highlights = -0.10f,
                shadows = 0.20f,
                warmth = -0.28f,
                tint = 0.38f,
                saturation = 0.26f,
                vibrance = 0.42f,
                clarity = 0.28f,
                vignette = 0.35f,
            ),
        ),
        VintagePreset(
            id = "kodak_ektar",
            nameAr = "إكتار 100",
            code = "EK100",
            swatchColor = Color(0xFFE06B3A),
            baseAdjustments = PhotoAdjustments(
                presetId = "kodak_ektar",
                exposure = 0.04f,
                contrast = 0.26f,
                highlights = -0.14f,
                shadows = 0.06f,
                warmth = 0.26f,
                tint = 0.10f,
                saturation = 0.28f,
                vibrance = 0.30f,
                clarity = 0.24f,
                vignette = 0.18f,
                grain = 0.14f,
            ),
        ),
        VintagePreset(
            id = "fuji_superia",
            nameAr = "سوبيريا 400",
            code = "S400",
            swatchColor = Color(0xFF6DA888),
            baseAdjustments = PhotoAdjustments(
                presetId = "fuji_superia",
                exposure = 0.06f,
                contrast = 0.12f,
                highlights = -0.18f,
                shadows = 0.20f,
                warmth = -0.10f,
                tint = -0.22f,
                saturation = 0.06f,
                vibrance = 0.18f,
                fade = 0.14f,
                vignette = 0.20f,
                grain = 0.26f,
            ),
        ),
        VintagePreset(
            id = "agfa_vista",
            nameAr = "أجفا فيستا",
            code = "AGFA",
            swatchColor = Color(0xFFE57A6A),
            baseAdjustments = PhotoAdjustments(
                presetId = "agfa_vista",
                exposure = 0.08f,
                contrast = 0.18f,
                highlights = -0.12f,
                shadows = 0.12f,
                warmth = 0.28f,
                tint = 0.22f,
                saturation = 0.18f,
                vibrance = 0.24f,
                fade = 0.10f,
                vignette = 0.24f,
                grain = 0.28f,
            ),
        ),
        VintagePreset(
            id = "disposable_98",
            nameAr = "كاميرا 98",
            code = "1998",
            swatchColor = Color(0xFFD9B664),
            baseAdjustments = PhotoAdjustments(
                presetId = "disposable_98",
                exposure = 0.10f,
                contrast = -0.08f,
                highlights = -0.22f,
                shadows = 0.30f,
                warmth = 0.22f,
                tint = -0.18f,
                saturation = -0.10f,
                fade = 0.32f,
                vignette = 0.36f,
                grain = 0.44f,
                lightLeak = 0.40f,
                dateStamp = true,
            ),
        ),
        VintagePreset(
            id = "kodachrome_64",
            nameAr = "كوداكروم",
            code = "KC64",
            swatchColor = Color(0xFFD64F3F),
            baseAdjustments = PhotoAdjustments(
                presetId = "kodachrome_64",
                exposure = -0.02f,
                contrast = 0.32f,
                highlights = -0.20f,
                shadows = -0.06f,
                warmth = 0.34f,
                tint = 0.12f,
                saturation = 0.14f,
                vibrance = 0.22f,
                clarity = 0.30f,
                vignette = 0.32f,
                grain = 0.22f,
            ),
        ),
        VintagePreset(
            id = "golden_hour",
            nameAr = "ذهبي غروب",
            code = "SUN",
            swatchColor = Color(0xFFF5A442),
            baseAdjustments = PhotoAdjustments(
                presetId = "golden_hour",
                exposure = 0.12f,
                contrast = 0.06f,
                highlights = -0.14f,
                shadows = 0.24f,
                warmth = 0.62f,
                tint = 0.10f,
                saturation = 0.12f,
                vibrance = 0.28f,
                fade = 0.14f,
                vignette = 0.22f,
                grain = 0.18f,
                lightLeak = 0.42f,
            ),
        ),
        VintagePreset(
            id = "teal_orange",
            nameAr = "سينمائي",
            code = "CINE",
            swatchColor = Color(0xFF3E8FA6),
            baseAdjustments = PhotoAdjustments(
                presetId = "teal_orange",
                exposure = -0.02f,
                contrast = 0.28f,
                highlights = -0.16f,
                shadows = 0.18f,
                warmth = -0.24f,
                tint = -0.14f,
                saturation = 0.16f,
                vibrance = 0.32f,
                clarity = 0.26f,
                vignette = 0.36f,
                grain = 0.20f,
            ),
        ),
        VintagePreset(
            id = "pastel_dream",
            nameAr = "باستيل ناعم",
            code = "PAST",
            swatchColor = Color(0xFFE8C2CA),
            baseAdjustments = PhotoAdjustments(
                presetId = "pastel_dream",
                exposure = 0.18f,
                contrast = -0.22f,
                highlights = -0.26f,
                shadows = 0.36f,
                warmth = 0.14f,
                tint = 0.20f,
                saturation = -0.26f,
                vibrance = 0.18f,
                fade = 0.34f,
                grain = 0.12f,
            ),
        ),
        VintagePreset(
            id = "lomo_cross",
            nameAr = "لومو 80",
            code = "LOMO",
            swatchColor = Color(0xFF8FA846),
            baseAdjustments = PhotoAdjustments(
                presetId = "lomo_cross",
                exposure = 0.04f,
                contrast = 0.38f,
                highlights = -0.08f,
                shadows = 0.06f,
                warmth = 0.30f,
                tint = -0.34f,
                saturation = 0.34f,
                vibrance = 0.28f,
                vignette = 0.56f,
                grain = 0.36f,
                lightLeak = 0.28f,
            ),
        ),
        VintagePreset(
            id = "sepia_1920",
            nameAr = "سيبيا قديم",
            code = "SEP",
            swatchColor = Color(0xFFA87B51),
            baseAdjustments = PhotoAdjustments(
                presetId = "sepia_1920",
                exposure = 0.04f,
                contrast = 0.18f,
                highlights = -0.18f,
                shadows = 0.16f,
                warmth = 0.72f,
                tint = 0.08f,
                saturation = -0.78f,
                fade = 0.28f,
                vignette = 0.48f,
                grain = 0.40f,
                dateStamp = true,
            ),
        ),
        VintagePreset(
            id = "noir_high",
            nameAr = "نوار درامي",
            code = "NOIR",
            swatchColor = Color(0xFF5C6068),
            baseAdjustments = PhotoAdjustments(
                presetId = "noir_high",
                exposure = -0.08f,
                contrast = 0.54f,
                highlights = 0.08f,
                shadows = -0.14f,
                saturation = -1.0f,
                clarity = 0.46f,
                fade = 0.06f,
                vignette = 0.52f,
                grain = 0.38f,
            ),
        ),
    )

    fun findById(id: String): VintagePreset =
        all.find { it.id == id } ?: all.first()
}

data class CameraSettings(
    val hdModeEnabled: Boolean = false,
    val hdrEnabled: Boolean = false,
    val livePhotoEnabled: Boolean = false,
    val flashMode: CaptureFlashMode = CaptureFlashMode.OFF,
    val timerSeconds: Int = 0, // 0, 3, 10
    val gridMode: GridOverlayMode = GridOverlayMode.RULE_OF_THIRDS,
    val showHorizonLevel: Boolean = true,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_4_3,
    val dateStampEnabled: Boolean = false,
    val mirrorFrontCamera: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val selectedPresetId: String = "natural",
    val filterIntensity: Float = 1.0f,
    val signatureFrameEnabled: Boolean = false,
    val macroModeEnabled: Boolean = false,
    val volumeButtonShutterEnabled: Boolean = true,
    val showLiveHistogram: Boolean = false,
    val shutterSoundEnabled: Boolean = true,
)
