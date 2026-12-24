package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val genreTag: String = "Indie 2D",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "assets",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["parentAssetId"])
    ]
)
data class AssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val parentAssetId: Long? = null,
    val title: String,
    val prompt: String,
    val finalPromptEn: String,
    val refinedInstruction: String? = null,
    val assetType: String,
    val stylePresetId: String,
    val aspectPresetId: String,
    val width: Int,
    val height: Int,
    val parallaxLayer: String? = null,
    val originalFilePath: String,
    val processedFilePath: String? = null,
    val hasTransparentBg: Boolean = false,
    val bgRemovalMode: String = "SMART_EDGE",
    val bgTolerance: Int = 34,
    val bgFeather: Int = 2,
    val createdAt: Long = System.currentTimeMillis()
) {
    val activeFilePath: String
        get() = if (hasTransparentBg && !processedFilePath.isNullOrBlank()) {
            processedFilePath
        } else {
            originalFilePath
        }
}

data class ProjectWithCount(
    val id: Long,
    val name: String,
    val genreTag: String,
    val createdAt: Long,
    val updatedAt: Long,
    val assetCount: Int
)
