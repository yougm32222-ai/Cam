package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.PhotoAdjustments
import com.example.model.VintagePresets
import com.example.ui.components.BeforeAfterImageView
import com.example.ui.components.LightroomHistogram
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.FilmAmber
import com.example.ui.theme.FilmAmberSoft
import com.example.ui.theme.GlassPillSurface
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LiveCoral
import com.example.ui.theme.MutedPewter
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PureBlack
import com.example.ui.theme.StarlightCyan
import com.example.ui.theme.StarlightCyanSoft
import com.example.ui.theme.TelemetryMonoStyle
import com.example.ui.theme.WarmIvory
import com.example.viewmodel.AiEditStatus
import com.example.viewmodel.StudioUiState
import java.util.Locale

private enum class StudioPanelTab(val label: String, val icon: ImageVector) {
    PRESETS("فنتج", Icons.Rounded.FilterVintage),
    LIGHT("الإضاءة", Icons.Rounded.WbSunny),
    COLOR("الألوان", Icons.Rounded.Palette),
    DETAIL("التفاصيل", Icons.Rounded.Tune),
    FILM("الفيلم", Icons.Rounded.Grain),
}

@Composable
fun StudioScreen(
    state: StudioUiState,
    onPickPhoto: (Uri) -> Unit,
    onLoadSample: (Int, String) -> Unit,
    onApplyPreset: (String) -> Unit,
    onUpdateAdjustments: (Boolean, (PhotoAdjustments) -> PhotoAdjustments) -> Unit,
    onUndo: () -> Unit,
    onReset: () -> Unit,
    onRunSmartAi: () -> Unit,
    onToggleVintageAi: () -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onExport: () -> Unit,
) {
    var activePanel by remember { mutableStateOf(StudioPanelTab.PRESETS) }
    var showCompareSlider by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onPickPhoto(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding(),
    ) {
        // Minimal Sleek Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.testTag("studio_pick_photo_button"),
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = stringResource(R.string.studio_pick_photo), tint = WarmIvory, modifier = Modifier.size(21.dp))
            }
            Text(
                text = state.sourceLabel,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onUndo,
                enabled = state.undoStack.isNotEmpty(),
                modifier = Modifier.testTag("studio_undo_button"),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "تراجع",
                    tint = if (state.undoStack.isNotEmpty()) WarmIvory else MutedPewter.copy(alpha = 0.35f),
                    modifier = Modifier.size(21.dp),
                )
            }
            IconButton(
                onClick = { showCompareSlider = !showCompareSlider },
                modifier = Modifier.testTag("studio_compare_button"),
            ) {
                Icon(
                    Icons.Rounded.Compare,
                    contentDescription = "مقارنة قبل وبعد",
                    tint = if (showCompareSlider) FilmAmber else WarmIvory,
                    modifier = Modifier.size(21.dp),
                )
            }
            IconButton(
                onClick = { showSavePresetDialog = true },
                modifier = Modifier.testTag("studio_save_preset_button"),
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = stringResource(R.string.studio_save_preset), tint = WarmIvory, modifier = Modifier.size(21.dp))
            }
            IconButton(
                onClick = onExport,
                enabled = !state.isExporting && state.sourceBitmap != null,
                modifier = Modifier.testTag("studio_export_button"),
            ) {
                if (state.isExporting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = FilmAmber)
                } else {
                    Icon(Icons.Rounded.Download, contentDescription = stringResource(R.string.studio_save), tint = FilmAmber, modifier = Modifier.size(22.dp))
                }
            }
        }

        // Full-Bleed Canvas with Floating Histogram & Sample Switcher
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(PureBlack),
        ) {
            val preview = state.previewBitmap ?: state.sourceBitmap
            if (preview != null) {
                BeforeAfterImageView(
                    beforeBitmap = if (showCompareSlider) state.sourceBitmap else null,
                    afterBitmap = preview,
                    beforeLabel = stringResource(R.string.studio_before),
                    afterLabel = stringResource(R.string.studio_after),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = FilmAmber,
                )
            }

            LightroomHistogram(
                data = state.histogram,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(width = 108.dp, height = 42.dp),
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SampleChip("القاهرة") { onLoadSample(R.drawable.img_vintage_sample_1798093596234, "عينة القاهرة الذهبية") }
                SampleChip("النجوم") { onLoadSample(R.drawable.img_astro_sample_1798093597151, "عينة سماء الصحراء") }
            }

            if (state.isBakingPreview) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).size(16.dp),
                    strokeWidth = 2.dp,
                    color = FilmAmber,
                )
            }
        }

        // AI Action Pill Row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PureBlack)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onRunSmartAi,
                    enabled = state.aiStatus !is AiEditStatus.Analyzing && state.sourceBitmap != null,
                    modifier = Modifier.weight(1f).height(46.dp).testTag("studio_smart_ai_button"),
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = ObsidianBg),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(StarlightCyan, FilmAmber))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (state.aiStatus is AiEditStatus.Analyzing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianBg)
                                Text("جاري التحليل...", style = MaterialTheme.typography.labelLarge.copy(color = ObsidianBg))
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ObsidianBg, modifier = Modifier.size(17.dp))
                                Text(stringResource(R.string.studio_smart_ai), style = MaterialTheme.typography.labelLarge.copy(color = ObsidianBg))
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .height(46.dp)
                        .clip(CircleShape)
                        .background(if (state.preferVintageAi) FilmAmberSoft else CarbonSurface)
                        .border(0.7.dp, if (state.preferVintageAi) FilmAmber else HairlineBorder, CircleShape)
                        .clickable(onClick = onToggleVintageAi)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (state.preferVintageAi) "فنتج AI" else "طبيعي AI",
                        style = MaterialTheme.typography.labelMedium.copy(color = if (state.preferVintageAi) FilmAmber else WarmIvory),
                    )
                }

                IconButton(onClick = onReset, modifier = Modifier.testTag("studio_reset_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.studio_reset), tint = MutedPewter)
                }
            }

            AnimatedVisibility(visible = state.aiStatus is AiEditStatus.Applied) {
                val applied = state.aiStatus as? AiEditStatus.Applied
                if (applied != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(StarlightCyanSoft)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = StarlightCyan, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(applied.sceneLabel, style = MaterialTheme.typography.labelLarge.copy(color = StarlightCyan))
                            Text(applied.critique, style = MaterialTheme.typography.bodyMedium.copy(color = WarmIvory.copy(alpha = 0.85f)))
                        }
                    }
                }
            }

            AnimatedVisibility(visible = state.aiStatus is AiEditStatus.Error) {
                val err = state.aiStatus as? AiEditStatus.Error
                if (err != null) {
                    Text(err.message, style = MaterialTheme.typography.bodyMedium.copy(color = LiveCoral))
                }
            }
        }

        // Sleek Controls Tray
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .background(PureBlack)
                .padding(horizontal = 14.dp, vertical = 4.dp),
        ) {
            val adj = state.adjustments
            when (activePanel) {
                StudioPanelTab.PRESETS -> {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VintagePresets.all.forEach { preset ->
                            val selected = adj.presetId == preset.id
                            Column(
                                modifier = Modifier.clickable { onApplyPreset(preset.id) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(preset.swatchColor)
                                        .border(
                                            width = if (selected) 2.6.dp else 1.dp,
                                            color = if (selected) WarmIvory else Color.White.copy(alpha = 0.2f),
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(preset.code, style = MaterialTheme.typography.labelSmall.copy(color = ObsidianBg, fontSize = 10.sp))
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = preset.nameAr,
                                    style = MaterialTheme.typography.labelMedium.copy(color = if (selected) FilmAmber else WarmIvory),
                                )
                            }
                        }
                    }
                }
                StudioPanelTab.LIGHT -> {
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AdjustmentSliderRow("التعريض (Exposure)", adj.exposure, -1f..1f) { v -> onUpdateAdjustments(false) { it.copy(exposure = v) } }
                        AdjustmentSliderRow("التباين (Contrast)", adj.contrast, -1f..1f) { v -> onUpdateAdjustments(false) { it.copy(contrast = v) } }
                        AdjustmentSliderRow("الإضاءات العالية", adj.highlights, -1f..1f) { v -> onUpdateAdjustments(false) { it.copy(highlights = v) } }
                        AdjustmentSliderRow("الظلال (Shadows)", adj.shadows, -1f..1f) { v -> onUpdateAdjustments(false) { it.copy(shadows = v) } }
                    }
                }
                StudioPanelTab.COLOR -> {
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AdjustmentSliderRow("الدفء (Temp)", adj.warmth, -1f..1f) { v -> onUpdateAdjustments(false) { it.copy(warmth = v) } }
                        AdjustmentSliderRow("الصبغة (Tint)", adj.tint, -1f..1f) { v -> onUpdateAdjustments(false) { it.copy(tint = v) } }
                        AdjustmentSliderRow("التشبع (Saturation)", adj.saturation, -1f..1f) { v -> onUpdateAdjustments(false) { it.copy(saturation = v) } }
                        AdjustmentSliderRow("الحيوية (Vibrance)", adj.vibrance, -1f..1f) { v -> onUpdateAdjustments(false) { it.copy(vibrance = v) } }
                    }
                }
                StudioPanelTab.DETAIL -> {
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AdjustmentSliderRow("الوضوح (Clarity)", adj.clarity, 0f..1f) { v -> onUpdateAdjustments(false) { it.copy(clarity = v) } }
                        AdjustmentSliderRow("بهتان فنتج (Fade)", adj.fade, 0f..1f) { v -> onUpdateAdjustments(false) { it.copy(fade = v) } }
                        AdjustmentSliderRow("تظليل الأطراف (Vignette)", adj.vignette, 0f..1f) { v -> onUpdateAdjustments(false) { it.copy(vignette = v) } }
                    }
                }
                StudioPanelTab.FILM -> {
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AdjustmentSliderRow("حبيبات الفيلم (Grain)", adj.grain, 0f..1f) { v -> onUpdateAdjustments(false) { it.copy(grain = v) } }
                        AdjustmentSliderRow("تسرب الضوء (Light Leak)", adj.lightLeak, 0f..1f) { v -> onUpdateAdjustments(false) { it.copy(lightLeak = v) } }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("ختم التاريخ ('26)", style = MaterialTheme.typography.labelLarge)
                            Switch(
                                checked = adj.dateStamp,
                                onCheckedChange = { checked -> onUpdateAdjustments(true) { it.copy(dateStamp = checked) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBg, checkedTrackColor = FilmAmber),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("إطار هونر X6c الاحترافي", style = MaterialTheme.typography.labelLarge)
                            Switch(
                                checked = adj.signatureFrame,
                                onCheckedChange = { checked -> onUpdateAdjustments(true) { it.copy(signatureFrame = checked) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBg, checkedTrackColor = FilmAmber),
                            )
                        }
                    }
                }
            }
        }

        // Studio Category Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PureBlack)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            StudioPanelTab.entries.forEach { tab ->
                val selected = activePanel == tab
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) FilmAmberSoft else Color.Transparent)
                        .clickable { activePanel = tab }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(tab.icon, contentDescription = tab.label, tint = if (selected) FilmAmber else MutedPewter, modifier = Modifier.size(16.dp))
                    if (selected) {
                        Text(tab.label, style = MaterialTheme.typography.labelMedium.copy(color = FilmAmber))
                    }
                }
            }
        }
    }

    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            containerColor = CarbonSurface,
            title = { Text("حفظ كوصفة مخصصة", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    label = { Text("اسم الوصفة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (presetNameInput.isNotBlank()) {
                            onSaveCustomPreset(presetNameInput)
                            presetNameInput = ""
                            showSavePresetDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = FilmAmber, contentColor = ObsidianBg),
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) {
                    Text("إلغاء", color = MutedPewter)
                }
            },
        )
    }
}

@Composable
private fun SampleChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(GlassPillSurface)
            .border(0.6.dp, HairlineBorder, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium.copy(color = WarmIvory))
    }
}

@Composable
private fun AdjustmentSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium.copy(color = WarmIvory))
            Text(
                text = String.format(Locale.US, "%+.0f", value * 100f),
                style = TelemetryMonoStyle.copy(color = if (kotlin.math.abs(value) > 0.01f) FilmAmber else MutedPewter),
                modifier = Modifier.clickable { onValueChange(0f) },
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.height(26.dp),
            colors = SliderDefaults.colors(thumbColor = FilmAmber, activeTrackColor = FilmAmber, inactiveTrackColor = GraphiteSurface),
        )
    }
}
