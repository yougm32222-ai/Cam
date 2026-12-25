package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AspectRatioOption
import com.example.model.CameraSettings
import com.example.model.CaptureFlashMode
import com.example.model.GridOverlayMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.noorPrefs: DataStore<Preferences> by preferencesDataStore(name = "noor_cam_settings")

class SettingsPreferences(private val context: Context) {

    private object Keys {
        val HD_MODE = booleanPreferencesKey("hd_mode")
        val HDR_MODE = booleanPreferencesKey("hdr_mode")
        val LIVE_PHOTO = booleanPreferencesKey("live_photo")
        val FLASH_MODE = stringPreferencesKey("flash_mode")
        val TIMER_SEC = intPreferencesKey("timer_sec")
        val GRID_MODE = stringPreferencesKey("grid_mode")
        val HORIZON_LEVEL = booleanPreferencesKey("horizon_level")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val DATE_STAMP = booleanPreferencesKey("date_stamp")
        val MIRROR_FRONT = booleanPreferencesKey("mirror_front")
        val HAPTICS = booleanPreferencesKey("haptics")
        val SELECTED_PRESET = stringPreferencesKey("selected_preset")
        val FILTER_INTENSITY = floatPreferencesKey("filter_intensity")
        val SIGNATURE_FRAME = booleanPreferencesKey("signature_frame")
        val MACRO_MODE = booleanPreferencesKey("macro_mode")
        val VOLUME_SHUTTER = booleanPreferencesKey("volume_shutter")
        val LIVE_HISTOGRAM = booleanPreferencesKey("live_histogram")
        val SHUTTER_SOUND = booleanPreferencesKey("shutter_sound")
    }

    val settingsFlow: Flow<CameraSettings> = context.noorPrefs.data.map { prefs ->
        CameraSettings(
            hdModeEnabled = prefs[Keys.HD_MODE] ?: false,
            hdrEnabled = prefs[Keys.HDR_MODE] ?: false,
            livePhotoEnabled = prefs[Keys.LIVE_PHOTO] ?: false,
            flashMode = prefs[Keys.FLASH_MODE]?.let { name ->
                CaptureFlashMode.entries.find { it.name == name }
            } ?: CaptureFlashMode.OFF,
            timerSeconds = prefs[Keys.TIMER_SEC] ?: 0,
            gridMode = prefs[Keys.GRID_MODE]?.let { name ->
                GridOverlayMode.entries.find { it.name == name }
            } ?: GridOverlayMode.RULE_OF_THIRDS,
            showHorizonLevel = prefs[Keys.HORIZON_LEVEL] ?: true,
            aspectRatio = prefs[Keys.ASPECT_RATIO]?.let { name ->
                AspectRatioOption.entries.find { it.name == name }
            } ?: AspectRatioOption.RATIO_4_3,
            dateStampEnabled = prefs[Keys.DATE_STAMP] ?: false,
            mirrorFrontCamera = prefs[Keys.MIRROR_FRONT] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            selectedPresetId = prefs[Keys.SELECTED_PRESET] ?: "natural",
            filterIntensity = prefs[Keys.FILTER_INTENSITY] ?: 1.0f,
            signatureFrameEnabled = prefs[Keys.SIGNATURE_FRAME] ?: false,
            macroModeEnabled = prefs[Keys.MACRO_MODE] ?: false,
            volumeButtonShutterEnabled = prefs[Keys.VOLUME_SHUTTER] ?: true,
            showLiveHistogram = prefs[Keys.LIVE_HISTOGRAM] ?: false,
            shutterSoundEnabled = prefs[Keys.SHUTTER_SOUND] ?: true,
        )
    }

    suspend fun save(settings: CameraSettings) {
        context.noorPrefs.edit { prefs ->
            prefs[Keys.HD_MODE] = settings.hdModeEnabled
            prefs[Keys.HDR_MODE] = settings.hdrEnabled
            prefs[Keys.LIVE_PHOTO] = settings.livePhotoEnabled
            prefs[Keys.FLASH_MODE] = settings.flashMode.name
            prefs[Keys.TIMER_SEC] = settings.timerSeconds
            prefs[Keys.GRID_MODE] = settings.gridMode.name
            prefs[Keys.HORIZON_LEVEL] = settings.showHorizonLevel
            prefs[Keys.ASPECT_RATIO] = settings.aspectRatio.name
            prefs[Keys.DATE_STAMP] = settings.dateStampEnabled
            prefs[Keys.MIRROR_FRONT] = settings.mirrorFrontCamera
            prefs[Keys.HAPTICS] = settings.hapticsEnabled
            prefs[Keys.SELECTED_PRESET] = settings.selectedPresetId
            prefs[Keys.FILTER_INTENSITY] = settings.filterIntensity
            prefs[Keys.SIGNATURE_FRAME] = settings.signatureFrameEnabled
            prefs[Keys.MACRO_MODE] = settings.macroModeEnabled
            prefs[Keys.VOLUME_SHUTTER] = settings.volumeButtonShutterEnabled
            prefs[Keys.LIVE_HISTOGRAM] = settings.showLiveHistogram
            prefs[Keys.SHUTTER_SOUND] = settings.shutterSoundEnabled
        }
    }
}
