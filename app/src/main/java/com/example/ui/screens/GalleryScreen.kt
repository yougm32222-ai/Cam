package com.example.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MotionPhotosOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.data.CapturedPhotoEntity
import com.example.data.SavedPresetEntity
import com.example.model.VintagePresets
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.FilmAmber
import com.example.ui.theme.FilmAmberSoft
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LiveCoral
import com.example.ui.theme.MutedPewter
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PureBlack
import com.example.ui.theme.StarlightCyan
import com.example.ui.theme.WarmIvory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GalleryScreen(
    photos: List<CapturedPhotoEntity>,
    presets: List<SavedPresetEntity>,
    onEditPhoto: (CapturedPhotoEntity) -> Unit,
    onDeletePhoto: (CapturedPhotoEntity) -> Unit,
    onApplyPreset: (SavedPresetEntity) -> Unit,
    onDeletePreset: (SavedPresetEntity) -> Unit,
    onOpenCamera: () -> Unit,
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }
    var viewingPhoto by remember { mutableStateOf<CapturedPhotoEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding(),
    ) {
        // Minimal Editorial Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.gallery_title), style = MaterialTheme.typography.headlineSmall)
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(CarbonSurface)
                    .padding(3.dp),
            ) {
                listOf(
                    0 to stringResource(R.string.gallery_tab_photos),
                    1 to stringResource(R.string.gallery_tab_presets),
                ).forEach { (idx, title) ->
                    val selected = selectedSubTab == idx
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) FilmAmber else Color.Transparent)
                            .clickable { selectedSubTab = idx }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (selected) ObsidianBg else WarmIvory,
                            ),
                        )
                    }
                }
            }
        }

        if (selectedSubTab == 0) {
            if (photos.isEmpty()) {
                EmptyGalleryState(onOpenCamera = onOpenCamera)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(horizontal = 3.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(photos, key = { it.id }) { item ->
                        PhotoGridCard(
                            item = item,
                            onClick = { viewingPhoto = item },
                        )
                    }
                }
            }
        } else {
            if (presets.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = FilmAmber, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("لا توجد وصفات محفوظة بعد", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "عدّل أي صورة في الاستوديو أو استخدم التعديل الذكي AI ثم اضغط حفظ وصفة لتظهر هنا.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(presets, key = { it.id }) { preset ->
                        SavedPresetCard(
                            preset = preset,
                            onApply = { onApplyPreset(preset) },
                            onDelete = { onDeletePreset(preset) },
                        )
                    }
                }
            }
        }
    }

    val currentViewer = viewingPhoto
    if (currentViewer != null) {
        PhotoViewerDialog(
            photo = currentViewer,
            onDismiss = { viewingPhoto = null },
            onEdit = {
                viewingPhoto = null
                onEditPhoto(currentViewer)
            },
            onDelete = {
                viewingPhoto = null
                onDeletePhoto(currentViewer)
            },
        )
    }
}

@Composable
private fun PhotoGridCard(
    item: CapturedPhotoEntity,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(CarbonSurface)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = File(item.filePath),
            contentDescription = item.label,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (item.isLivePhoto) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LiveCoral.copy(alpha = 0.92f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text("LIVE", style = MaterialTheme.typography.labelSmall.copy(color = WarmIvory, fontSize = 8.sp))
                }
            }
            if (item.isAstro) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(StarlightCyan.copy(alpha = 0.92f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text("★${item.astroFrames}", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianBg, fontSize = 8.sp))
                }
            }
            if (item.isMacro) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(StarlightCyan.copy(alpha = 0.92f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text("MACRO", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianBg, fontSize = 8.sp))
                }
            }
            if (item.isHdr) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(FilmAmber.copy(alpha = 0.92f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text("HDR", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianBg, fontSize = 8.sp))
                }
            }
            if (item.isHd && !item.isAstro && !item.isHdr && !item.isMacro && !item.isLivePhoto) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(FilmAmber.copy(alpha = 0.92f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text("HI-RES", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianBg, fontSize = 8.sp))
                }
            }
        }
    }
}

@Composable
private fun SavedPresetCard(
    preset: SavedPresetEntity,
    onApply: () -> Unit,
    onDelete: () -> Unit,
) {
    val base = VintagePresets.findById(preset.basePresetId)
    val dateStr = remember(preset.createdAt) {
        SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(preset.createdAt))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CarbonSurface)
            .border(0.6.dp, HairlineBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).background(base.swatchColor),
            contentAlignment = Alignment.Center,
        ) {
            Text(base.code, style = MaterialTheme.typography.labelSmall.copy(color = ObsidianBg))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(preset.name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (preset.aiSceneNote.isNotBlank()) "${preset.aiSceneNote} · $dateStr" else "${base.nameAr} · $dateStr",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Button(
            onClick = onApply,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = FilmAmberSoft, contentColor = FilmAmber),
            modifier = Modifier.height(48.dp),
        ) {
            Text("تطبيق")
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete_desc), tint = MutedPewter)
        }
    }
}

