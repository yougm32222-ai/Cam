package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.model.AppTab
import com.example.ui.screens.AstroScreen
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.FilmAmber
import com.example.ui.theme.GlassOverlay
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedPewter
import com.example.ui.theme.NoorCamTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PureBlack
import com.example.ui.theme.StarlightCyan
import com.example.ui.theme.WarmIvory
import com.example.viewmodel.NoorCamViewModel

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class MainActivity : ComponentActivity() {

    private val _volumeShutterEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val volumeShutterEvents: SharedFlow<Unit> = _volumeShutterEvents.asSharedFlow()
    private var interceptVolumeKeys: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI / ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            NoorCamTheme {
                NoorCamApp(
                    volumeShutterEvents = volumeShutterEvents,
                    onInterceptVolumeKeysChange = { enabled -> interceptVolumeKeys = enabled },
                )
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (interceptVolumeKeys &&
            (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                _volumeShutterEvents.tryEmit(Unit)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
private fun NoorCamApp(
    volumeShutterEvents: SharedFlow<Unit>,
    onInterceptVolumeKeysChange: (Boolean) -> Unit,
    viewModel: NoorCamViewModel = viewModel(),
) {
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val settings by viewModel.cameraSettings.collectAsStateWithLifecycle()
    val photos by viewModel.capturedPhotos.collectAsStateWithLifecycle()
    val savedPresets by viewModel.savedPresets.collectAsStateWithLifecycle()
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val astroState by viewModel.astroState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    val shouldInterceptVolume = activeTab == AppTab.CAMERA && settings.volumeButtonShutterEnabled
    LaunchedEffect(shouldInterceptVolume) {
        onInterceptVolumeKeysChange(shouldInterceptVolume)
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    BackHandler(enabled = activeTab != AppTab.CAMERA) {
        viewModel.selectTab(AppTab.CAMERA)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = PureBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            FloatingCapsuleNavBar(
                activeTab = activeTab,
                onSelectTab = viewModel::selectTab,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (activeTab) {
                AppTab.CAMERA -> CameraScreen(
                    settings = settings,
                    latestPhoto = photos.firstOrNull(),
                    astroCaptureRequested = astroState.requestLiveAstroCapture,
                    astroFrameCount = astroState.targetFrameCount,
                    volumeShutterEvents = volumeShutterEvents,
                    onConsumeAstroRequest = viewModel::consumeLiveAstroCaptureRequest,
                    onUpdateSettings = viewModel::updateSettings,
                    onPhotoCaptured = { bmp, liveFrames, isHdr, labelOverride ->
                        viewModel.saveCapturedPhoto(bmp, liveFrames, isHdr, labelOverride)
                    },
                    onHighResCaptured = { file ->
                        viewModel.saveHighResFile(file)
                    },
                    onAstroFramesCaptured = viewModel::stackAstroBitmaps,
                    onOpenGallery = { viewModel.selectTab(AppTab.GALLERY) },
                    onOpenStudio = { viewModel.selectTab(AppTab.STUDIO) },
                    onOpenAstroTab = { viewModel.selectTab(AppTab.ASTRO) },
                )

                AppTab.ASTRO -> AstroScreen(
                    state = astroState,
                    onModeChange = viewModel::setAstroMode,
                    onFrameCountChange = viewModel::setAstroFrameCount,
                    onToggleAutoAlign = viewModel::toggleAstroAutoAlign,
                    onSkyBoostChange = viewModel::setAstroSkyBoost,
                    onPickPhotosToStack = viewModel::stackAstroFromUris,
                    onStartLiveCapture = viewModel::triggerLiveAstroCapture,
                    onCancel = viewModel::cancelAstroProcessing,
                    onSaveResult = viewModel::saveAstroResult,
                    onEditInStudio = viewModel::sendAstroResultToStudio,
                )

                AppTab.STUDIO -> StudioScreen(
                    state = studioState,
                    onPickPhoto = viewModel::loadStudioFromUri,
                    onLoadSample = viewModel::loadStudioSample,
                    onApplyPreset = viewModel::applyVintagePresetInStudio,
                    onUpdateAdjustments = viewModel::updateStudioAdjustments,
                    onUndo = viewModel::undoStudioEdit,
                    onReset = viewModel::resetStudioEdits,
                    onRunSmartAi = viewModel::runSmartAiEdit,
                    onToggleVintageAi = viewModel::togglePreferVintageAi,
                    onSaveCustomPreset = viewModel::saveCustomPreset,
                    onExport = viewModel::exportStudioPhoto,
                )

                AppTab.GALLERY -> GalleryScreen(
                    photos = photos,
                    presets = savedPresets,
                    onEditPhoto = viewModel::loadStudioFromEntity,
                    onDeletePhoto = viewModel::deletePhoto,
                    onApplyPreset = viewModel::applySavedPresetInStudio,
                    onDeletePreset = viewModel::deletePreset,
                    onOpenCamera = { viewModel.selectTab(AppTab.CAMERA) },
                )
            }
        }
    }
}

@Composable
private fun FloatingCapsuleNavBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(PureBlack)
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(27.dp))
                .background(GlassOverlay)
                .border(0.7.dp, HairlineBorder, RoundedCornerShape(27.dp))
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val accent = if (tab == AppTab.ASTRO) StarlightCyan else FilmAmber
                val icon = when (tab) {
                    AppTab.CAMERA -> if (selected) Icons.Rounded.CameraAlt else Icons.Outlined.CameraAlt
                    AppTab.ASTRO -> if (selected) Icons.Rounded.NightsStay else Icons.Outlined.NightsStay
                    AppTab.STUDIO -> if (selected) Icons.Rounded.AutoFixHigh else Icons.Outlined.AutoFixHigh
                    AppTab.GALLERY -> if (selected) Icons.Rounded.PhotoLibrary else Icons.Outlined.PhotoLibrary
                }
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(if (selected) accent else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = if (selected) 16.dp else 14.dp)
                        .testTag("nav_tab_${tab.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (selected) ObsidianBg else MutedPewter,
                        modifier = Modifier.size(20.dp),
                    )
                    if (selected) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge.copy(color = ObsidianBg),
                        )
                    }
                }
            }
        }
    }
}
