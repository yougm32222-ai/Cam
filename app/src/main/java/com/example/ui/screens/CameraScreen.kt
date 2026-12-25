package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RenderEffect
import android.hardware.camera2.CameraCharacteristics
import android.media.AudioManager
import android.media.MediaActionSound
import android.os.Build
import android.util.Log
import android.util.Size
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.East
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CapturedPhotoEntity
import com.example.data.MediaStorage
import com.example.engine.HistogramData
import com.example.engine.ImageProcessor
import com.example.engine.LivePhotoRingBuffer
import com.example.engine.WideAngleEngine
import com.example.model.AspectRatioOption
import com.example.model.CameraSettings
import com.example.model.CaptureFlashMode
import com.example.model.PhotoAdjustments
import com.example.model.VintagePresets
import com.example.ui.components.AspectRatioFrameOverlay
import com.example.ui.components.CameraGridOverlay
import com.example.ui.components.FocusReticleOverlay
import com.example.ui.components.HorizonLevelOverlay
import com.example.ui.components.LightroomHistogram
import com.example.ui.theme.FilmAmber
import com.example.ui.theme.GlassOverlay
import com.example.ui.theme.GlassPillSurface
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LiveCoral
import com.example.ui.theme.MutedPewter
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PureBlack
import com.example.ui.theme.StarlightCyan
import com.example.ui.theme.TelemetryMonoStyle
import com.example.ui.theme.WarmIvory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "CameraScreen"

private enum class QuickCameraMode(val label: String) {
    LIVE("لايف"),
    VINTAGE("فنتج"),
    PHOTO("صورة"),
    MACRO("ماكرو"),
    HD("HI-RES"),
    ASTRO("نجوم"),
}

private enum class WideSubMode(val label: String) {
    OPTICAL("منظور 0.5×"),
    STITCH_3("بانوراما 3 لقطات"),
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CameraScreen(
    settings: CameraSettings,
    latestPhoto: CapturedPhotoEntity?,
    astroCaptureRequested: Boolean,
    astroFrameCount: Int,
    volumeShutterEvents: SharedFlow<Unit>,
    onConsumeAstroRequest: () -> Unit,
    onUpdateSettings: ((CameraSettings) -> CameraSettings) -> Unit,
    onPhotoCaptured: (Bitmap, List<Bitmap>, Boolean, String?) -> Unit,
    onHighResCaptured: (File) -> Unit,
    onAstroFramesCaptured: (List<Bitmap>) -> Unit,
    onOpenGallery: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenAstroTab: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val captureExecutor = remember { Executors.newSingleThreadExecutor() }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val liveRingBuffer = remember { LivePhotoRingBuffer(capacity = 26) }
    val audioManager = remember { runCatching { context.getSystemService(AudioManager::class.java) }.getOrNull() }
    var shutterSound by remember { mutableStateOf<MediaActionSound?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val loaded = runCatching {
                MediaActionSound().apply { load(MediaActionSound.SHUTTER_CLICK) }
            }.getOrNull()
            withContext(Dispatchers.Main) {
                shutterSound = loaded
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            captureExecutor.shutdown()
            analysisExecutor.shutdown()
            runCatching { shutterSound?.release() }
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var cameraBindError by remember { mutableStateOf<String?>(null) }

    var showFiltersStrip by remember { mutableStateOf(settings.selectedPresetId != "natural") }
    var showEvSlider by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    var zoomRatio by remember { mutableFloatStateOf(if (settings.macroModeEnabled) 2f else 1f) }
    var minHardwareZoom by remember { mutableFloatStateOf(1f) }
    var maxHardwareZoom by remember { mutableFloatStateOf(4f) }
    var showPinchZoomBubble by remember { mutableStateOf(false) }
    var pinchZoomTrigger by remember { mutableIntStateOf(0) }
    var maxSensorMpLabel by remember { mutableStateOf("") }
    var digitalWideEnabled by remember { mutableStateOf(false) }
    var wideSubMode by remember { mutableStateOf(WideSubMode.OPTICAL) }
    var wideStrength by remember { mutableFloatStateOf(0.72f) }
    var wideFrames by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var wideGhostEdge by remember { mutableStateOf<ImageBitmap?>(null) }

    var exposureEv by remember { mutableFloatStateOf(0f) }
    var focusTap by remember { mutableStateOf<Offset?>(null) }
    var aeAfLocked by remember { mutableStateOf(false) }
    var useFallbackPreviewFrames by remember { mutableStateOf(false) }
    var liveHistogram by remember { mutableStateOf(HistogramData()) }

    var isCapturing by remember { mutableStateOf(false) }
    var countdownSeconds by remember { mutableIntStateOf(0) }
    var shutterFlashAlpha by remember { mutableFloatStateOf(0f) }
    var selfieScreenFlashAlpha by remember { mutableFloatStateOf(0f) }
    var liveCaptureBadge by remember { mutableStateOf<String?>(null) }
    var astroBurstProgress by remember { mutableStateOf<String?>(null) }

    val selectedPreset = remember(settings.selectedPresetId) {
        VintagePresets.findById(settings.selectedPresetId)
    }
    val activeScaledAdj = remember(selectedPreset, settings.filterIntensity) {
        if (selectedPreset.id == "natural") {
            PhotoAdjustments()
        } else {
            selectedPreset.baseAdjustments.scaled(settings.filterIntensity)
        }
    }

    val activeQuickMode = remember(
        settings.livePhotoEnabled,
        settings.macroModeEnabled,
        settings.hdModeEnabled,
        settings.selectedPresetId,
    ) {
        when {
            settings.livePhotoEnabled -> QuickCameraMode.LIVE
            settings.macroModeEnabled -> QuickCameraMode.MACRO
            settings.hdModeEnabled -> QuickCameraMode.HD
            settings.selectedPresetId != "natural" -> QuickCameraMode.VINTAGE
            else -> QuickCameraMode.PHOTO
        }
    }

    // Bind CameraX hardware (capped 720p preview for ultra-smooth 60fps + real-time GPU filter shaders)
    LaunchedEffect(
        hasCameraPermission,
        lensFacing,
        settings.hdModeEnabled,
        settings.livePhotoEnabled,
        previewViewRef,
    ) {
        val previewView = previewViewRef ?: return@LaunchedEffect
        if (!hasCameraPermission) return@LaunchedEffect
        try {
            val provider = withContext(Dispatchers.Main) {
                val future = ProcessCameraProvider.getInstance(context)
                suspendCancellableCoroutine<ProcessCameraProvider> { cont ->
                    future.addListener(
                        {
                            try {
                                cont.resume(future.get())
                            } catch (e: Exception) {
                                cont.resumeWithException(e)
                            }
                        },
                        ContextCompat.getMainExecutor(context),
                    )
                }
            }

            val smoothResolution = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        Size(720, 1280),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                    )
                )
                .build()

            val preview = Preview.Builder()
                .setResolutionSelector(smoothResolution)
                .build()
                .also { it.setSurfaceProvider(previewView.surfaceProvider) }

            val captureMode = if (settings.hdModeEnabled) {
                ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
            } else {
                ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
            }
            val captureResolution = if (settings.hdModeEnabled) {
                // Use the true highest native JPEG resolution supported by the sensor!
                ResolutionSelector.Builder()
                    .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                    .build()
            } else {
                ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1200, 1600),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                        )
                    )
                    .build()
            }

            val capture = ImageCapture.Builder()
                .setCaptureMode(captureMode)
                .setResolutionSelector(captureResolution)
                .setJpegQuality(if (settings.hdModeEnabled) 98 else 92)
                .setFlashMode(
                    when (settings.flashMode) {
                        CaptureFlashMode.ON -> ImageCapture.FLASH_MODE_ON
                        CaptureFlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
                        else -> ImageCapture.FLASH_MODE_OFF
                    }
                )
                .build()

            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            provider.unbindAll()
            useFallbackPreviewFrames = false

