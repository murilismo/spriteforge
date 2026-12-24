package com.example.data.local

import com.example.data.media.ImageStorageHelper
import kotlinx.coroutines.flow.Flow

class AssetRepository(
    private val projectDao: ProjectDao,
    private val assetDao: AssetDao,
    private val storageHelper: ImageStorageHelper
) {
    val projects: Flow<List<ProjectWithCount>> = projectDao.observeProjectsWithCount()
    val allAssets: Flow<List<AssetEntity>> = assetDao.observeAllAssets()

    fun observeAsset(assetId: Long): Flow<AssetEntity?> = assetDao.observeAssetById(assetId)

    fun observeFamily(rootId: Long): Flow<List<AssetEntity>> = assetDao.observeAssetFamily(rootId)

    suspend fun ensureDefaultProject(): Long {
        val existing = projectDao.getAllProjectsSnapshot()
        if (existing.isNotEmpty()) {
            return existing.first().id
        }
        return projectDao.insertProject(
            ProjectEntity(
                name = "Meu Primeiro Jogo",
                genreTag = "Plataforma 2D"
            )
        )
    }

    suspend fun createProject(name: String, genreTag: String): Long {
        val cleanName = name.trim().ifEmpty { "Novo Projeto" }
        val cleanGenre = genreTag.trim().ifEmpty { "Indie 2D" }
        return projectDao.insertProject(
            ProjectEntity(
                name = cleanName,
                genreTag = cleanGenre
            )
        )
    }

    suspend fun renameProject(projectId: Long, newName: String, newGenre: String) {
        val current = projectDao.getProjectById(projectId) ?: return
        projectDao.updateProject(
            current.copy(
                name = newName.trim().ifEmpty { current.name },
                genreTag = newGenre.trim().ifEmpty { current.genreTag },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteProject(projectId: Long) {
        val assets = assetDao.getAssetsByProjectSnapshot(projectId)
        assets.forEach { asset ->
            storageHelper.deleteFileQuietly(asset.originalFilePath)
            storageHelper.deleteFileQuietly(asset.processedFilePath)
        }
        projectDao.deleteProjectById(projectId)
    }

    suspend fun insertAsset(asset: AssetEntity): Long {
        val id = assetDao.insertAsset(asset)
        projectDao.touchProject(asset.projectId)
        return id
    }

    suspend fun updateAsset(asset: AssetEntity) {
        assetDao.updateAsset(asset)
        projectDao.touchProject(asset.projectId)
    }

    suspend fun getAssetById(assetId: Long): AssetEntity? = assetDao.getAssetById(assetId)

    suspend fun deleteAsset(asset: AssetEntity) {
        storageHelper.deleteFileQuietly(asset.originalFilePath)
        storageHelper.deleteFileQuietly(asset.processedFilePath)
        assetDao.deleteAssetById(asset.id)
    }
}
