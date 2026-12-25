package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.engine.rememberHorizonTelemetry
import com.example.model.AstroStackMode
import com.example.ui.components.BeforeAfterImageView
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.FilmAmber
import com.example.ui.theme.GlassOverlay
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LevelEmerald
import com.example.ui.theme.LiveCoral
import com.example.ui.theme.MutedPewter
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PureBlack
import com.example.ui.theme.StarlightCyan
import com.example.ui.theme.StarlightCyanSoft
import com.example.ui.theme.TelemetryMonoStyle
import com.example.ui.theme.WarmIvory
import com.example.viewmodel.AstroUiState

@Composable
fun AstroScreen(
    state: AstroUiState,
    onModeChange: (AstroStackMode) -> Unit,
    onFrameCountChange: (Int) -> Unit,
    onToggleAutoAlign: () -> Unit,
    onSkyBoostChange: (Float) -> Unit,
    onPickPhotosToStack: (List<android.net.Uri>) -> Unit,
    onStartLiveCapture: () -> Unit,
    onCancel: () -> Unit,
    onSaveResult: () -> Unit,
    onEditInStudio: () -> Unit,
) {
    val telemetry = rememberHorizonTelemetry().value
    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 24),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onPickPhotosToStack(uris)
        }
    }

    val samplePainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_astro_sample_1798093597151)
    } else {
        null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Minimal Floating Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.astro_title), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.astro_subtitle), style = MaterialTheme.typography.bodyMedium)
            }
            val stable = telemetry.stabilityPercent >= 82
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (stable) LevelEmerald.copy(alpha = 0.14f) else FilmAmber.copy(alpha = 0.14f))
                    .border(
                        width = 0.6.dp,
                        color = if (stable) LevelEmerald.copy(alpha = 0.5f) else FilmAmber.copy(alpha = 0.5f),
                        shape = CircleShape,
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NightsStay,
                    contentDescription = "ثبات الهاتف",
                    tint = if (stable) LevelEmerald else FilmAmber,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = if (telemetry.isSensorAvailable) "${telemetry.stabilityPercent}%" else "ثابت",
                    style = TelemetryMonoStyle.copy(color = if (stable) LevelEmerald else FilmAmber),
                )
            }
        }

        // Edge-rounded Deep Sky Preview Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(24.dp))
                .background(CarbonSurface),
        ) {
            if (state.resultBitmap != null) {
                BeforeAfterImageView(
                    beforeBitmap = state.referenceFirstFrame,
                    afterBitmap = state.resultBitmap,
                    beforeLabel = "إطار واحد",
                    afterLabel = "مجمّع (${state.totalFrames})",
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                AsyncImage(
                    model = R.drawable.img_astro_sample_1798093597151,
                    contentDescription = "نموذج تصوير النجوم والمجرة",
                    placeholder = samplePainter,
                    error = samplePainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, PureBlack.copy(alpha = 0.85f))
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                ) {
                    Text(
                        text = "محرك تجميع النجوم",
                        style = MaterialTheme.typography.labelMedium.copy(color = StarlightCyan),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "ادمج حتى 24 لقطة ليلية لتقليل التشويش وإبراز درب التبانة.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }

        // Progress Indicator
        AnimatedVisibility(visible = state.isProcessing) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(StarlightCyanSoft)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(state.statusMessage ?: "جاري الدمج...", style = MaterialTheme.typography.titleMedium.copy(color = StarlightCyan))
                    Box(modifier = Modifier.clip(CircleShape).clickable(onClick = onCancel).padding(6.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "إيقاف", tint = WarmIvory, modifier = Modifier.size(18.dp))
                    }
                }
                val progress = if (state.totalFrames > 0) state.currentFrame.toFloat() / state.totalFrames else 0f
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                    color = StarlightCyan,
                    trackColor = GraphiteSurface,
                )
            }
        }

        if (!state.isProcessing && state.statusMessage != null) {
            Text(state.statusMessage, style = MaterialTheme.typography.bodyLarge.copy(color = LevelEmerald))
        }
        if (state.errorMessage != null) {
            Text(state.errorMessage, style = MaterialTheme.typography.bodyLarge.copy(color = LiveCoral))
        }

        // Result Actions
        if (state.resultBitmap != null && !state.isProcessing) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onSaveResult,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("astro_save_result_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = FilmAmber, contentColor = ObsidianBg),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.astro_save_result))
                }
                OutlinedButton(
                    onClick = onEditInStudio,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("astro_edit_studio_button"),
                    shape = CircleShape,
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = StarlightCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.astro_edit_in_studio), color = WarmIvory)
                }
            }
        }

        // Primary Pill Actions
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onStartLiveCapture,
                enabled = !state.isProcessing,
                modifier = Modifier.weight(1f).height(50.dp).testTag("astro_live_capture_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = StarlightCyan, contentColor = ObsidianBg),
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.astro_start_capture), style = MaterialTheme.typography.labelLarge.copy(color = ObsidianBg))
            }
            OutlinedButton(
                onClick = {
                    pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !state.isProcessing,
                modifier = Modifier.weight(1f).height(50.dp).testTag("astro_pick_gallery_button"),
                shape = CircleShape,
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = FilmAmber, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("دمج صور", color = WarmIvory)
            }
        }

        // Segmented Stacking Mode Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(CarbonSurface)
                .padding(4.dp),
        ) {
            AstroStackMode.entries.forEach { mode ->
                val selected = state.mode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(if (selected) StarlightCyan else Color.Transparent)
                        .clickable { onModeChange(mode) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (selected) ObsidianBg else WarmIvory,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
        Text(
            text = state.mode.description,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        // Frame Count Pills
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(4, 8, 16, 24).forEach { count ->
                val selected = state.targetFrameCount == count
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(if (selected) StarlightCyanSoft else CarbonSurface)
                        .border(0.7.dp, if (selected) StarlightCyan else HairlineBorder, CircleShape)
                        .clickable { onFrameCountChange(count) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "$count لقطة",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (selected) StarlightCyan else WarmIvory,
                        ),
                    )
                }
            }
        }

        // Auto-Align & Boost Compact Glass Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(GlassOverlay)
                .border(0.6.dp, HairlineBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, tint = StarlightCyan, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("مواءمة النجوم تلقائياً", style = MaterialTheme.typography.titleMedium)
                    Text("تصحيح الاهتزاز البسيط بين الإطارات", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(
                    checked = state.autoAlign,
                    onCheckedChange = { onToggleAutoAlign() },
                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBg, checkedTrackColor = StarlightCyan),
                )
            }
            if (state.mode == AstroStackMode.DEEP_SKY_BOOST) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("تعزيز المجرة", style = MaterialTheme.typography.labelLarge)
                    Text("${(state.skyBoostStrength * 100).toInt()}%", style = TelemetryMonoStyle.copy(color = StarlightCyan))
                }
                Slider(
                    value = state.skyBoostStrength,
                    onValueChange = onSkyBoostChange,
                    valueRange = 0.15f..1f,
                    colors = SliderDefaults.colors(thumbColor = StarlightCyan, activeTrackColor = StarlightCyan, inactiveTrackColor = GraphiteSurface),
                )
            }
        }
    }
}