            val boundCamera = if (settings.livePhotoEnabled) {
                liveRingBuffer.clear()
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(smoothResolution)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analyzer ->
                        val mirrorFront = lensFacing == CameraSelector.LENS_FACING_FRONT && settings.mirrorFrontCamera
                        analyzer.setAnalyzer(analysisExecutor) { image ->
                            try {
                                liveRingBuffer.pushFromImageProxy(image, mirrorFront)
                            } finally {
                                image.close()
                            }
                        }
                    }
                try {
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, capture, analysis)
                } catch (e: Exception) {
                    Log.w(TAG, "3-usecase CameraX bind failed; falling back to preview bitmap Live buffer", e)
                    useFallbackPreviewFrames = true
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                }
            } else {
                liveRingBuffer.clear()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
            }

            camera = boundCamera
            imageCapture = capture
            cameraBindError = null
            val hwMinZoom = boundCamera.cameraInfo.zoomState.value?.minZoomRatio ?: 1f
            val hwMaxZoom = boundCamera.cameraInfo.zoomState.value?.maxZoomRatio ?: 4f
            minHardwareZoom = hwMinZoom
            maxHardwareZoom = hwMaxZoom.coerceAtLeast(hwMinZoom + 0.5f)
            maxSensorMpLabel = queryMaxSensorMpLabel(boundCamera)
            runCatching { boundCamera.cameraControl.enableTorch(settings.flashMode == CaptureFlashMode.TORCH) }
            runCatching { boundCamera.cameraControl.setZoomRatio(zoomRatio.coerceIn(hwMinZoom, maxHardwareZoom)) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Camera bind failed", e)
            cameraBindError = "الكاميرا غير متاحة على هذا الجهاز حالياً"
        }
    }

    // Fallback 24fps preview-bitmap Live buffer if device rejects simultaneous Preview + Capture + Analysis
    LaunchedEffect(
        settings.livePhotoEnabled,
        useFallbackPreviewFrames,
        previewViewRef,
        lensFacing,
        settings.mirrorFrontCamera,
    ) {
        if (!settings.livePhotoEnabled || !useFallbackPreviewFrames) return@LaunchedEffect
        val pv = previewViewRef ?: return@LaunchedEffect
        val mirrorFront = lensFacing == CameraSelector.LENS_FACING_FRONT && settings.mirrorFrontCamera
        while (isActive) {
            delay(40L)
            val bmp = pv.bitmap
            if (bmp != null) {
                withContext(Dispatchers.Default) {
                    liveRingBuffer.pushBitmapDirect(bmp, mirrorFront)
                }
            }
        }
    }

    // Apply GPU ColorMatrix filter directly onto the live PreviewView whenever preset or intensity changes
    LaunchedEffect(previewViewRef, activeScaledAdj) {
        val pv = previewViewRef ?: return@LaunchedEffect
        applyLiveColorFilterToView(pv, activeScaledAdj)
    }

    LaunchedEffect(settings.flashMode, camera, imageCapture) {
        runCatching {
            imageCapture?.flashMode = when (settings.flashMode) {
                CaptureFlashMode.ON -> ImageCapture.FLASH_MODE_ON
                CaptureFlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
                else -> ImageCapture.FLASH_MODE_OFF
            }
            camera?.cameraControl?.enableTorch(settings.flashMode == CaptureFlashMode.TORCH)
        }
    }

    LaunchedEffect(zoomRatio, camera, minHardwareZoom, maxHardwareZoom) {
        runCatching {
            camera?.cameraControl?.setZoomRatio(zoomRatio.coerceIn(minHardwareZoom, maxHardwareZoom))
        }
    }

    LaunchedEffect(exposureEv, camera) {
        val state = camera?.cameraInfo?.exposureState ?: return@LaunchedEffect
        val step = state.exposureCompensationStep.toFloat()
        if (step > 0f) {
            val targetIdx = (exposureEv / step).toInt()
                .coerceIn(state.exposureCompensationRange.lower, state.exposureCompensationRange.upper)
            runCatching { camera?.cameraControl?.setExposureCompensationIndex(targetIdx) }
        }
    }

    LaunchedEffect(focusTap, aeAfLocked) {
        if (focusTap != null && !aeAfLocked) {
            delay(1600)
            if (!aeAfLocked) focusTap = null
        }
    }

    LaunchedEffect(pinchZoomTrigger) {
        if (pinchZoomTrigger > 0) {
            delay(1100)
            showPinchZoomBubble = false
        }
    }

    // Ultra-lightweight live RGB histogram (only runs when user enables it and idle)
    LaunchedEffect(settings.showLiveHistogram, previewViewRef) {
        if (!settings.showLiveHistogram) return@LaunchedEffect
        val pv = previewViewRef ?: return@LaunchedEffect
        while (isActive) {
            if (!isCapturing && pv.isAttachedToWindow) {
                val bmp = runCatching { pv.bitmap }.getOrNull()
                if (bmp != null) {
                    liveHistogram = ImageProcessor.computeHistogram(bmp)
                }
            }
            delay(650L)
        }
    }

    val animatedFlash by animateFloatAsState(shutterFlashAlpha, label = "shutterFlash")
    LaunchedEffect(shutterFlashAlpha) {
        if (shutterFlashAlpha > 0f) {
            delay(75)
            shutterFlashAlpha = 0f
        }
    }

    fun triggerHaptic() {
        if (settings.hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    fun playShutterClick() {
        if (settings.shutterSoundEnabled && audioManager?.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            runCatching { shutterSound?.play(MediaActionSound.SHUTTER_CLICK) }
        }
    }

    suspend fun withSelfieScreenFlash(block: suspend () -> Unit) {
        val useScreenFlash = lensFacing == CameraSelector.LENS_FACING_FRONT &&
            (settings.flashMode == CaptureFlashMode.ON || settings.flashMode == CaptureFlashMode.AUTO)
        if (!useScreenFlash) {
            block()
            return
        }
        val activity = context as? Activity
        val prevBrightness = activity?.window?.attributes?.screenBrightness ?: -1f
        try {
            runCatching {
                activity?.window?.let { win ->
                    val attrs = win.attributes
                    attrs.screenBrightness = 1.0f
                    win.attributes = attrs
                }
            }
            selfieScreenFlashAlpha = 0.96f
            delay(165L)
            block()
        } finally {
            selfieScreenFlashAlpha = 0f
            runCatching {
                activity?.window?.let { win ->
                    val attrs = win.attributes
                    attrs.screenBrightness = prevBrightness
                    win.attributes = attrs
                }
            }
        }
    }

    fun performCapture(astroMode: Boolean = false) {
        val capture = imageCapture
        if (capture == null || isCapturing) return
        scope.launch {
            isCapturing = true
            try {
                if (settings.timerSeconds > 0 && !astroMode) {
                    for (sec in settings.timerSeconds downTo 1) {
                        countdownSeconds = sec
                        triggerHaptic()
                        delay(1000)
                    }
                    countdownSeconds = 0
                } else if (astroMode) {
                    for (sec in 3 downTo 1) {
                        countdownSeconds = sec
                        triggerHaptic()
                        delay(1000)
                    }
                    countdownSeconds = 0
                }

                triggerHaptic()
                val mirror = lensFacing == CameraSelector.LENS_FACING_FRONT && settings.mirrorFrontCamera

                if (astroMode) {
                    val frames = mutableListOf<Bitmap>()
                    for (i in 1..astroFrameCount) {
                        astroBurstProgress = "التقاط النجوم $i / $astroFrameCount"
                        val bmp = captureBitmapFromCameraX(capture, captureExecutor, mirror)
                        if (bmp != null) {
                            frames.add(bmp)
                            shutterFlashAlpha = 0.2f
                        }
                        delay(180)
                    }
                    astroBurstProgress = null
                    if (frames.isNotEmpty()) {
                        onAstroFramesCaptured(frames)
                    }
                } else if (settings.hdrEnabled && camera != null) {
                    val expState = camera?.cameraInfo?.exposureState
                    val range = expState?.exposureCompensationRange
                    val baseIdx = expState?.exposureCompensationIndex ?: 0
                    val evStep = expState?.exposureCompensationStep?.toFloat()?.takeIf { it > 0f } ?: 0.5f
                    val negOffset = (-1.5f / evStep).toInt().coerceAtMost(-1)
                    val posOffset = (0.7f / evStep).toInt().coerceAtLeast(1)
                    val brackets = if (range != null && range.upper > range.lower) {
                        listOf(
                            baseIdx, // Capture crisp base anchor FIRST before any hand drift
                            (baseIdx + negOffset).coerceIn(range.lower, range.upper),
                            (baseIdx + posOffset).coerceIn(range.lower, range.upper),
                        ).distinct()
                    } else {
                        listOf(baseIdx)
                    }

                    liveCaptureBadge = "HDR"
                    val bracketFrames = mutableListOf<Bitmap>()
                    try {
                        for ((idx, evIdx) in brackets.withIndex()) {
                            if (idx > 0) {
                                camera?.cameraControl?.setExposureCompensationIndex(evIdx)
                                delay(45L)
                            }
                            val frame = captureBitmapFromCameraX(capture, captureExecutor, mirror)
                            if (frame != null) bracketFrames.add(frame)
                        }
                    } finally {
                        camera?.cameraControl?.setExposureCompensationIndex(baseIdx)
                    }
                    shutterFlashAlpha = 0.45f
                    playShutterClick()
                    if (bracketFrames.isNotEmpty()) {
                        liveCaptureBadge = "تثبيت HDR..."
                        val fused = ImageProcessor.fuseHdrFrames(bracketFrames)
                        val cropped = cropBitmapToAspectRatio(fused, settings.aspectRatio)
                        onPhotoCaptured(cropped, emptyList(), true, null)
                    }
                    liveCaptureBadge = null
                } else if (digitalWideEnabled && wideSubMode == WideSubMode.STITCH_3) {
                    shutterFlashAlpha = 0.4f
                    playShutterClick()
                    val frame = captureBitmapFromCameraX(capture, captureExecutor, mirror)
                    if (frame != null) {
                        val updated = wideFrames + frame
                        if (updated.size >= 3) {
                            liveCaptureBadge = "جاري دمج 0.5×..."
                            val stitched = WideAngleEngine.stitchWidePanorama(updated)
                            onPhotoCaptured(stitched, emptyList(), false, "0.5× بانوراما واسعة")
                            wideFrames = emptyList()
                            wideGhostEdge = null
                            liveCaptureBadge = null
                        } else {
                            wideFrames = updated
                            // Extract the right 28% of the captured frame as a translucent alignment strip on the left edge
                            wideGhostEdge = withContext(Dispatchers.Default) {
                                val stripW = (frame.width * 0.28f).toInt().coerceAtLeast(1)
                                val startX = (frame.width - stripW).coerceAtLeast(0)
                                Bitmap.createBitmap(frame, startX, 0, stripW, frame.height).asImageBitmap()
                            }
                        }
                    }
                } else if (digitalWideEnabled && wideSubMode == WideSubMode.OPTICAL) {
                    liveCaptureBadge = "0.5× ديجيتال"
                    shutterFlashAlpha = 0.45f
                    playShutterClick()
                    val hero = captureBitmapFromCameraX(capture, captureExecutor, mirror)
                    if (hero != null) {
                        val warped = WideAngleEngine.applyDigitalUltraWideEffect(hero, wideStrength)
                        onPhotoCaptured(warped, emptyList(), false, "عدسة 0.5× ديجيتال")
                    }
                    liveCaptureBadge = null
                } else if (settings.livePhotoEnabled) {
                    // iPhone-style Live Photo: capture hero shot + 220ms post-shutter motion
                    liveCaptureBadge = "LIVE"
                    withSelfieScreenFlash {
                        shutterFlashAlpha = 0.4f
                        playShutterClick()
                        val hero = captureBitmapFromCameraX(capture, captureExecutor, mirror)
                        if (liveRingBuffer.count() < 4) {
                            val pv = previewViewRef
                            repeat(8) {
                                delay(28L)
                                pv?.bitmap?.let { bmp ->
                                    withContext(Dispatchers.Default) {
                                        liveRingBuffer.pushBitmapDirect(bmp, mirror)
                                    }
                                }
                            }
                        } else {
                            delay(220L)
                        }
                        val smoothFrames = withContext(Dispatchers.Default) {
                            liveRingBuffer.snapshotBitmaps()
                        }
                        if (hero != null) {
                            val cropped = cropBitmapToAspectRatio(hero, settings.aspectRatio)
                            onPhotoCaptured(cropped, smoothFrames, false, null)
                        }
                    }
                    liveCaptureBadge = null
                } else if (settings.hdModeEnabled) {
                    // Stock-camera style full-sensor High-Resolution capture straight to JPEG file
                    liveCaptureBadge = if (maxSensorMpLabel.isNotBlank()) "HI-RES $maxSensorMpLabel" else "HI-RES"
                    withSelfieScreenFlash {
                        shutterFlashAlpha = 0.45f
                        playShutterClick()
                        val outFile = MediaStorage.createInternalJpegFile(context, prefix = "HIRES")
                        val savedFile = captureHighResToFile(capture, captureExecutor, outFile, mirror)
                        if (savedFile != null) {
                            onHighResCaptured(savedFile)
                        } else {
                            outFile.delete()
                        }
                    }
                    liveCaptureBadge = null
                } else {
                    withSelfieScreenFlash {
                        shutterFlashAlpha = 0.5f
                        playShutterClick()
                        val hero = captureBitmapFromCameraX(capture, captureExecutor, mirror)
                        if (hero != null) {
                            val cropped = cropBitmapToAspectRatio(hero, settings.aspectRatio)
                            val label = if (!settings.macroModeEnabled && zoomRatio < 0.75f) "0.5× واسع" else null
                            onPhotoCaptured(cropped, emptyList(), false, label)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Capture failed", e)
            } finally {
                isCapturing = false
                countdownSeconds = 0
                astroBurstProgress = null
                liveCaptureBadge = null
            }
        }
    }

    fun performBurstCapture() {
        val capture = imageCapture
        if (capture == null || isCapturing) return
        if (settings.livePhotoEnabled || settings.hdModeEnabled || (digitalWideEnabled && wideSubMode == WideSubMode.STITCH_3)) {
            performCapture(astroMode = false)
            return
        }
        scope.launch {
            isCapturing = true
            val mirror = lensFacing == CameraSelector.LENS_FACING_FRONT && settings.mirrorFrontCamera
            try {
                for (i in 1..6) {
                    liveCaptureBadge = "متتالي $i/6"
                    triggerHaptic()
                    playShutterClick()
                    shutterFlashAlpha = 0.25f
                    val frame = captureBitmapFromCameraX(capture, captureExecutor, mirror)
                    if (frame != null) {
                        val cropped = if (digitalWideEnabled) {
                            WideAngleEngine.applyDigitalUltraWideEffect(frame, wideStrength)
                        } else {
                            cropBitmapToAspectRatio(frame, settings.aspectRatio)
                        }
                        onPhotoCaptured(cropped, emptyList(), false, "متتالي $i/6")
                    }
                    delay(100L)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Burst capture failed", e)
            } finally {
                isCapturing = false
                liveCaptureBadge = null
            }
        }
    }

    fun stitchCurrentWideFramesNow() {
        if (wideFrames.size < 2 || isCapturing) return
        scope.launch {
            isCapturing = true
            try {
                liveCaptureBadge = "جاري دمج 0.5×..."
                val stitched = WideAngleEngine.stitchWidePanorama(wideFrames)
                onPhotoCaptured(stitched, emptyList(), false, "0.5× بانوراما واسعة")
                wideFrames = emptyList()
                wideGhostEdge = null
            } catch (e: Exception) {
                Log.e(TAG, "Early wide stitch failed", e)
            } finally {
                isCapturing = false
                liveCaptureBadge = null
            }
        }
    }

    val latestPerformCapture by rememberUpdatedState { performCapture(astroMode = false) }
    val canCaptureWithVolume by rememberUpdatedState(
        settings.volumeButtonShutterEnabled && hasCameraPermission && !isCapturing && !showSettingsSheet
    )
    LaunchedEffect(volumeShutterEvents) {
        volumeShutterEvents.collect {
            if (canCaptureWithVolume) {
                latestPerformCapture()
            }
        }
    }

    LaunchedEffect(astroCaptureRequested, hasCameraPermission, imageCapture) {
        if (astroCaptureRequested && hasCameraPermission && imageCapture != null) {
            onConsumeAstroRequest()
            performCapture(astroMode = true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
    ) {
        if (!hasCameraPermission) {
            CameraPermissionFallback(
                onGrantClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenStudio = onOpenStudio,
                onOpenAstro = onOpenAstroTab,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(camera, minHardwareZoom, maxHardwareZoom) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    if (zoomChange.isFinite() && kotlin.math.abs(zoomChange - 1f) > 0.01f) {
                                        if (digitalWideEnabled) {
                                            digitalWideEnabled = false
                                            wideFrames = emptyList()
                                            wideGhostEdge = null
                                        }
                                        zoomRatio = (zoomRatio * zoomChange).coerceIn(minHardwareZoom, maxHardwareZoom)
                                        showPinchZoomBubble = true
                                        pinchZoomTrigger += 1
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(camera, aeAfLocked) {
                        detectTapGestures(
                            onTap = { offset ->
                                val pv = previewViewRef ?: return@detectTapGestures
                                val cam = camera ?: return@detectTapGestures
                                runCatching {
                                    if (aeAfLocked) {
                                        cam.cameraControl.cancelFocusAndMetering()
                                        aeAfLocked = false
                                    }
                                    focusTap = offset
                                    val point = pv.meteringPointFactory.createPoint(offset.x, offset.y)
                                    val action = FocusMeteringAction.Builder(point).build()
                                    cam.cameraControl.startFocusAndMetering(action)
                                }
                            },
                            onLongPress = { offset ->
                                val pv = previewViewRef ?: return@detectTapGestures
                                val cam = camera ?: return@detectTapGestures
                                runCatching {
                                    triggerHaptic()
                                    focusTap = offset
                                    aeAfLocked = true
                                    val point = pv.meteringPointFactory.createPoint(offset.x, offset.y)
                                    val action = FocusMeteringAction.Builder(point)
                                        .disableAutoCancel()
                                        .build()
                                    cam.cameraControl.startFocusAndMetering(action)
                                }
                            },
                            onDoubleTap = {
                                triggerHaptic()
                                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                    CameraSelector.LENS_FACING_FRONT
                                } else {
                                    CameraSelector.LENS_FACING_BACK
                                }
                                zoomRatio = 1f
                                digitalWideEnabled = false
                                wideFrames = emptyList()
                                wideGhostEdge = null
                                aeAfLocked = false
                                focusTap = null
                            },
                        )
                    },
            ) {
                if (cameraBindError != null) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = FilmAmber, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(cameraBindError.orEmpty(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "جرّب الفلاتر الفنتج أو تجميع النجوم أو التعديل الذكي بالذكاء الاصطناعي في الاستوديو.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = onOpenStudio,
                            colors = ButtonDefaults.buttonColors(containerColor = FilmAmber, contentColor = ObsidianBg),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("الاستوديو الذكي")
                        }
                    }
                } else {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                // COMPATIBLE (TextureView) allows real-time GPU RenderEffect/ColorMatrix Vintage Filters
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            }.also { pv ->
                                previewViewRef = pv
                                applyLiveColorFilterToView(pv, activeScaledAdj)
                            }
                        },
                        update = { pv ->
                            applyLiveColorFilterToView(pv, activeScaledAdj)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Real-time Light Leak & Film Vignette overlay matching active vintage filter
                    if (activeScaledAdj.vignette > 0.02f || activeScaledAdj.lightLeak > 0.02f) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (activeScaledAdj.lightLeak > 0.02f) {
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFFFF762A).copy(alpha = activeScaledAdj.lightLeak * 0.42f),
                                            Color(0xFFFFB848).copy(alpha = activeScaledAdj.lightLeak * 0.2f),
                                            Color.Transparent,
                                        ),
                                        start = Offset.Zero,
                                        end = Offset(size.width * 0.65f, size.height * 0.55f),
                                    )
                                )
                            }
                            if (activeScaledAdj.vignette > 0.02f) {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = activeScaledAdj.vignette * 0.62f),
                                        ),
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = maxOf(size.width, size.height) * 0.7f,
                                    )
                                )
                            }
                        }
                    }
                }

                // Subtle viewfinder framing guide matching active Aspect Ratio
                if (!digitalWideEnabled && settings.aspectRatio != AspectRatioOption.RATIO_16_9) {
                    AspectRatioFrameOverlay(targetPortraitRatio = settings.aspectRatio.ratio)
                }

                // Grid, Horizon Level, Macro Guide & Focus Reticle
                CameraGridOverlay(mode = settings.gridMode)
                HorizonLevelOverlay(
                    enabled = settings.showHorizonLevel,
                    modifier = Modifier.align(Alignment.Center),
                )
                if (settings.macroModeEnabled) {
                    MacroFocusGuideOverlay(
                        torchOn = settings.flashMode == CaptureFlashMode.TORCH,
                        onToggleTorch = {
                            onUpdateSettings {
                                it.copy(
                                    flashMode = if (it.flashMode == CaptureFlashMode.TORCH) {
                                        CaptureFlashMode.OFF
                                    } else {
                                        CaptureFlashMode.TORCH
                                    }
                                )
                            }
                        },
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                if (digitalWideEnabled) {
                    DigitalWideGuideOverlay(
                        subMode = wideSubMode,
                        capturedCount = wideFrames.size,
                        ghostEdge = wideGhostEdge,
                        onStitchNow = { stitchCurrentWideFramesNow() },
                        onResetFrames = {
                            wideFrames = emptyList()
                            wideGhostEdge = null
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                FocusReticleOverlay(tapOffset = focusTap, locked = aeAfLocked)

                // Top & Bottom subtle cinematic gradient scrims
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(125.dp)
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(PureBlack.copy(alpha = 0.75f), Color.Transparent))),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, PureBlack.copy(alpha = 0.94f)))),
                )

                // FLOATING TOP GLASS HUD
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Left glass capsule: Flash + Timer + HDR
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(GlassPillSurface)
                            .border(0.6.dp, HairlineBorder, CircleShape)
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                val next = when (settings.flashMode) {
                                    CaptureFlashMode.OFF -> CaptureFlashMode.AUTO
                                    CaptureFlashMode.AUTO -> CaptureFlashMode.ON
                                    CaptureFlashMode.ON -> CaptureFlashMode.TORCH
                                    CaptureFlashMode.TORCH -> CaptureFlashMode.OFF
                                }
                                onUpdateSettings { it.copy(flashMode = next) }
                            },
                            modifier = Modifier.testTag("camera_flash_button"),
                        ) {
                            val icon = when (settings.flashMode) {
                                CaptureFlashMode.OFF -> Icons.Rounded.FlashOff
                                CaptureFlashMode.AUTO -> Icons.Rounded.FlashAuto
                                CaptureFlashMode.ON -> Icons.Rounded.FlashOn
                                CaptureFlashMode.TORCH -> Icons.Rounded.Highlight
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = stringResource(R.string.toggle_flash_desc),
                                tint = if (settings.flashMode == CaptureFlashMode.OFF) WarmIvory else FilmAmber,
                                modifier = Modifier.size(19.dp),
                            )
                        }

                        IconButton(
                            onClick = {
                                val next = when (settings.timerSeconds) {
                                    0 -> 3
                                    3 -> 10
                                    else -> 0
                                }
                                onUpdateSettings { it.copy(timerSeconds = next) }
                            },
                            modifier = Modifier.testTag("camera_timer_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = stringResource(R.string.toggle_timer_desc),
                                    tint = if (settings.timerSeconds > 0) FilmAmber else WarmIvory,
                                    modifier = Modifier.size(19.dp),
                                )
                                if (settings.timerSeconds > 0) {
                                    Text(
                                        text = "${settings.timerSeconds}",
                                        style = TelemetryMonoStyle.copy(color = FilmAmber, fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                        modifier = Modifier.align(Alignment.BottomEnd),
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { onUpdateSettings { it.copy(hdrEnabled = !it.hdrEnabled) } }
                                .padding(horizontal = 10.dp)
                                .testTag("camera_hdr_toggle"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "HDR",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (settings.hdrEnabled) StarlightCyan else WarmIvory.copy(alpha = 0.72f),
                                ),
                            )
                        }
                    }

                    // Center Honor X6c / Active Film / Live Badge
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(GlassPillSurface)
                            .border(0.6.dp, HairlineBorder, CircleShape)
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        settings.livePhotoEnabled -> LiveCoral
                                        digitalWideEnabled || settings.macroModeEnabled -> StarlightCyan
                                        settings.hdModeEnabled -> FilmAmber
                                        selectedPreset.id != "natural" -> selectedPreset.swatchColor
                                        else -> FilmAmber
                                    }
                                ),
                        )
                        Text(
                            text = when {
                                digitalWideEnabled && wideSubMode == WideSubMode.STITCH_3 -> "0.5× واسع (${wideFrames.size}/3)"
                                digitalWideEnabled -> "0.5× ديجيتال"
                                settings.livePhotoEnabled -> "LIVE 30fps"
                                settings.macroModeEnabled -> "MACRO · ${String.format(Locale.US, "%.1f", zoomRatio)}×"
                                settings.hdModeEnabled -> if (maxSensorMpLabel.isNotBlank()) "HI-RES · $maxSensorMpLabel" else "HI-RES"
                                selectedPreset.id != "natural" -> "${selectedPreset.nameAr} · ${(settings.filterIntensity * 100).toInt()}%"
                                else -> "HONOR X6c"
                            },
                            style = TelemetryMonoStyle.copy(color = WarmIvory, fontSize = 10.sp),
                        )
                    }

                    // Right glass capsule: Honor Signature Frame + Filters + Settings
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(GlassPillSurface)
                            .border(0.6.dp, HairlineBorder, CircleShape)
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                onUpdateSettings { it.copy(signatureFrameEnabled = !it.signatureFrameEnabled) }
                            },
                            modifier = Modifier.testTag("camera_frame_toggle"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoSizeSelectLarge,
                                contentDescription = "إطار هونر X6c",
                                tint = if (settings.signatureFrameEnabled) FilmAmber else WarmIvory.copy(alpha = 0.78f),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        IconButton(
                            onClick = { showFiltersStrip = !showFiltersStrip },
                            modifier = Modifier.testTag("camera_filters_toggle"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterVintage,
                                contentDescription = stringResource(R.string.toggle_filters_desc),
                                tint = if (showFiltersStrip || selectedPreset.id != "natural") FilmAmber else WarmIvory,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("camera_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.toggle_settings_desc),
                                tint = WarmIvory,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }

                // Live Date Stamp preview badge when enabled
                if (settings.dateStampEnabled || selectedPreset.baseAdjustments.dateStamp) {
                    Text(
                        text = "'26  12  24",
                        style = TelemetryMonoStyle.copy(color = Color(0xFFFFA83E), fontSize = 11.sp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 66.dp, end = 16.dp),
                    )
                }

                // Countdown Overlay
                if (countdownSeconds > 0) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(PureBlack.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$countdownSeconds",
                            style = MaterialTheme.typography.displaySmall.copy(color = FilmAmber, fontSize = 88.sp),
                        )
                    }
                }

                // Live RGB Histogram (Pro telemetry when enabled in Settings)
                if (settings.showLiveHistogram) {
                    LightroomHistogram(
                        data = liveHistogram,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .statusBarsPadding()
                            .padding(top = 66.dp, start = 14.dp)
                            .size(width = 112.dp, height = 48.dp),
                    )
                }

                // Pinch-to-Zoom live readout pill
                AnimatedVisibility(
                    visible = showPinchZoomBubble && !isCapturing,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(GlassOverlay)
                            .border(0.8.dp, FilmAmber.copy(alpha = 0.65f), CircleShape)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1f×", zoomRatio),
                            style = TelemetryMonoStyle.copy(
                                color = FilmAmber,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }

                val banner = astroBurstProgress ?: liveCaptureBadge
                if (banner != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 66.dp)
                            .clip(CircleShape)
                            .background(GlassOverlay)
                            .border(0.8.dp, StarlightCyan.copy(alpha = 0.6f), CircleShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = StarlightCyan)
                        Text(banner, style = MaterialTheme.typography.labelLarge.copy(color = WarmIvory))
                    }
                } else if (aeAfLocked) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 66.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(FilmAmber.copy(alpha = 0.92f))
                            .clickable {
                                runCatching { camera?.cameraControl?.cancelFocusAndMetering() }
                                aeAfLocked = false
                                focusTap = null
                            }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("camera_aeaf_lock_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "إلغاء قفل التركيز والتعريض",
                            tint = ObsidianBg,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "AE/AF قفل التركيز",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = ObsidianBg,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }

                // BOTTOM FLOATING PRO CONTROLS DECK
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Optional EV Brightness Slider
                    AnimatedVisibility(visible = showEvSlider, enter = fadeIn(), exit = fadeOut()) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 24.dp)
                                .clip(CircleShape)
                                .background(GlassOverlay)
                                .border(0.6.dp, HairlineBorder, CircleShape)
                                .padding(horizontal = 14.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = FilmAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = String.format(Locale.US, "%+.1f", exposureEv),
                                style = TelemetryMonoStyle.copy(color = FilmAmber),
                                modifier = Modifier.width(38.dp),
                            )
                            Slider(
                                value = exposureEv,
                                onValueChange = { exposureEv = it },
                                valueRange = -2f..2f,
                                modifier = Modifier.weight(1f).height(32.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = FilmAmber,
                                    activeTrackColor = FilmAmber,
                                    inactiveTrackColor = GraphiteSurface,
                                ),
                            )
                        }
                    }

                    // Filter Intensity Slider when a Vintage Preset is active
                    AnimatedVisibility(
                        visible = showFiltersStrip && selectedPreset.id != "natural",
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 28.dp)
                                .clip(CircleShape)
                                .background(GlassPillSurface)
                                .border(0.5.dp, HairlineBorder, CircleShape)
                                .padding(horizontal = 14.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("قوة الفلتر", style = MaterialTheme.typography.labelMedium.copy(color = WarmIvory))
                            Slider(
                                value = settings.filterIntensity,
                                onValueChange = { v -> onUpdateSettings { it.copy(filterIntensity = v) } },
                                valueRange = 0.25f..1.0f,
                                modifier = Modifier.weight(1f).height(28.dp).padding(horizontal = 8.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = selectedPreset.swatchColor,
                                    activeTrackColor = selectedPreset.swatchColor,
                                    inactiveTrackColor = GraphiteSurface,
                                ),
                            )
                            Text(
                                text = "${(settings.filterIntensity * 100).toInt()}%",
                                style = TelemetryMonoStyle.copy(color = selectedPreset.swatchColor),
                            )
                        }
                    }

                    // Real-time Vintage Film Swatch Carousel
                    AnimatedVisibility(visible = showFiltersStrip, enter = fadeIn(), exit = fadeOut()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            VintagePresets.all.forEach { preset ->
                                val selected = settings.selectedPresetId == preset.id
                                Column(
                                    modifier = Modifier
                                        .clickable {
                                            onUpdateSettings { it.copy(selectedPresetId = preset.id) }
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(preset.swatchColor, preset.swatchColor.copy(alpha = 0.65f))
                                                )
                                            )
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) WarmIvory else Color.White.copy(alpha = 0.22f),
                                                shape = CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = preset.code,
                                            style = MaterialTheme.typography.labelSmall.copy(color = ObsidianBg, fontSize = 9.sp),
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = preset.nameAr,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (selected) FilmAmber else WarmIvory.copy(alpha = 0.85f),
                                            fontSize = 10.sp,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    // Digital 0.5x Ultra-Wide control bar (shown when 0.5x digital is active)
                    AnimatedVisibility(visible = digitalWideEnabled, enter = fadeIn(), exit = fadeOut()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(GlassOverlay)
                                    .border(0.6.dp, StarlightCyan.copy(alpha = 0.45f), CircleShape)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                WideSubMode.entries.forEach { sm ->
                                    val smSelected = wideSubMode == sm
                                    Box(
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(CircleShape)
                                            .background(if (smSelected) StarlightCyan else Color.Transparent)
                                            .clickable {
                                                wideSubMode = sm
                                                wideFrames = emptyList()
                                                wideGhostEdge = null
                                            }
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = sm.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = if (smSelected) ObsidianBg else WarmIvory,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                }
                            }

                            if (wideSubMode == WideSubMode.OPTICAL) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(GlassPillSurface)
                                        .border(0.5.dp, HairlineBorder, CircleShape)
                                        .padding(horizontal = 14.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("انحناء 0.5×", style = MaterialTheme.typography.labelMedium.copy(color = WarmIvory))
                                    Slider(
                                        value = wideStrength,
                                        onValueChange = { wideStrength = it },
                                        valueRange = 0.35f..1.0f,
                                        modifier = Modifier.weight(1f).height(28.dp).padding(horizontal = 8.dp),
                                        colors = SliderDefaults.colors(
                                            thumbColor = StarlightCyan,
                                            activeTrackColor = StarlightCyan,
                                            inactiveTrackColor = GraphiteSurface,
                                        ),
                                    )
                                    Text(
                                        text = "${(wideStrength * 100).toInt()}%",
                                        style = TelemetryMonoStyle.copy(color = StarlightCyan),
                                    )
                                }
                            }
                        }
                    }

                    // Zoom & EV floating pills (always includes 0.5x — native if supported, digital otherwise!)
                    val zoomOptions = if (settings.macroModeEnabled) {
                        listOf(1.5f, 2f, 3f, 4f)
                    } else {
                        listOf(0.5f, 1f, 2f, 3f)
                    }
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .clip(CircleShape)
                            .background(GlassPillSurface)
                            .border(0.6.dp, HairlineBorder, CircleShape)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        zoomOptions.forEach { z ->
                            val isHalfPill = z < 0.75f
                            val active = if (isHalfPill) {
                                digitalWideEnabled || zoomRatio < 0.75f
                            } else {
                                !digitalWideEnabled && kotlin.math.abs(zoomRatio - z) < 0.2f
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            active && isHalfPill -> StarlightCyan
                                            active -> WarmIvory
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable {
                                        if (isHalfPill) {
                                            if (minHardwareZoom <= 0.7f) {
                                                digitalWideEnabled = false
                                                wideFrames = emptyList()
                                                wideGhostEdge = null
                                                zoomRatio = minHardwareZoom.coerceAtLeast(0.5f)
                                            } else {
                                                // Phone lacks hardware 0.5x lens -> activate Digital 0.5x mode!
                                                zoomRatio = 1f
                                                digitalWideEnabled = true
                                                if (settings.livePhotoEnabled) {
                                                    onUpdateSettings { it.copy(livePhotoEnabled = false) }
                                                }
                                            }
                                        } else {
                                            digitalWideEnabled = false
                                            wideFrames = emptyList()
                                            wideGhostEdge = null
                                            zoomRatio = z
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("camera_zoom_${if (isHalfPill) "05x" else "${z.toInt()}x"}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                val zLabel = when {
                                    isHalfPill -> "0.5×"
                                    z % 1f == 0f -> "${z.toInt()}×"
                                    else -> String.format(Locale.US, "%.1f×", z)
                                }
                                Text(
                                    text = zLabel,
                                    style = TelemetryMonoStyle.copy(
                                        color = if (active) ObsidianBg else WarmIvory,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(if (showEvSlider) FilmAmber else Color.Transparent)
                                .clickable { showEvSlider = !showEvSlider }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (exposureEv == 0f) "EV" else String.format(Locale.US, "%+.1f", exposureEv),
                                style = TelemetryMonoStyle.copy(color = if (showEvSlider) ObsidianBg else WarmIvory),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.1f))
                                .clickable {
                                    val all = AspectRatioOption.entries
                                    val nextIdx = (all.indexOf(settings.aspectRatio) + 1) % all.size
                                    onUpdateSettings { it.copy(aspectRatio = all[nextIdx]) }
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("camera_aspect_ratio_pill"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = settings.aspectRatio.label,
                                style = TelemetryMonoStyle.copy(color = FilmAmber, fontSize = 10.sp),
                            )
                        }
                    }

                    // Flagship Camera Mode Dial
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        QuickCameraMode.entries.forEach { mode ->
                            val selected = activeQuickMode == mode
                            Column(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        when (mode) {
                                            QuickCameraMode.LIVE -> {
                                                digitalWideEnabled = false
                                                wideFrames = emptyList()
                                                wideGhostEdge = null
                                                if (settings.macroModeEnabled) zoomRatio = 1f
                                                onUpdateSettings {
                                                    it.copy(
                                                        livePhotoEnabled = true,
                                                        hdModeEnabled = false,
                                                        macroModeEnabled = false,
                                                    )
                                                }
                                            }
                                            QuickCameraMode.VINTAGE -> {
                                                showFiltersStrip = true
                                                if (settings.macroModeEnabled) zoomRatio = 1f
                                                onUpdateSettings {
                                                    it.copy(
                                                        livePhotoEnabled = false,
                                                        hdModeEnabled = false,
                                                        macroModeEnabled = false,
                                                        selectedPresetId = if (it.selectedPresetId == "natural") "portra400" else it.selectedPresetId,
                                                    )
                                                }
                                            }
                                            QuickCameraMode.PHOTO -> {
                                                showFiltersStrip = false
                                                if (settings.macroModeEnabled) zoomRatio = 1f
                                                onUpdateSettings {
                                                    it.copy(
                                                        livePhotoEnabled = false,
                                                        hdModeEnabled = false,
                                                        macroModeEnabled = false,
                                                        selectedPresetId = "natural",
                                                    )
                                                }
                                            }
                                            QuickCameraMode.MACRO -> {
                                                digitalWideEnabled = false
                                                wideFrames = emptyList()
                                                wideGhostEdge = null
                                                zoomRatio = 2f
                                                onUpdateSettings {
                                                    it.copy(
                                                        macroModeEnabled = true,
                                                        livePhotoEnabled = false,
                                                        hdModeEnabled = false,
                                                    )
                                                }
                                            }
                                            QuickCameraMode.HD -> {
                                                digitalWideEnabled = false
                                                wideFrames = emptyList()
                                                wideGhostEdge = null
                                                if (settings.macroModeEnabled) zoomRatio = 1f
                                                onUpdateSettings {
                                                    it.copy(
                                                        hdModeEnabled = true,
                                                        livePhotoEnabled = false,
                                                        macroModeEnabled = false,
                                                    )
                                                }
                                            }
                                            QuickCameraMode.ASTRO -> onOpenAstroTab()
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = when {
                                            selected && mode == QuickCameraMode.LIVE -> LiveCoral
                                            selected && mode == QuickCameraMode.MACRO -> StarlightCyan
                                            selected -> FilmAmber
                                            else -> WarmIvory.copy(alpha = 0.68f)
                                        },
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                )
                                if (selected) {
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when (mode) {
                                                    QuickCameraMode.LIVE -> LiveCoral
                                                    QuickCameraMode.MACRO -> StarlightCyan
                                                    else -> FilmAmber
                                                }
                                            ),
                                    )
                                }
                            }
                        }
                    }

                    // Dual-Ring Tactile Shutter Deck
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Circular Gallery Orb
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(GlassOverlay)
                                .border(1.2.dp, HairlineBorder, CircleShape)
                                .clickable(onClick = onOpenGallery)
                                .testTag("camera_gallery_thumb"),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (latestPhoto != null && File(latestPhoto.filePath).exists()) {
                                AsyncImage(
                                    model = File(latestPhoto.filePath),
                                    contentDescription = stringResource(R.string.open_gallery_desc),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = stringResource(R.string.open_gallery_desc),
                                    tint = WarmIvory,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        // Leica/Honor Precision Dual-Ring Shutter Button
                        val shutterScale by animateFloatAsState(if (isCapturing) 0.88f else 1f, label = "shutterScale")
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .scale(shutterScale)
                                .clip(CircleShape)
                                .border(
                                    width = 3.dp,
                                    color = when {
                                        settings.livePhotoEnabled -> LiveCoral
                                        digitalWideEnabled || settings.macroModeEnabled -> StarlightCyan
                                        else -> WarmIvory
                                    },
                                    shape = CircleShape,
                                )
                                .combinedClickable(
                                    enabled = !isCapturing,
                                    onClick = { performCapture(astroMode = false) },
                                    onLongClick = { performBurstCapture() },
                                )
                                .padding(6.dp)
                                .testTag("camera_shutter_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            astroBurstProgress != null -> StarlightCyan
                                            settings.livePhotoEnabled -> LiveCoral
                                            digitalWideEnabled || settings.macroModeEnabled -> StarlightCyan
                                            selectedPreset.id != "natural" -> selectedPreset.swatchColor
                                            else -> WarmIvory
                                        }
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isCapturing && countdownSeconds == 0) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp, color = ObsidianBg)
                                }
                            }
                        }

                        // Switch Camera Orb
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(GlassOverlay)
                                .border(1.2.dp, HairlineBorder, CircleShape)
                                .clickable {
                                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                        CameraSelector.LENS_FACING_FRONT
                                    } else {
                                        CameraSelector.LENS_FACING_BACK
                                    }
                                    zoomRatio = 1f
                                    digitalWideEnabled = false
                                    wideFrames = emptyList()
                                    wideGhostEdge = null
                                    aeAfLocked = false
                                    focusTap = null
                                }
                                .testTag("camera_switch_lens_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cameraswitch,
                                contentDescription = stringResource(R.string.switch_camera_desc),
                                tint = WarmIvory,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Shutter flash pulse
                if (animatedFlash > 0.01f) {
                    Box(
                        modifier = Modifier.fillMaxSize().alpha(animatedFlash).background(Color.White),
                    )
                }

                // Warm-ivory Retina Screen Flash for front-camera selfies
                if (selfieScreenFlashAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(selfieScreenFlashAlpha)
                            .background(Color(0xFFFFF8EC)),
                    )
                }
            }
        }
    }

    if (showSettingsSheet) {
        CameraSettingsSheet(
            settings = settings,
            onUpdateSettings = onUpdateSettings,
            onDismiss = { showSettingsSheet = false },
        )
    }
}

