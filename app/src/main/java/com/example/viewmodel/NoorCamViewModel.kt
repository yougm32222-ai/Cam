package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.example.R
import com.example.ai.SmartEditAiService
import com.example.data.CapturedPhotoEntity
import com.example.data.MediaStorage
import com.example.data.NoorCamDatabase
import com.example.data.SavedPresetEntity
import com.example.data.SettingsPreferences
import com.example.engine.AstroStackerEngine
import com.example.engine.HistogramData
import com.example.engine.ImageProcessor
import com.example.model.AppTab
import com.example.model.AstroStackMode
import com.example.model.CameraSettings
import com.example.model.PhotoAdjustments
import com.example.model.VintagePresets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "NoorCamViewModel"

sealed interface AiEditStatus {
    data object Idle : AiEditStatus
    data object Analyzing : AiEditStatus
    data class Applied(val sceneLabel: String, val critique: String) : AiEditStatus
    data class Error(val message: String) : AiEditStatus
}

data class StudioUiState(
    val sourceBitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,
    val sourceLabel: String = "عينة القاهرة الذهبية",
    val adjustments: PhotoAdjustments = PhotoAdjustments(),
    val undoStack: List<PhotoAdjustments> = emptyList(),
    val histogram: HistogramData = HistogramData(),
    val isBakingPreview: Boolean = false,
    val isExporting: Boolean = false,
    val aiStatus: AiEditStatus = AiEditStatus.Idle,
    val preferVintageAi: Boolean = false,
)

data class AstroUiState(
    val mode: AstroStackMode = AstroStackMode.DEEP_SKY_BOOST,
    val targetFrameCount: Int = 8,
    val autoAlign: Boolean = true,
    val skyBoostStrength: Float = 0.6f,
    val isProcessing: Boolean = false,
    val currentFrame: Int = 0,
    val totalFrames: Int = 0,
    val resultBitmap: Bitmap? = null,
    val referenceFirstFrame: Bitmap? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val requestLiveAstroCapture: Boolean = false,
)

class NoorCamViewModel(application: Application) : AndroidViewModel(application) {

    private val database: NoorCamDatabase = Room.databaseBuilder(
        application,
        NoorCamDatabase::class.java,
        "noor_cam_db",
    )
        .fallbackToDestructiveMigration(true)
        .build()

    private val photoDao = database.capturedPhotoDao()
    private val presetDao = database.savedPresetDao()
    private val settingsPrefs = SettingsPreferences(application)
    private val smartEditAi = SmartEditAiService()

    private val _activeTab = MutableStateFlow(AppTab.CAMERA)
    val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