@Composable
private fun PhotoViewerDialog(
    photo: CapturedPhotoEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current

    var playingLive by remember { mutableStateOf(false) }
    var loopPlayback by remember { mutableStateOf(false) }
    var bounceMode by remember { mutableStateOf(false) }
    var liveFrameIdx by remember { mutableIntStateOf(0) }
    var preloadedFrames by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }

    val livePaths = remember(photo.id) {
        photo.liveFramePaths.filter { File(it).exists() }
    }

    // Preload ALL Live Photo frames into RAM on background thread -> ZERO disk stutter, true 30fps!
    // Auto-plays smoothly once when opening a Live Photo, just like iOS Photos.
    LaunchedEffect(photo.id, livePaths) {
        if (livePaths.size >= 2) {
            val loaded = withContext(Dispatchers.Default) {
                livePaths.mapNotNull { path ->
                    BitmapFactory.decodeFile(path)?.asImageBitmap()
                }
            }
            preloadedFrames = loaded
            if (loaded.size >= 2) {
                loopPlayback = false
                playingLive = true
            }
        }
    }

    // iPhone-style 30fps silky playback (single pass on open, or looping on hold/toggle/boomerang)
    LaunchedEffect(playingLive, preloadedFrames, bounceMode, loopPlayback) {
        if (playingLive && preloadedFrames.size >= 2) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val sequence = if (bounceMode) {
                preloadedFrames.indices.toList() + preloadedFrames.indices.reversed().drop(1)
            } else {
                preloadedFrames.indices.toList()
            }
            var pos = 0
            while (playingLive) {
                liveFrameIdx = sequence[pos % sequence.size]
                pos++
                delay(33L) // ~30 fps silky motion!
                if (!loopPlayback && pos >= sequence.size) {
                    playingLive = false
                }
            }
        } else {
            liveFrameIdx = 0
        }
    }

    val liveZoomScale by animateFloatAsState(
        targetValue = if (playingLive) 1.045f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "liveZoom",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PureBlack)
                .statusBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = WarmIvory)
                }
                val dimsText = remember(photo.filePath) {
                    val (w, h) = com.example.data.MediaStorage.readImageDimensions(photo.filePath)
                    if (w > 0 && h > 0) {
                        val mp = (w.toLong() * h.toLong()) / 1_000_000.0
                        if (mp >= 1.0) String.format(Locale.US, "%d×%d · %.0fMP", w, h, mp) else "${w}×${h}"
                    } else {
                        ""
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(photo.label.ifBlank { "معاينة" }, style = MaterialTheme.typography.titleMedium)
                        if (photo.isMacro) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(StarlightCyan.copy(alpha = 0.2f))
                                    .border(0.6.dp, StarlightCyan.copy(alpha = 0.6f), CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text("MACRO", style = MaterialTheme.typography.labelSmall.copy(color = StarlightCyan))
                            }
                        } else if (photo.isHd) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(FilmAmber.copy(alpha = 0.2f))
                                    .border(0.6.dp, FilmAmber.copy(alpha = 0.6f), CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text("HI-RES", style = MaterialTheme.typography.labelSmall.copy(color = FilmAmber))
                            }
                        }
                    }
                    if (dimsText.isNotBlank()) {
                        Text(
                            text = dimsText,
                            style = MaterialTheme.typography.labelSmall.copy(color = MutedPewter, fontSize = 10.sp),
                        )
                    }
                }
                Row {
                    if (photo.isLivePhoto && preloadedFrames.size >= 2) {
                        IconButton(onClick = {
                            bounceMode = !bounceMode
                            if (bounceMode) {
                                loopPlayback = true
                                playingLive = true
                            }
                        }) {
                            Icon(
                                Icons.Rounded.Repeat,
                                contentDescription = "وضع البوميرانج",
                                tint = if (bounceMode) FilmAmber else WarmIvory,
                            )
                        }
                    }
                    IconButton(onClick = {
                        val file = File(photo.filePath)
                        if (file.exists()) {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${BuildConfig.APPLICATION_ID}.fileprovider",
                                file,
                            )
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/jpeg"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "مشاركة الصورة"))
                        }
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.share_desc), tint = WarmIvory)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete_desc), tint = LiveCoral)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(preloadedFrames) {
                        detectTapGestures(
                            onPress = {
                                if (preloadedFrames.size >= 2) {
                                    loopPlayback = true
                                    playingLive = true
                                    tryAwaitRelease()
                                    playingLive = false
                                    loopPlayback = false
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (playingLive && preloadedFrames.isNotEmpty()) {
                    Image(
                        bitmap = preloadedFrames[liveFrameIdx.coerceIn(0, preloadedFrames.lastIndex)],
                        contentDescription = photo.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().scale(liveZoomScale),
                    )
                } else {
                    AsyncImage(
                        model = File(photo.filePath),
                        contentDescription = photo.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().scale(liveZoomScale),
                    )
                }

                if (photo.isLivePhoto && preloadedFrames.size >= 2) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(if (playingLive) LiveCoral else ObsidianBg.copy(alpha = 0.8f))
                            .border(0.6.dp, HairlineBorder, CircleShape)
                            .clickable {
                                if (playingLive) {
                                    playingLive = false
                                    loopPlayback = false
                                } else {
                                    loopPlayback = true
                                    playingLive = true
                                }
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.MotionPhotosOn, contentDescription = null, tint = WarmIvory, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (playingLive) {
                                if (bounceMode) "بوميرانج حي · إيقاف" else "لايف فوتو · إيقاف"
                            } else {
                                "تشغيل لايف (${preloadedFrames.size} إطار)"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(color = WarmIvory),
                        )
                    }
                }
            }

            Button(
                onClick = onEdit,
                modifier = Modifier.fillMaxWidth().height(50.dp).padding(bottom = 4.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = FilmAmber, contentColor = ObsidianBg),
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تعديل في الاستوديو")
            }
        }
    }
}

@Composable
private fun EmptyGalleryState(onOpenCamera: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape).background(GraphiteSurface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = FilmAmber, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.gallery_empty_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.gallery_empty_desc), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onOpenCamera, modifier = Modifier.height(48.dp), shape = CircleShape) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = FilmAmber, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("افتح الكاميرا", color = WarmIvory)
        }
    }
}