private fun applyLiveColorFilterToView(previewView: PreviewView, adj: PhotoAdjustments) {
    val isNatural = adj.presetId == "natural" &&
        adj.exposure == 0f && adj.contrast == 0f && adj.warmth == 0f &&
        adj.saturation == 0f && adj.fade == 0f

    val filter = if (isNatural) null else ColorMatrixColorFilter(ImageProcessor.buildColorMatrix(adj))

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val effect = filter?.let { RenderEffect.createColorFilterEffect(it) }
        previewView.setRenderEffect(effect)
        for (i in 0 until previewView.childCount) {
            previewView.getChildAt(i)?.setRenderEffect(effect)
        }
    } else {
        if (filter == null) {
            previewView.setLayerType(View.LAYER_TYPE_NONE, null)
            for (i in 0 until previewView.childCount) {
                previewView.getChildAt(i)?.setLayerType(View.LAYER_TYPE_NONE, null)
            }
        } else {
            val paint = Paint().apply { colorFilter = filter }
            previewView.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
            for (i in 0 until previewView.childCount) {
                previewView.getChildAt(i)?.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
            }
        }
    }
}

@Composable
private fun CameraPermissionFallback(
    onGrantClick: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenAstro: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(GlassOverlay)
                .border(1.dp, FilmAmber.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = FilmAmber, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.camera_permission_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.camera_permission_desc), style = MaterialTheme.typography.bodyLarge.copy(color = MutedPewter), textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onGrantClick,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("grant_camera_permission_button"),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = FilmAmber, contentColor = ObsidianBg),
        ) {
            Text(stringResource(R.string.camera_permission_button), style = MaterialTheme.typography.titleMedium.copy(color = ObsidianBg))
        }
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onOpenStudio,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = CircleShape,
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = FilmAmber, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("الاستوديو", color = WarmIvory)
            }
            OutlinedButton(
                onClick = onOpenAstro,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = CircleShape,
            ) {
                Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = StarlightCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("النجوم", color = WarmIvory)
            }
        }
    }
}

