package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import com.example.model.PhotoAdjustments
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "captured_photos")
data class CapturedPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val filePath: String,
    val createdAt: Long = System.currentTimeMillis(),
    val presetId: String = "natural",
    val isLivePhoto: Boolean = false,
    val liveFramePathsCsv: String = "",
    val isAstro: Boolean = false,
    val astroFrames: Int = 0,
    val astroModeLabel: String = "",
    val isHd: Boolean = true,
    val isHdr: Boolean = false,
    val isMacro: Boolean = false,
    val label: String = "",
) {
    val liveFramePaths: List<String>
        get() = if (liveFramePathsCsv.isBlank()) emptyList() else liveFramePathsCsv.split("|")
}

@Entity(tableName = "saved_presets")
data class SavedPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val basePresetId: String,
    val exposure: Float,
    val contrast: Float,
    val highlights: Float,
    val shadows: Float,
    val warmth: Float,
    val tint: Float,
    val saturation: Float,
    val vibrance: Float,
    val clarity: Float,
    val fade: Float,
    val vignette: Float,
    val grain: Float,
    val lightLeak: Float,
    val dateStamp: Boolean,
    val aiSceneNote: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun toAdjustments(): PhotoAdjustments = PhotoAdjustments(
        presetId = basePresetId,
        exposure = exposure,
        contrast = contrast,
        highlights = highlights,
        shadows = shadows,
        warmth = warmth,
        tint = tint,
        saturation = saturation,
        vibrance = vibrance,
        clarity = clarity,
        fade = fade,
        vignette = vignette,
        grain = grain,
        lightLeak = lightLeak,
        dateStamp = dateStamp,
    )
}

@Dao
interface CapturedPhotoDao {
    @Query("SELECT * FROM captured_photos ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CapturedPhotoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(photo: CapturedPhotoEntity): Long

    @Delete
    suspend fun delete(photo: CapturedPhotoEntity)
}

@Dao
interface SavedPresetDao {
    @Query("SELECT * FROM saved_presets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SavedPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(preset: SavedPresetEntity): Long

    @Delete
    suspend fun delete(preset: SavedPresetEntity)
}

@Database(
    entities = [CapturedPhotoEntity::class, SavedPresetEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class NoorCamDatabase : RoomDatabase() {
    abstract fun capturedPhotoDao(): CapturedPhotoDao
    abstract fun savedPresetDao(): SavedPresetDao
}