    val cameraSettings: StateFlow<CameraSettings> = settingsPrefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, CameraSettings())

    val capturedPhotos: StateFlow<List<CapturedPhotoEntity>> = photoDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val savedPresets: StateFlow<List<SavedPresetEntity>> = presetDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    private val _astroState = MutableStateFlow(AstroUiState())
    val astroState: StateFlow<AstroUiState> = _astroState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var previewBakeJob: Job? = null
    private var astroJob: Job? = null

    init {
        loadStudioSample(R.drawable.img_vintage_sample_1798093596234, "عينة القاهرة الذهبية")
    }

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun updateSettings(transform: (CameraSettings) -> CameraSettings) {
        val next = transform(cameraSettings.value)
        viewModelScope.launch {
            settingsPrefs.save(next)
        }
    }

    // -------------------------------------------------------------------------
    // Capture & Persistence
    // -------------------------------------------------------------------------

    fun saveCapturedPhoto(
        rawBitmap: Bitmap,
        liveFrames: List<Bitmap> = emptyList(),
        isHdr: Boolean = false,
        labelOverride: String? = null,
        onComplete: ((CapturedPhotoEntity) -> Unit)? = null,
    ) {
        val settings = cameraSettings.value
        val preset = VintagePresets.findById(settings.selectedPresetId)
        val scaledPreset = if (preset.id == "natural") {
            preset.baseAdjustments
        } else {
            preset.baseAdjustments.scaled(settings.filterIntensity)
        }
        val effectiveAdj = scaledPreset.copy(
            dateStamp = settings.dateStampEnabled || scaledPreset.dateStamp,
            signatureFrame = settings.signatureFrameEnabled,
        )

        viewModelScope.launch(Dispatchers.Default) {
            try {
                val maxDim = when {
                    labelOverride?.contains("بانوراما") == true -> 2800
                    settings.hdModeEnabled -> 2560
                    else -> 1600
                }
                val working = MediaStorage.downscaleIfNeeded(rawBitmap, maxDim)
                val base = if (settings.hdModeEnabled || settings.macroModeEnabled || isHdr) {
                    ImageProcessor.applyHdSharpen(working)
                } else {
                    working
                }
                val processed = if (!effectiveAdj.isDefault()) {
                    ImageProcessor.applyAdjustments(base, effectiveAdj, includeHeavyEffects = true)
                } else {
                    base
                }

                val ctx = getApplication<Application>()
                val internalFile = MediaStorage.saveInternalJpeg(ctx, processed, prefix = "NOOR", quality = 93)

                val savedLivePaths = if (settings.livePhotoEnabled && liveFrames.size >= 2 && labelOverride == null) {
                    val sessionId = UUID.randomUUID().toString().take(8)
                    val frameAdj = scaledPreset.copy(dateStamp = false, signatureFrame = false)
                    val applyColorOnly = !frameAdj.isDefault()
                    coroutineScope {
                        liveFrames.mapIndexed { idx, frame ->
                            async(Dispatchers.IO) {
                                val graded = if (applyColorOnly) {
                                    ImageProcessor.applyColorMatrixOnly(frame, frameAdj)
                                } else {
                                    frame
                                }
                                MediaStorage.saveLiveFrame(ctx, sessionId, idx, graded).absolutePath
                            }
                        }.awaitAll()
                    }
                } else {
                    emptyList()
                }

                val photoLabel = when {
                    !labelOverride.isNullOrBlank() -> labelOverride
                    settings.macroModeEnabled && preset.id == "natural" -> "ماكرو"
                    else -> preset.nameAr
                }

                val entity = CapturedPhotoEntity(
                    filePath = internalFile.absolutePath,
                    presetId = settings.selectedPresetId,
                    isLivePhoto = savedLivePaths.size >= 2,
                    liveFramePathsCsv = savedLivePaths.joinToString("|"),
                    isHd = settings.hdModeEnabled,
                    isHdr = isHdr,
                    isMacro = settings.macroModeEnabled,
                    label = photoLabel,
                )
                val insertedId = photoDao.insert(entity)
                val savedEntity = entity.copy(id = insertedId)
                _toastMessage.value = when {
                    savedEntity.isLivePhoto -> "تم حفظ لايف فوتو (${savedLivePaths.size} لقطة)"
                    !labelOverride.isNullOrBlank() -> "تم حفظ $labelOverride في المعرض"
                    isHdr -> "تم حفظ صورة HDR مدمجة"
                    settings.macroModeEnabled -> "تم حفظ لقطة ماكرو دقيقة"
                    settings.hdModeEnabled -> "تم حفظ الصورة بدقة HD"
                    else -> "تم حفظ الصورة في المعرض"
                }
                onComplete?.invoke(savedEntity)

                // Export to system Gallery asynchronously so UI and in-app gallery never wait
                launch(Dispatchers.IO) {
                    MediaStorage.exportToDeviceGallery(ctx, processed, prefix = "NoorCam")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed saving captured photo", e)
                _toastMessage.value = "حدث خطأ أثناء حفظ الصورة: ${e.localizedMessage ?: "غير معروف"}"
            }
        }
    }

    /**
     * Saves a true full-sensor High-Resolution JPEG directly to the gallery with zero downscaling
     * and zero recompression loss when no filter/frame is applied. When a Vintage preset, date stamp,
     * or signature frame is enabled, grades safely up to 4096px (~16MP) to prevent OOM.
     */
    fun saveHighResFile(
        rawFile: java.io.File,
        onComplete: ((CapturedPhotoEntity) -> Unit)? = null,
    ) {
        val settings = cameraSettings.value
        val preset = VintagePresets.findById(settings.selectedPresetId)
        val scaledPreset = if (preset.id == "natural") {
            preset.baseAdjustments
        } else {
            preset.baseAdjustments.scaled(settings.filterIntensity)
        }
        val effectiveAdj = scaledPreset.copy(
            dateStamp = settings.dateStampEnabled || scaledPreset.dateStamp,
            signatureFrame = settings.signatureFrameEnabled,
        )

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val ctx = getApplication<Application>()
                val finalFile: java.io.File
                val labelText: String

                if (effectiveAdj.isDefault()) {
                    // Pure stock-camera style full-resolution JPEG (zero decode overhead, zero OOM!)
                    finalFile = rawFile
                    val (w, h) = MediaStorage.readImageDimensions(finalFile.absolutePath)
                    val mp = if (w > 0 && h > 0) (w.toLong() * h.toLong()) / 1_000_000.0 else 0.0
                    val mpText = if (mp >= 1.0) String.format(java.util.Locale.US, "%.0fMP", mp) else "HI-RES"
                    labelText = "دقة عالية $mpText"
                    _toastMessage.value = if (w > 0 && h > 0) {
                        "تم حفظ دقة عالية ($mpText · ${w}×${h})"
                    } else {
                        "تم حفظ الصورة بأعلى دقة"
                    }
                } else {
                    val decoded = MediaStorage.loadBitmapFromFile(rawFile.absolutePath, maxDimension = 4096)
                    if (decoded == null) {
                        finalFile = rawFile
                        labelText = "دقة عالية"
                        _toastMessage.value = "تم حفظ الصورة بأعلى دقة"
                    } else {
                        val graded = ImageProcessor.applyAdjustments(
                            source = decoded,
                            adj = effectiveAdj,
                            includeHeavyEffects = true,
                        )
                        finalFile = MediaStorage.saveInternalJpeg(ctx, graded, prefix = "HIRES", quality = 97)
                        if (finalFile.absolutePath != rawFile.absolutePath) {
                            rawFile.delete()
                        }
                        val mp = (graded.width.toLong() * graded.height.toLong()) / 1_000_000.0
                        val mpText = if (mp >= 1.0) String.format(java.util.Locale.US, "%.0fMP", mp) else "HI-RES"
                        labelText = "${preset.nameAr} · $mpText"
                        _toastMessage.value = "تم حفظ $labelText (${graded.width}×${graded.height})"
                    }
                }

                val entity = CapturedPhotoEntity(
                    filePath = finalFile.absolutePath,
                    presetId = settings.selectedPresetId,
                    isHd = true,
                    label = labelText,
                )
                val insertedId = photoDao.insert(entity)
                val savedEntity = entity.copy(id = insertedId)
                onComplete?.invoke(savedEntity)

                // Copy lossless JPEG straight to DCIM/NoorCam asynchronously
                launch(Dispatchers.IO) {
                    MediaStorage.exportFileToDeviceGallery(ctx, finalFile, prefix = "NoorHiRes")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed saving high-res photo", e)
                _toastMessage.value = "حدث خطأ أثناء حفظ الصورة عالية الدقة"
            }
        }
    }

    fun deletePhoto(entity: CapturedPhotoEntity) {
        viewModelScope.launch {
            MediaStorage.deletePhotoFiles(entity)
            photoDao.delete(entity)
            _toastMessage.value = "تم حذف الصورة"
        }
    }

    fun deletePreset(entity: SavedPresetEntity) {
        viewModelScope.launch {
            presetDao.delete(entity)
            _toastMessage.value = "تم حذف الوصفة"
        }
    }

    // -------------------------------------------------------------------------
    // Studio Editor & AI Smart Edit (Firebase AI Logic)
    // -------------------------------------------------------------------------

    fun loadStudioSample(drawableResId: Int, label: String) {
        viewModelScope.launch {
            val bmp = MediaStorage.loadBitmapFromDrawable(getApplication(), drawableResId, 1440)
            if (bmp != null) {
                setStudioSource(bmp, label)
            }
        }
    }

    fun loadStudioFromUri(uri: Uri) {
        viewModelScope.launch {
            val bmp = MediaStorage.loadBitmapFromUri(getApplication(), uri, 1600)
            if (bmp != null) {
                setStudioSource(bmp, "صورة من المعرض")
                _activeTab.value = AppTab.STUDIO
            } else {
                _toastMessage.value = "تعذر قراءة الصورة المختارة"
            }
        }
    }

    fun loadStudioFromEntity(entity: CapturedPhotoEntity) {
        viewModelScope.launch {
            val bmp = MediaStorage.loadBitmapFromFile(entity.filePath, 1600)
            if (bmp != null) {
                setStudioSource(bmp, entity.label.ifBlank { "صورة ملتقطة" })
                _activeTab.value = AppTab.STUDIO
            } else {
                _toastMessage.value = "ملف الصورة غير موجود"
            }
        }
    }

    fun setStudioSource(bitmap: Bitmap, label: String, initialAdj: PhotoAdjustments = PhotoAdjustments()) {
        _studioState.value = StudioUiState(
            sourceBitmap = bitmap,
            previewBitmap = bitmap,
            sourceLabel = label,
            adjustments = initialAdj,
            aiStatus = AiEditStatus.Idle,
        )
        schedulePreviewBake(bitmap, initialAdj, immediate = true)
    }

    fun updateStudioAdjustments(pushUndo: Boolean = true, transform: (PhotoAdjustments) -> PhotoAdjustments) {
        val current = _studioState.value
        val src = current.sourceBitmap ?: return
        val next = transform(current.adjustments)
        val newUndo = if (pushUndo) (current.undoStack + current.adjustments).takeLast(20) else current.undoStack
        _studioState.update {
            it.copy(
                adjustments = next,
                undoStack = newUndo,
            )
        }
        schedulePreviewBake(src, next, immediate = false)
    }

    fun applyVintagePresetInStudio(presetId: String) {
        val preset = VintagePresets.findById(presetId)
        val currentDateStamp = _studioState.value.adjustments.dateStamp
        updateStudioAdjustments {
            preset.baseAdjustments.copy(dateStamp = preset.baseAdjustments.dateStamp || currentDateStamp)
        }
    }

    fun applySavedPresetInStudio(entity: SavedPresetEntity) {
        val adj = entity.toAdjustments()
        val src = _studioState.value.sourceBitmap
        if (src != null) {
            updateStudioAdjustments { adj }
            _activeTab.value = AppTab.STUDIO
            _toastMessage.value = "تم تطبيق وصفة «${entity.name}»"
        } else {
            _toastMessage.value = "افتح صورة في الاستوديو أولاً"
        }
    }

    fun undoStudioEdit() {
        val current = _studioState.value
        val src = current.sourceBitmap ?: return
        val last = current.undoStack.lastOrNull() ?: return
        _studioState.update {
            it.copy(
                adjustments = last,
                undoStack = it.undoStack.dropLast(1),
            )
        }
        schedulePreviewBake(src, last, immediate = true)
    }

    fun resetStudioEdits() {
        val src = _studioState.value.sourceBitmap ?: return
        val blank = PhotoAdjustments()
        _studioState.update {
            it.copy(
                undoStack = (it.undoStack + it.adjustments).takeLast(20),
                adjustments = blank,
                aiStatus = AiEditStatus.Idle,
            )
        }
        schedulePreviewBake(src, blank, immediate = true)
    }

    fun togglePreferVintageAi() {
        _studioState.update { it.copy(preferVintageAi = !it.preferVintageAi) }
    }

    fun runSmartAiEdit() {
        val current = _studioState.value
        val src = current.sourceBitmap ?: return
        if (current.aiStatus is AiEditStatus.Analyzing) return

        viewModelScope.launch {
            _studioState.update { it.copy(aiStatus = AiEditStatus.Analyzing) }
            try {
                val result = smartEditAi.analyzeAndOptimize(
                    bitmap = src,
                    keepDateStamp = current.adjustments.dateStamp,
                    preferVintageMood = current.preferVintageAi,
                )
                _studioState.update {
                    it.copy(
                        undoStack = (it.undoStack + it.adjustments).takeLast(20),
                        adjustments = result.adjustments,
                        aiStatus = AiEditStatus.Applied(result.sceneLabel, result.critique),
                    )
                }
                schedulePreviewBake(src, result.adjustments, immediate = true)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Smart AI edit timed out", e)
                _studioState.update {
                    it.copy(aiStatus = AiEditStatus.Error("انتهت مهلة التحليل الذكي. تأكد من الإنترنت وحاول مجدداً."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart AI edit failed", e)
                _studioState.update {
                    it.copy(
                        aiStatus = AiEditStatus.Error(
                            e.localizedMessage ?: "تعذر تشغيل التعديل الذكي حالياً.",
                        )
                    )
                }
            }
        }
    }

    fun saveCustomPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val current = _studioState.value
        val adj = current.adjustments
        val note = (current.aiStatus as? AiEditStatus.Applied)?.sceneLabel.orEmpty()
        viewModelScope.launch {
            presetDao.insert(
                SavedPresetEntity(
                    name = trimmed,
                    basePresetId = adj.presetId,
                    exposure = adj.exposure,
                    contrast = adj.contrast,
                    highlights = adj.highlights,
                    shadows = adj.shadows,
                    warmth = adj.warmth,
                    tint = adj.tint,
                    saturation = adj.saturation,
                    vibrance = adj.vibrance,
                    clarity = adj.clarity,
                    fade = adj.fade,
                    vignette = adj.vignette,
                    grain = adj.grain,
                    lightLeak = adj.lightLeak,
                    dateStamp = adj.dateStamp,
                    aiSceneNote = note,
                )
            )
            _toastMessage.value = "تم حفظ الوصفة «$trimmed»"
        }
    }

    fun exportStudioPhoto() {
        val current = _studioState.value
        val src = current.sourceBitmap ?: return
        if (current.isExporting) return

        viewModelScope.launch {
            _studioState.update { it.copy(isExporting = true) }
            try {
                val rendered = ImageProcessor.applyAdjustments(
                    source = src,
                    adj = current.adjustments,
                    includeHeavyEffects = true,
                )
                val ctx = getApplication<Application>()
                val file = MediaStorage.saveInternalJpeg(ctx, rendered, prefix = "EDIT")
                val exportRes = MediaStorage.exportToDeviceGallery(ctx, rendered, prefix = "NoorEdit")
                photoDao.insert(
                    CapturedPhotoEntity(
                        filePath = file.absolutePath,
                        presetId = current.adjustments.presetId,
                        isHd = true,
                        label = (current.aiStatus as? AiEditStatus.Applied)?.sceneLabel
                            ?: VintagePresets.findById(current.adjustments.presetId).nameAr,
                    )
                )
                _toastMessage.value = if (exportRes.isSuccess) {
                    "تم حفظ الصورة المعدّلة في المعرض"
                } else {
                    "تم الحفظ داخل التطبيق"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Export failed", e)
                _toastMessage.value = "فشل حفظ الصورة المعدّلة"
            } finally {
                _studioState.update { it.copy(isExporting = false) }
            }
        }
    }

    private fun schedulePreviewBake(source: Bitmap, adj: PhotoAdjustments, immediate: Boolean) {
        previewBakeJob?.cancel()
        previewBakeJob = viewModelScope.launch {
            if (!immediate) {
                kotlinx.coroutines.delay(90)
            }
            _studioState.update { it.copy(isBakingPreview = true) }
            try {
                val previewSource = MediaStorage.downscaleIfNeeded(source, 960)
                val baked = ImageProcessor.applyAdjustments(
                    source = previewSource,
                    adj = adj,
                    includeHeavyEffects = true,
                )
                val hist = ImageProcessor.computeHistogram(baked)
                _studioState.update {
                    it.copy(
                        previewBitmap = baked,
                        histogram = hist,
                        isBakingPreview = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Preview bake failed", e)
                _studioState.update { it.copy(isBakingPreview = false) }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Astrophotography Multi-Frame Star Stacking
    // -------------------------------------------------------------------------

    fun setAstroMode(mode: AstroStackMode) {
        _astroState.update { it.copy(mode = mode) }
    }

    fun setAstroFrameCount(count: Int) {
        _astroState.update { it.copy(targetFrameCount = count.coerceIn(2, 24)) }
    }

    fun toggleAstroAutoAlign() {
        _astroState.update { it.copy(autoAlign = !it.autoAlign) }
    }

    fun setAstroSkyBoost(value: Float) {
        _astroState.update { it.copy(skyBoostStrength = value.coerceIn(0.1f, 1f)) }
    }

    fun triggerLiveAstroCapture() {
        _astroState.update { it.copy(requestLiveAstroCapture = true, errorMessage = null) }
        _activeTab.value = AppTab.CAMERA
    }

    fun consumeLiveAstroCaptureRequest() {
        _astroState.update { it.copy(requestLiveAstroCapture = false) }
    }

    fun stackAstroFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        astroJob?.cancel()
        astroJob = viewModelScope.launch {
            _astroState.update {
                it.copy(
                    isProcessing = true,
                    currentFrame = 0,
                    totalFrames = uris.size,
                    errorMessage = null,
                    statusMessage = "جاري تحميل ${uris.size} صور للتجميع...",
                )
            }
            try {
                val ctx = getApplication<Application>()
                val loaded = uris.mapNotNull { MediaStorage.loadBitmapFromUri(ctx, it, 1280) }
                if (loaded.size < 2) {
                    _astroState.update {
                        it.copy(
                            isProcessing = false,
                            errorMessage = "اختر صورتين على الأقل لتجميع النجوم.",
                        )
                    }
                    return@launch
                }
                stackAstroBitmapsInternal(loaded)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Astro URI stacking failed", e)
                _astroState.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = e.localizedMessage ?: "فشل تجميع صور النجوم.",
                    )
                }
            }
        }
    }

    fun stackAstroBitmaps(frames: List<Bitmap>) {
        if (frames.isEmpty()) return
        _activeTab.value = AppTab.ASTRO
        astroJob?.cancel()
        astroJob = viewModelScope.launch {
            _astroState.update {
                it.copy(
                    isProcessing = true,
                    currentFrame = 0,
                    totalFrames = frames.size,
                    errorMessage = null,
                    statusMessage = "جاري تجميع ${frames.size} لقطات نجوم...",
                )
            }
            try {
                stackAstroBitmapsInternal(frames)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Astro live stacking failed", e)
                _astroState.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = e.localizedMessage ?: "فشل تجميع لقطات النجوم.",
                    )
                }
            }
        }
    }

    private suspend fun stackAstroBitmapsInternal(frames: List<Bitmap>) {
        val cfg = _astroState.value
        _astroState.update { it.copy(referenceFirstFrame = frames.first(), totalFrames = frames.size) }

        val finalBitmap = AstroStackerEngine.stackFrames(
            frames = frames,
            mode = cfg.mode,
            autoAlign = cfg.autoAlign,
            skyBoostStrength = cfg.skyBoostStrength,
        ) { progress ->
            _astroState.update {
                it.copy(
                    currentFrame = progress.currentFrame,
                    totalFrames = progress.totalFrames,
                    resultBitmap = progress.previewBitmap ?: it.resultBitmap,
                    statusMessage = "جاري دمج الإطار ${progress.currentFrame} من ${progress.totalFrames}...",
                )
            }
        }

        _astroState.update {
            it.copy(
                isProcessing = false,
                resultBitmap = finalBitmap,
                statusMessage = "اكتمل تجميع ${frames.size} لقطات بنجاح (${cfg.mode.label})",
            )
        }
    }

    fun cancelAstroProcessing() {
        astroJob?.cancel()
        _astroState.update { it.copy(isProcessing = false, statusMessage = "تم إيقاف التجميع") }
    }

    fun saveAstroResult() {
        val state = _astroState.value
        val result = state.resultBitmap ?: return
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val internal = MediaStorage.saveInternalJpeg(ctx, result, prefix = "ASTRO")
            MediaStorage.exportToDeviceGallery(ctx, result, prefix = "NoorAstro")
            photoDao.insert(
                CapturedPhotoEntity(
                    filePath = internal.absolutePath,
                    presetId = "cinestill800",
                    isAstro = true,
                    astroFrames = state.totalFrames,
                    astroModeLabel = state.mode.label,
                    isHd = true,
                    label = "نجوم (${state.totalFrames} لقطات)",
                )
            )
            _toastMessage.value = "تم حفظ صورة النجوم المجمّعة في المعرض"
        }
    }

    fun sendAstroResultToStudio() {
        val state = _astroState.value
        val result = state.resultBitmap ?: return
        setStudioSource(result, "نجوم (${state.totalFrames} لقطات)")
        _activeTab.value = AppTab.STUDIO
    }
}