private suspend fun captureBitmapFromCameraX(
    capture: ImageCapture,
    executor: java.util.concurrent.Executor,
    mirror: Boolean,
): Bitmap? = suspendCancellableCoroutine { cont ->
    capture.takePicture(
        executor,
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                try {
                    val bmp = imageProxyToBitmap(image, mirror)
                    cont.resume(bmp)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed converting ImageProxy to Bitmap", e)
                    cont.resume(null)
                } finally {
                    image.close()
                }
            }

            override fun onError(exception: ImageCaptureException) {
                Log.e(TAG, "CameraX capture error", exception)
                cont.resume(null)
            }
        },
    )
}

private suspend fun captureHighResToFile(
    capture: ImageCapture,
    executor: java.util.concurrent.Executor,
    outputFile: File,
    mirror: Boolean,
): File? = suspendCancellableCoroutine { cont ->
    val metadata = ImageCapture.Metadata().apply {
        isReversedHorizontal = mirror
    }
    val options = ImageCapture.OutputFileOptions.Builder(outputFile)
        .setMetadata(metadata)
        .build()

    capture.takePicture(
        options,
        executor,
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                cont.resume(outputFile)
            }

            override fun onError(exception: ImageCaptureException) {
                Log.e(TAG, "High-res file capture error", exception)
                cont.resume(null)
            }
        },
    )
}

