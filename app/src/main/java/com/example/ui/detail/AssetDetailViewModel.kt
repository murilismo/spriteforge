package com.example.ui.detail

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.AssetAiRepository
import com.example.data.local.AssetEntity
import com.example.data.local.AssetRepository
import com.example.data.local.ProjectWithCount
import com.example.data.media.BackgroundRemover
import com.example.data.media.ImageStorageHelper
import com.example.data.media.MediaExportHelper
import com.example.data.model.AspectPreset
import com.example.data.model.AssetType
import com.example.data.model.BgRemovalMode
import com.example.data.model.GenerationEngine
import com.example.data.model.PreviewBackdrop
import com.example.data.model.ReferenceMode
import com.example.data.model.StyleCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface VariationUiState {
    data object Idle : VariationUiState
    data class Loading(val elapsedSeconds: Int) : VariationUiState
    data class Success(val newAssetId: Long) : VariationUiState
    data class Error(val message: String) : VariationUiState
}

sealed interface DetailEvent {
    data class Message(val text: String, val isError: Boolean = false) : DetailEvent
    data class Share(val intent: Intent) : DetailEvent
    data class OpenAsset(val assetId: Long) : DetailEvent
    data object NavigateBack : DetailEvent
}

data class EditorUiState(
    val isCutoutPanelOpen: Boolean = false,
    val bgMode: BgRemovalMode = BgRemovalMode.SMART_EDGE,
    val tolerance: Int = 34,
    val feather: Int = 2,
    val isPreviewingCutout: Boolean = false,
    val showCutoutPreview: Boolean = false,
    val previewBitmap: Bitmap? = null,
    val isSavingCutout: Boolean = false,
    val backdrop: PreviewBackdrop = PreviewBackdrop.CHECKER,
    val variationInstruction: String = "",
    val variationMode: ReferenceMode = ReferenceMode.PRESERVE_IDENTITY,
    val variationEngine: GenerationEngine = GenerationEngine.FAST_KLEIN_4B,
    val variationState: VariationUiState = VariationUiState.Idle,
    val isExporting: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class AssetDetailViewModel(
    initialAssetId: Long,
    private val assetRepository: AssetRepository,
    private val aiRepository: AssetAiRepository,
    private val storageHelper: ImageStorageHelper
) : ViewModel() {

    private val currentAssetId = MutableStateFlow(initialAssetId)

    val asset: StateFlow<AssetEntity?> = currentAssetId
        .flatMapLatest { id -> assetRepository.observeAsset(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val family: StateFlow<List<AssetEntity>> = asset
        .flatMapLatest { entity ->
            if (entity == null) flowOf(emptyList())
            else assetRepository.observeFamily(entity.parentAssetId ?: entity.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<ProjectWithCount>> = assetRepository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _events = MutableSharedFlow<DetailEvent>()
    val events: SharedFlow<DetailEvent> = _events.asSharedFlow()

    private var cachedOriginalScaled: Bitmap? = null
    private var cachedAssetIdForBitmap: Long = -1L
    private var previewJob: Job? = null
    private var variationJob: Job? = null
    private var variationTimerJob: Job? = null

    init {
        viewModelScope.launch {
            asset.collect { entity ->
                if (entity != null && entity.id != cachedAssetIdForBitmap) {
                    cachedAssetIdForBitmap = entity.id
                    cachedOriginalScaled = null
                    _editorState.update {
                        it.copy(
                            bgMode = BgRemovalMode.fromStorage(entity.bgRemovalMode),
                            tolerance = entity.bgTolerance,
                            feather = entity.bgFeather,
                            previewBitmap = null,
                            showCutoutPreview = false,
                            isCutoutPanelOpen = false,
                            variationState = VariationUiState.Idle
                        )
                    }
                }
            }
        }
    }

    fun switchToAsset(assetId: Long) {
        currentAssetId.value = assetId
    }

    fun selectBackdrop(backdrop: PreviewBackdrop) {
        _editorState.update { it.copy(backdrop = backdrop) }
    }

    fun toggleCutoutPanel() {
        val willOpen = !_editorState.value.isCutoutPanelOpen
        _editorState.update { it.copy(isCutoutPanelOpen = willOpen) }
        if (willOpen) {
            scheduleCutoutPreview(immediate = true)
        } else {
            _editorState.update { it.copy(showCutoutPreview = false) }
        }
    }

    fun selectBgMode(mode: BgRemovalMode) {
        _editorState.update { it.copy(bgMode = mode) }
        scheduleCutoutPreview(immediate = true)
    }

    fun updateTolerance(value: Int) {
        _editorState.update { it.copy(tolerance = value.coerceIn(0, 100)) }
        scheduleCutoutPreview(immediate = false)
    }

    fun updateFeather(value: Int) {
        _editorState.update { it.copy(feather = value.coerceIn(0, 6)) }
        scheduleCutoutPreview(immediate = false)
    }

    fun toggleShowCutoutPreview(show: Boolean) {
        _editorState.update { it.copy(showCutoutPreview = show) }
    }

    private fun scheduleCutoutPreview(immediate: Boolean) {
        val currentEntity = asset.value ?: return
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            if (!immediate) delay(120L)
            _editorState.update { it.copy(isPreviewingCutout = true) }
            try {
                val baseScaled = cachedOriginalScaled ?: run {
                    val full = storageHelper.loadBitmap(currentEntity.originalFilePath) ?: return@launch
                    val scaled = BackgroundRemover.downscaleForPreview(full, maxDimension = 480)
                    cachedOriginalScaled = scaled
                    scaled
                }
                val state = _editorState.value
                val result = BackgroundRemover.removeBackground(
                    source = baseScaled,
                    mode = state.bgMode,
                    tolerancePercent = state.tolerance,
                    featherRadius = state.feather
                )
                _editorState.update {
                    it.copy(
                        previewBitmap = result,
                        showCutoutPreview = true,
                        isPreviewingCutout = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _editorState.update { it.copy(isPreviewingCutout = false) }
                _events.emit(DetailEvent.Message("Erro ao processar prévia: ${e.localizedMessage}", isError = true))
            }
        }
    }

    fun saveCutout() {
        val currentEntity = asset.value ?: return
        val state = _editorState.value
        viewModelScope.launch {
            _editorState.update { it.copy(isSavingCutout = true) }
            try {
                val originalFull = storageHelper.loadBitmap(currentEntity.originalFilePath)
                if (originalFull == null) {
                    _events.emit(DetailEvent.Message("Imagem original não encontrada.", isError = true))
                    return@launch
                }
                val cutoutFull = BackgroundRemover.removeBackground(
                    source = originalFull,
                    mode = state.bgMode,
                    tolerancePercent = state.tolerance,
                    featherRadius = state.feather
                )
                val newPath = storageHelper.savePng(cutoutFull, prefix = "cutout")
                storageHelper.deleteFileQuietly(currentEntity.processedFilePath)

                assetRepository.updateAsset(
                    currentEntity.copy(
                        processedFilePath = newPath,
                        hasTransparentBg = true,
                        bgRemovalMode = state.bgMode.storageValue,
                        bgTolerance = state.tolerance,
                        bgFeather = state.feather
                    )
                )
                _editorState.update {
                    it.copy(
                        isSavingCutout = false,
                        isCutoutPanelOpen = false,
                        showCutoutPreview = false,
                        previewBitmap = null
                    )
                }
                _events.emit(DetailEvent.Message("PNG transparente salvo no projeto!"))
            } catch (e: Exception) {
                _editorState.update { it.copy(isSavingCutout = false) }
                _events.emit(DetailEvent.Message("Falha ao salvar recorte: ${e.localizedMessage}", isError = true))
            }
        }
    }

    fun toggleOriginalVsCutout() {
        val currentEntity = asset.value ?: return
        if (currentEntity.processedFilePath.isNullOrBlank()) return
        viewModelScope.launch {
            assetRepository.updateAsset(
                currentEntity.copy(hasTransparentBg = !currentEntity.hasTransparentBg)
            )
        }
    }

    fun updateVariationInstruction(text: String) {
        _editorState.update { it.copy(variationInstruction = text) }
    }

    fun selectVariationMode(mode: ReferenceMode) {
        _editorState.update { it.copy(variationMode = mode) }
    }

    fun selectVariationEngine(engine: GenerationEngine) {
        _editorState.update { it.copy(variationEngine = engine) }
    }

    fun generateVariation(customInstruction: String? = null) {
        val currentEntity = asset.value ?: return
        val instruction = (customInstruction ?: _editorState.value.variationInstruction).trim()
        if (instruction.isEmpty()) {
            _editorState.update {
                it.copy(variationState = VariationUiState.Error("Escreva o que deseja alterar na variação."))
            }
            return
        }

        cancelVariation()
        _editorState.update {
            it.copy(
                variationInstruction = instruction,
                variationState = VariationUiState.Loading(0)
            )
        }

        variationTimerJob = viewModelScope.launch {
            var secs = 0
            while (true) {
                delay(1000L)
                secs++
                val v = _editorState.value.variationState
                if (v is VariationUiState.Loading) {
                    _editorState.update { it.copy(variationState = VariationUiState.Loading(secs)) }
                } else break
            }
        }

        variationJob = viewModelScope.launch {
            try {
                val sourceBmp = storageHelper.loadBitmap(currentEntity.originalFilePath)
                if (sourceBmp == null) {
                    _editorState.update {
                        it.copy(variationState = VariationUiState.Error("Não foi possível carregar a imagem base."))
                    }
                    return@launch
                }

                val currentEditor = _editorState.value
                val result = aiRepository.generateVariation(
                    sourceBitmap = sourceBmp,
                    originalPromptEn = currentEntity.finalPromptEn,
                    instruction = instruction,
                    assetType = AssetType.fromStorage(currentEntity.assetType),
                    stylePreset = StyleCatalog.byId(currentEntity.stylePresetId),
                    aspectPreset = AspectPreset.byId(currentEntity.aspectPresetId),
                    referenceMode = currentEditor.variationMode,
                    engine = currentEditor.variationEngine
                )

                result.onSuccess { generated ->
                    val path = storageHelper.savePng(generated.bitmap, prefix = "var")
                    val rootId = currentEntity.parentAssetId ?: currentEntity.id
                    val newEntity = AssetEntity(
                        projectId = currentEntity.projectId,
                        parentAssetId = rootId,
                        title = "${currentEntity.title.take(28)} · Var",
                        prompt = currentEntity.prompt,
                        finalPromptEn = generated.finalPromptEn,
                        refinedInstruction = instruction,
                        assetType = currentEntity.assetType,
                        stylePresetId = currentEntity.stylePresetId,
                        aspectPresetId = currentEntity.aspectPresetId,
                        width = generated.bitmap.width,
                        height = generated.bitmap.height,
                        parallaxLayer = currentEntity.parallaxLayer,
                        originalFilePath = path
                    )
                    val newId = assetRepository.insertAsset(newEntity)
                    _editorState.update {
                        it.copy(
                            variationInstruction = "",
                            variationState = VariationUiState.Success(newId)
                        )
                    }
                    currentAssetId.value = newId
                    _events.emit(DetailEvent.Message("Nova variação salva na família do asset!"))
                }.onFailure { err ->
                    _editorState.update {
                        it.copy(
                            variationState = VariationUiState.Error(
                                err.localizedMessage ?: "Falha ao gerar variação."
                            )
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                variationTimerJob?.cancel()
            }
        }
    }

    fun cancelVariation() {
        variationTimerJob?.cancel()
        variationJob?.cancel()
        if (_editorState.value.variationState is VariationUiState.Loading) {
            _editorState.update { it.copy(variationState = VariationUiState.Idle) }
        }
    }

    fun renameAsset(newTitle: String) {
        val current = asset.value ?: return
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            assetRepository.updateAsset(current.copy(title = clean))
            _events.emit(DetailEvent.Message("Nome atualizado."))
        }
    }

    fun moveToProject(targetProjectId: Long) {
        val current = asset.value ?: return
        viewModelScope.launch {
            assetRepository.updateAsset(current.copy(projectId = targetProjectId))
            _events.emit(DetailEvent.Message("Asset movido para o projeto selecionado."))
        }
    }

    fun exportPng(context: Context) {
        val current = asset.value ?: return
        viewModelScope.launch {
            _editorState.update { it.copy(isExporting = true) }
            val result = MediaExportHelper.exportPngToGallery(
                context = context,
                sourcePath = current.activeFilePath,
                displayName = current.title
            )
            _editorState.update { it.copy(isExporting = false) }
            result.onSuccess {
                val suffix = if (current.hasTransparentBg) " (transparente)" else ""
                _events.emit(DetailEvent.Message("PNG salvo em Pictures/SpriteForge$suffix."))
            }.onFailure { err ->
                _events.emit(DetailEvent.Message(err.localizedMessage ?: "Erro ao exportar PNG.", isError = true))
            }
        }
    }

    fun sharePng(context: Context) {
        val current = asset.value ?: return
        viewModelScope.launch {
            val result = MediaExportHelper.createShareIntent(
                context = context,
                sourcePath = current.activeFilePath,
                title = current.title
            )
            result.onSuccess { intent ->
                _events.emit(DetailEvent.Share(intent))
            }.onFailure { err ->
                _events.emit(DetailEvent.Message(err.localizedMessage ?: "Erro ao compartilhar PNG.", isError = true))
            }
        }
    }

    fun deleteCurrentAsset() {
        val current = asset.value ?: return
        viewModelScope.launch {
            assetRepository.deleteAsset(current)
            _events.emit(DetailEvent.NavigateBack)
        }
    }

    companion object {
        fun provideFactory(
            assetId: Long,
            assetRepository: AssetRepository,
            aiRepository: AssetAiRepository,
            storageHelper: ImageStorageHelper
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AssetDetailViewModel(assetId, assetRepository, aiRepository, storageHelper)
            }
        }
    }
}
