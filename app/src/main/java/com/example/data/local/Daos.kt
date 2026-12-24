package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query(
        """
        SELECT p.id, p.name, p.genreTag, p.createdAt, p.updatedAt,
               COUNT(a.id) AS assetCount
        FROM projects p
        LEFT JOIN assets a ON a.projectId = p.id
        GROUP BY p.id
        ORDER BY p.updatedAt DESC, p.id DESC
        """
    )
    fun observeProjectsWithCount(): Flow<List<ProjectWithCount>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC, id DESC")
    suspend fun getAllProjectsSnapshot(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    suspend fun getProjectById(projectId: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("UPDATE projects SET updatedAt = :timestamp WHERE id = :projectId")
    suspend fun touchProject(projectId: Long, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: Long)
}

@Dao
interface AssetDao {
    @Query("SELECT * FROM assets ORDER BY createdAt DESC, id DESC")
    fun observeAllAssets(): Flow<List<AssetEntity>>

    @Query("SELECT * FROM assets WHERE id = :assetId LIMIT 1")
    fun observeAssetById(assetId: Long): Flow<AssetEntity?>

    @Query("SELECT * FROM assets WHERE id = :assetId LIMIT 1")
    suspend fun getAssetById(assetId: Long): AssetEntity?

    @Query("SELECT * FROM assets WHERE projectId = :projectId")
    suspend fun getAssetsByProjectSnapshot(projectId: Long): List<AssetEntity>

    @Query(
        """
        SELECT * FROM assets
        WHERE id = :rootId OR parentAssetId = :rootId
        ORDER BY createdAt ASC, id ASC
        """
    )
    fun observeAssetFamily(rootId: Long): Flow<List<AssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAsset(asset: AssetEntity): Long

    @Update
    suspend fun updateAsset(asset: AssetEntity)

    @Query("DELETE FROM assets WHERE id = :assetId")
    suspend fun deleteAssetById(assetId: Long)
}