@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
private fun queryMaxSensorMpLabel(camera: Camera): String {
    return try {
        val info = Camera2CameraInfo.from(camera.cameraInfo)
        val map = info.getCameraCharacteristic(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?: return ""
        val stdSizes = map.getOutputSizes(ImageFormat.JPEG)?.toList().orEmpty()
        val hiResSizes = map.getHighResolutionOutputSizes(ImageFormat.JPEG)?.toList().orEmpty()
        val maxPixels = (stdSizes + hiResSizes).maxOfOrNull { it.width.toLong() * it.height.toLong() } ?: 0L
        val mp = maxPixels / 1_000_000.0
        if (mp >= 2.0) String.format(Locale.US, "%.0fMP", mp) else ""
    } catch (_: Exception) {
        ""
    }
}

private fun imageProxyToBitmap(image: ImageProxy, mirror: Boolean): Bitmap {
    val raw = image.toBitmap()
    val rotation = image.imageInfo.rotationDegrees.toFloat()
    val matrix = Matrix().apply {
        if (rotation != 0f) postRotate(rotation)
        if (mirror) postScale(-1f, 1f)
    }
    return if (rotation != 0f || mirror) {
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    } else {
        raw
    }
}

@Composable
private fun MacroFocusGuideOverlay(
    torchOn: Boolean,
    onToggleTorch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(bottom = 110.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(164.dp)
                .clip(CircleShape)
                .border(1.2.dp, StarlightCyan.copy(alpha = 0.72f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .border(0.8.dp, FilmAmber.copy(alpha = 0.55f), CircleShape),
            )
            Icon(
                imageVector = Icons.Rounded.CenterFocusStrong,
                contentDescription = null,
                tint = StarlightCyan.copy(alpha = 0.85f),
                modifier = Modifier.size(24.dp),
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(GlassPillSurface)
                    .border(0.6.dp, StarlightCyan.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "قرّب العدسة 3–6 سم للتفاصيل الدقيقة",
                    style = MaterialTheme.typography.labelMedium.copy(color = WarmIvory),
                )
            }
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(if (torchOn) FilmAmber else GlassPillSurface)
                    .border(0.6.dp, HairlineBorder, CircleShape)
                    .clickable(onClick = onToggleTorch)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Highlight,
                    contentDescription = "إضاءة الماكرو",
                    tint = if (torchOn) ObsidianBg else FilmAmber,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (torchOn) "إضاءة" else "كشاف",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (torchOn) ObsidianBg else WarmIvory,
                    ),
                )
            }
        }
    }
}

