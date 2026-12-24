package com.example.ui.projects

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.AssetEntity
import com.example.data.local.AssetRepository
import com.example.data.local.ProjectWithCount
import com.example.data.media.ImageStorageHelper
import com.example.data.model.AspectPreset
import com.example.data.model.AssetType
import com.example.data.model.StyleCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class GalleryFilter(val labelPt: String) {
    ALL("Todos"),
    SPRITES("Sprites"),
    PARALLAX("Cenários"),
    TRANSPARENT("Sem fundo")
}

data class ProjectsUiState(
    val projects: List<ProjectWithCount> = emptyList(),
    val selectedProjectId: Long? = null,
    val filter: GalleryFilter = GalleryFilter.ALL,
    val searchQuery: String = "",
    val totalAssetCount: Int = 0,
    val filteredAssets: List<AssetEntity> = emptyList(),
    val variationCounts: Map<Long, Int> = emptyMap()
)

class ProjectsViewModel(
    private val repository: AssetRepository,
    private val storageHelper: ImageStorageHelper
) : ViewModel() {

    private val selectedProjectId = MutableStateFlow<Long?>(null)
    private val activeFilter = MutableStateFlow(GalleryFilter.ALL)
    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<ProjectsUiState> = combine(
        repository.projects,
        repository.allAssets,
        selectedProjectId,
        activeFilter,
        searchQuery
    ) { projects, assets, projId, filter, query ->
        val effectiveProjectId = if (projId != null && projects.any { it.id == projId }) projId else null

        val variationCounts = assets
            .filter { it.parentAssetId != null }
            .groupingBy { it.parentAssetId!! }
            .eachCount()

        val q = query.trim().lowercase()
        val filtered = assets.filter { asset ->
            val matchProject = effectiveProjectId == null || asset.projectId == effectiveProjectId
            val matchFilter = when (filter) {
                GalleryFilter.ALL -> true
                GalleryFilter.SPRITES -> asset.assetType == AssetType.CHARACTER_SPRITE.storageValue
                GalleryFilter.PARALLAX -> asset.assetType == AssetType.BACKGROUND_PARALLAX.storageValue
                GalleryFilter.TRANSPARENT -> asset.hasTransparentBg
            }
            val matchQuery = q.isEmpty() ||
                asset.title.lowercase().contains(q) ||
                asset.prompt.lowercase().contains(q)
            matchProject && matchFilter && matchQuery
        }

        ProjectsUiState(
            projects = projects,
            selectedProjectId = effectiveProjectId,
            filter = filter,
            searchQuery = query,
            totalAssetCount = assets.size,
            filteredAssets = filtered,
            variationCounts = variationCounts
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProjectsUiState()
    )

    fun selectProject(projectId: Long?) {
        selectedProjectId.value = projectId
    }

    fun selectFilter(filter: GalleryFilter) {
        activeFilter.value = filter
    }

    fun updateSearch(query: String) {
        searchQuery.value = query
    }

    fun createProject(name: String, genreTag: String) {
        viewModelScope.launch {
            val newId = repository.createProject(name, genreTag)
            selectedProjectId.value = newId
        }
    }

    fun renameProject(projectId: Long, newName: String, newGenre: String) {
        viewModelScope.launch {
            repository.renameProject(projectId, newName, newGenre)
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            if (selectedProjectId.value == projectId) {
                selectedProjectId.value = null
            }
            repository.deleteProject(projectId)
        }
    }

    fun importImageFromUri(
        uri: Uri,
        onComplete: (Long?, String?) -> Unit
    ) {
        viewModelScope.launch {
            val bitmap = storageHelper.loadBitmapFromUri(uri, maxDimension = 1536)
            if (bitmap == null) {
                onComplete(null, "Não foi possível importar esta imagem.")
                return@launch
            }
            val targetProjectId = selectedProjectId.value ?: repository.ensureDefaultProject()
            val savedPath = storageHelper.savePng(bitmap, prefix = "import")
            val isLandscape = bitmap.width > bitmap.height * 1.25f
            val assetType = if (isLandscape) AssetType.BACKGROUND_PARALLAX else AssetType.CHARACTER_SPRITE
            val aspectPreset = if (isLandscape) AspectPreset.PARALLAX_WIDE else AspectPreset.SPRITE_1024

            val entity = AssetEntity(
                projectId = targetProjectId,
                title = "Importado ${bitmap.width}×${bitmap.height}",
                prompt = "Imagem importada da galeria do aparelho",
                finalPromptEn = "Imported reference image",
                assetType = assetType.storageValue,
                stylePresetId = StyleCatalog.presets.first().id,
                aspectPresetId = aspectPreset.id,
                width = bitmap.width,
                height = bitmap.height,
                originalFilePath = savedPath
            )
            val newId = repository.insertAsset(entity)
            onComplete(newId, null)
        }
    }

    companion object {
        fun provideFactory(
            repository: AssetRepository,
            storageHelper: ImageStorageHelper
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ProjectsViewModel(repository, storageHelper)
            }
        }
    }
}
