package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Camera
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.model.AspectRatioOption
import com.example.model.CameraSettings
import com.example.model.GridOverlayMode
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.FilmAmber
import com.example.ui.theme.FilmAmberSoft
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedPewter
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StarlightCyan
import com.example.ui.theme.StarlightCyanSoft
import com.example.ui.theme.TelemetryMonoStyle
import com.example.ui.theme.WarmIvory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraSettingsSheet(
    settings: CameraSettings,
    onUpdateSettings: ((CameraSettings) -> CameraSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CarbonSurface,
        contentColor = WarmIvory,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("إعدادات الكاميرا الاحترافية", style = MaterialTheme.typography.titleLarge)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(FilmAmberSoft)
                        .border(0.8.dp, FilmAmber.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "HONOR X6c · 50MP",
                        style = TelemetryMonoStyle.copy(color = FilmAmber),
                    )
                }
            }

            // Honor X6c Optimization Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StarlightCyanSoft.copy(alpha = 0.55f))
                    .border(0.8.dp, StarlightCyan.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = StarlightCyan,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "تهيئة مستشعر هونر X6c",
                        style = MaterialTheme.typography.titleMedium.copy(color = StarlightCyan),
                    )
                    Text(
                        "نسبة 4:3 تستغل كامل دقة المستشعر 50 ميجابكسل. لتصوير النجوم استخدم حامل ثلاثي ومؤقت 3 ثوانٍ.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            // Aspect Ratio Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("نسبة أبعاد الصورة", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AspectRatioOption.entries.forEach { option ->
                        val selected = settings.aspectRatio == option
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) FilmAmber else GraphiteSurface)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) FilmAmber else HairlineBorder,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable { onUpdateSettings { it.copy(aspectRatio = option) } },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = option.label,
                                style = TelemetryMonoStyle.copy(
                                    color = if (selected) ObsidianBg else WarmIvory,
                                ),
                            )
                        }
                    }
                }
            }

            // Grid Mode Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("شبكة التكوين", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GridOverlayMode.entries.forEach { mode ->
                        val selected = settings.gridMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) FilmAmber else GraphiteSurface)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) FilmAmber else HairlineBorder,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable { onUpdateSettings { it.copy(gridMode = mode) } },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (selected) ObsidianBg else WarmIvory,
                                ),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = HairlineBorder)

            SettingSwitchRow(
                icon = Icons.Rounded.CenterFocusStrong,
                title = "وضع الماكرو (تصوير قريب)",
                subtitle = "تقريب بصري 2× مع زيادة حدة التفاصيل الدقيقة للأشياء الصغيرة",
                checked = settings.macroModeEnabled,
                onCheckedChange = { checked ->
                    onUpdateSettings {
                        it.copy(
                            macroModeEnabled = checked,
                            livePhotoEnabled = if (checked) false else it.livePhotoEnabled,
                        )
                    }
                },
            )

            SettingSwitchRow(
                icon = Icons.Rounded.Camera,
                title = "وضع الدقة العالية (HI-RES)",
                subtitle = "التقاط الصورة بأقصى دقة كاملة للمستشعر بدون تصغير أو ضغط",
                checked = settings.hdModeEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(hdModeEnabled = checked) } },
            )

            SettingSwitchRow(
                icon = Icons.Rounded.CalendarToday,
                title = "ختم التاريخ الفنتج",
                subtitle = "طباعة تاريخ الفيلم الكلاسيكي باللون الكهرماني",
                checked = settings.dateStampEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(dateStampEnabled = checked) } },
            )

            SettingSwitchRow(
                icon = Icons.Rounded.PhotoSizeSelectLarge,
                title = "إطار هونر X6c الاحترافي",
                subtitle = "إضافة إطار أبيض سينمائي باسم الهاتف ونوع الفيلم",
                checked = settings.signatureFrameEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(signatureFrameEnabled = checked) } },
            )

            SettingSwitchRow(
                icon = Icons.Rounded.ScreenRotation,
                title = "ميزان الأفق الذكي",
                subtitle = "قياس زاوية ميل الهاتف باستخدام المستشعر",
                checked = settings.showHorizonLevel,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(showHorizonLevel = checked) } },
            )

            SettingSwitchRow(
                icon = Icons.Rounded.Flip,
                title = "عكس الكاميرا الأمامية",
                subtitle = "حفظ صور السيلفي كما تظهر في المعاينة",
                checked = settings.mirrorFrontCamera,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(mirrorFrontCamera = checked) } },
            )

            SettingSwitchRow(
                icon = Icons.Rounded.Vibration,
                title = "الاهتزاز اللمسي",
                subtitle = "استجابة لمسية عند الضغط على زر التصوير",
                checked = settings.hapticsEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(hapticsEnabled = checked) } },
            )

            SettingSwitchRow(
                icon = Icons.Rounded.GridOn,
                title = "وضع HDR متعدد التعريض",
                subtitle = "دمج 3 تعريضات لإبراز التفاصيل في الظلال والضوء",
                checked = settings.hdrEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(hdrEnabled = checked) } },
            )

            SettingSwitchRow(
                icon = Icons.Rounded.VolumeUp,
                title = "التصوير بأزرار الصوت",
                subtitle = "استخدم زر تعلية أو توطية الصوت للتصوير مثل الكاميرا العادية",
                checked = settings.volumeButtonShutterEnabled,
                onCheckedChange = { checked ->
                    onUpdateSettings { it.copy(volumeButtonShutterEnabled = checked) }
                },
            )

            SettingSwitchRow(
                icon = Icons.Rounded.GraphicEq,
                title = "صوت غالق الكاميرا",
                subtitle = "تشغيل نقرة الكاميرا الكلاسيكية عند التصوير (يحترم الوضع الصامت)",
                checked = settings.shutterSoundEnabled,
                onCheckedChange = { checked ->
                    onUpdateSettings { it.copy(shutterSoundEnabled = checked) }
                },
            )

            SettingSwitchRow(
                icon = Icons.Rounded.BarChart,
                title = "هستوجرام مباشر (RGB)",
                subtitle = "عرض توزيع الإضاءة والألوان مباشرة في زاوية شاشة التصوير",
                checked = settings.showLiveHistogram,
                onCheckedChange = { checked ->
                    onUpdateSettings { it.copy(showLiveHistogram = checked) }
                },
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(GraphiteSurface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) FilmAmber else MutedPewter,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = FilmAmber,
                uncheckedThumbColor = MutedPewter,
                uncheckedTrackColor = GraphiteSurface,
            ),
        )
    }
}