@Composable
private fun DigitalWideGuideOverlay(
    subMode: WideSubMode,
    capturedCount: Int,
    ghostEdge: ImageBitmap?,
    onStitchNow: () -> Unit,
    onResetFrames: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        if (subMode == WideSubMode.OPTICAL) {
            // Subtle optical wide-angle radial edge corners guide
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 2.dp.toPx()
                val padX = size.width * 0.05f
                val padY = size.height * 0.14f
                val corner = 24.dp.toPx()
                val color = StarlightCyan.copy(alpha = 0.65f)
                // Top-left
                drawLine(color, Offset(padX, padY), Offset(padX + corner, padY), stroke)
                drawLine(color, Offset(padX, padY), Offset(padX, padY + corner), stroke)
                // Top-right
                drawLine(color, Offset(size.width - padX, padY), Offset(size.width - padX - corner, padY), stroke)
                drawLine(color, Offset(size.width - padX, padY), Offset(size.width - padX, padY + corner), stroke)
                // Bottom-left
                drawLine(color, Offset(padX, size.height - padY * 1.9f), Offset(padX + corner, size.height - padY * 1.9f), stroke)
                drawLine(color, Offset(padX, size.height - padY * 1.9f), Offset(padX, size.height - padY * 1.9f - corner), stroke)
                // Bottom-right
                drawLine(color, Offset(size.width - padX, size.height - padY * 1.9f), Offset(size.width - padX - corner, size.height - padY * 1.9f), stroke)
                drawLine(color, Offset(size.width - padX, size.height - padY * 1.9f), Offset(size.width - padX, size.height - padY * 1.9f - corner), stroke)
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 66.dp)
                    .clip(CircleShape)
                    .background(GlassPillSurface)
                    .border(0.6.dp, StarlightCyan.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ZoomOutMap,
                    contentDescription = null,
                    tint = StarlightCyan,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "تأثير عدسة 0.5× ديجيتال فوري",
                    style = MaterialTheme.typography.labelMedium.copy(color = WarmIvory),
                )
            }
        } else {
            // Ghost alignment strip from the physical right edge of the previous shot placed on the physical left side
            if (ghostEdge != null && capturedCount > 0) {
                Image(
                    bitmap = ghostEdge,
                    contentDescription = "محاذاة اللقطة السابقة",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .align(AbsoluteAlignment.CenterLeft)
                        .fillMaxWidth(0.24f)
                        .height(340.dp)
                        .alpha(0.36f)
                        .border(1.dp, StarlightCyan.copy(alpha = 0.7f)),
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 66.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(GlassOverlay)
                        .border(0.8.dp, StarlightCyan.copy(alpha = 0.6f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (capturedCount > 0) {
                        Icon(
                            imageVector = Icons.Rounded.East,
                            contentDescription = "تحرك لليمين",
                            tint = StarlightCyan,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    val prompt = when (capturedCount) {
                        0 -> "اللقطة 1/3: ابدأ من يسار المشهد"
                        1 -> "تحرك لليمين وطابق الحافة (2/3)"
                        else -> "تحرك لليمين للقطة الأخيرة (3/3)"
                    }
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.labelLarge.copy(color = WarmIvory),
                    )
                }

                if (capturedCount > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (capturedCount >= 2) {
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .background(StarlightCyan)
                                    .clickable(onClick = onStitchNow)
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "دمج $capturedCount صور الآن",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = ObsidianBg,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(GlassPillSurface)
                                .border(0.6.dp, HairlineBorder, CircleShape)
                                .clickable(onClick = onResetFrames)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إلغاء",
                                tint = WarmIvory,
                                modifier = Modifier.size(16.dp),
                            )
                            Text("إلغاء", style = MaterialTheme.typography.labelMedium.copy(color = WarmIvory))
                        }
                    }
                }
            }
        }
    }
}

private fun cropBitmapToAspectRatio(src: Bitmap, option: AspectRatioOption): Bitmap {
    if (option == AspectRatioOption.RATIO_4_3) return src
    val isPortrait = src.height >= src.width
    val targetRatio = if (isPortrait) option.ratio else (1f / option.ratio)
    val currentRatio = src.width.toFloat() / src.height.toFloat().coerceAtLeast(1f)
    if (kotlin.math.abs(currentRatio - targetRatio) < 0.03f) return src
    return if (currentRatio > targetRatio) {
        val newW = (src.height * targetRatio).toInt().coerceIn(1, src.width)
        val x = ((src.width - newW) / 2).coerceAtLeast(0)
        Bitmap.createBitmap(src, x, 0, newW, src.height)
    } else {
        val newH = (src.width / targetRatio).toInt().coerceIn(1, src.height)
        val y = ((src.height - newH) / 2).coerceAtLeast(0)
        Bitmap.createBitmap(src, 0, y, src.width, newH)
    }
}
