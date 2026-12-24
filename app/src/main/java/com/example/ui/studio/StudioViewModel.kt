package com.example.ui.studio

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.AssetAiRepository
import com.example.data.local.AssetEntity
import com.example.data.local.AssetRepository
import com.example.data.local.ProjectWithCount
import com.example.data.media.ImageStorageHelper
import com.example.data.model.AspectPreset
import com.example.data.model.AssetType
import com.example.data.model.GenerationEngine
import com.example.data.model.ParallaxLayer
import com.example.data.model.ReferenceMode
import com.example.data.model.StyleCatalog
import com.example.data.model.StylePreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Loading(val elapsedSeconds: Int, val statusLabel: String) : GenerationUiState
    data class Success(val asset: AssetEntity) : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}

data class StudioFormState(
    val selectedProjectId: Long? = null,
    val assetType: AssetType = AssetType.CHARACTER_SPRITE,
    val description: String = "",
    val selectedStyleId: String = StyleCatalog.presets.first().id,
    val aspectPreset: AspectPreset = AspectPreset.SPRITE_512,
    val solidBackdropForCutout: Boolean = true,
    val parallaxLayer: ParallaxLayer = ParallaxLayer.FULL_SCENE,
    val isOptimizingPrompt: Boolean = false,
    val optimizeMessage: String? = null,
    val isOptimizeError: Boolean = false,
    val referenceBitmap: Bitmap? = null,
    val isLoadingReference: Boolean = false,
    val referenceMode: ReferenceMode = ReferenceMode.PRESERVE_IDENTITY,
    val engine: GenerationEngine = GenerationEngine.FAST_KLEIN_4B
) {
    val selectedStyle: StylePreset
        get() = StyleCatalog.byId(selectedStyleId)

    val estimatedTotalNeurons: Int
        get() = engine.estimateNeurons(
            width = aspectPreset.width,
            height = aspectPreset.height,
            hasReference = referenceBitmap != null
        )
}

class StudioViewModel(
    private val assetRepository: AssetRepository,
    private val aiRepository: AssetAiRepository,
    private val storageHelper: ImageStorageHelper
) : ViewModel() {

    val projects: StateFlow<List<ProjectWithCount>> = assetRepository.projects
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _formState = MutableStateFlow(StudioFormState())
    val formState: StateFlow<StudioFormState> = _formState.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val generationState: StateFlow<GenerationUiState> = _generationState.asStateFlow()

    val isAiConfigured: Boolean
        get() = aiRepository.isConfigured

    private var activeGenerationJob: Job? = null
    private var activeTimerJob: Job? = null

    init {
        viewModelScope.launch {
            val defaultId = assetRepository.ensureDefaultProject()
            _formState.update { state ->
                if (state.selectedProjectId == null) state.copy(selectedProjectId = defaultId) else state
            }
        }
        viewModelScope.launch {
            assetRepository.projects.collect { list ->
                if (list.isNotEmpty()) {
                    _formState.update { state ->
                        val stillExists = list.any { it.id == state.selectedProjectId }
                        if (!stillExists) state.copy(selectedProjectId = list.first().id) else state
                    }
                }
            }
        }
    }

    fun selectProject(projectId: Long) {
        _formState.update { it.copy(selectedProjectId = projectId) }
    }

    fun createQuickProject(name: String, genreTag: String) {
        viewModelScope.launch {
            val newId = assetRepository.createProject(name, genreTag)
            _formState.update { it.copy(selectedProjectId = newId) }
        }
    }

    fun selectAssetType(type: AssetType) {
        _formState.update { current ->
            val nextAspect = AspectPreset.forType(type).first()
            current.copy(
                assetType = type,
                aspectPreset = nextAspect,
                optimizeMessage = null
            )
        }
    }

    fun updateDescription(text: String) {
        _formState.update { it.copy(description = text, optimizeMessage = null, isOptimizeError = false) }
    }

    fun selectStyle(styleId: String) {
        _formState.update { it.copy(selectedStyleId = styleId) }
    }

    fun selectAspect(aspectPreset: AspectPreset) {
        _formState.update { it.copy(aspectPreset = aspectPreset) }
    }

    fun setSolidBackdrop(enabled: Boolean) {
        _formState.update { it.copy(solidBackdropForCutout = enabled) }
    }

    fun selectParallaxLayer(layer: ParallaxLayer) {
        _formState.update { it.copy(parallaxLayer = layer) }
    }

    fun applySuggestion(prompt: String) {
        _formState.update { it.copy(description = prompt, optimizeMessage = null, isOptimizeError = false) }
    }

    fun attachReferenceImage(uri: Uri, onError: (String) -> Unit) {
        viewModelScope.launch {
            _formState.update { it.copy(isLoadingReference = true) }
            val bmp = storageHelper.loadBitmapFromUri(uri, maxDimension = 1024)
            if (bmp != null) {
                _formState.update { it.copy(referenceBitmap = bmp, isLoadingReference = false) }
            } else {
                _formState.update { it.copy(isLoadingReference = false) }
                onError("Não foi possível carregar a imagem selecionada.")
            }
        }
    }

    fun clearReferenceImage() {
        _formState.update { it.copy(referenceBitmap = null, isLoadingReference = false) }
    }

    fun selectReferenceMode(mode: ReferenceMode) {
        _formState.update { it.copy(referenceMode = mode, optimizeMessage = null) }
    }

    fun selectEngine(engine: GenerationEngine) {
        _formState.update { it.copy(engine = engine) }
    }

    fun optimizeDescription() {
        val current = _formState.value
        val raw = current.description.trim()
        if (raw.isEmpty()) {
            _formState.update {
                it.copy(
                    optimizeMessage = "Escreva primeiro uma descrição curta do asset.",
                    isOptimizeError = true
                )
            }
            return
        }
        viewModelScope.launch {
            _formState.update {
                it.copy(isOptimizingPrompt = true, optimizeMessage = null, isOptimizeError = false)
            }
            val hasRef = current.referenceBitmap != null
            val result = aiRepository.optimizeDescription(
                rawDescription = raw,
                assetType = current.assetType,
                stylePreset = current.selectedStyle,
                parallaxLayer = if (current.assetType == AssetType.BACKGROUND_PARALLAX) current.parallaxLayer else null,
                hasReferenceImage = hasRef,
                referenceMode = current.referenceMode
            )
            result.onSuccess { optimized ->
                val okMsg = if (hasRef && current.referenceMode == ReferenceMode.PRESERVE_IDENTITY) {
                    "Instrução de edição otimizada mantendo a identidade da referência."
                } else {
                    "Descrição otimizada em inglês para máxima fidelidade no FLUX."
                }
                _formState.update {
                    it.copy(
                        description = optimized,
                        isOptimizingPrompt = false,
                        optimizeMessage = okMsg,
                        isOptimizeError = false
                    )
                }
            }.onFailure { err ->
                _formState.update {
                    it.copy(
                        isOptimizingPrompt = false,
                        optimizeMessage = err.localizedMessage ?: "Não foi possível otimizar agora.",
                        isOptimizeError = true
                    )
                }
            }
        }
    }

    fun generateAsset() {
        val current = _formState.value
        val desc = current.description.trim()
        if (desc.isEmpty()) {
            _generationState.value = GenerationUiState.Error(
                "Descreva o personagem ou cenário que você quer gerar."
            )
            return
        }

        cancelGeneration()
        val label = if (current.assetType == AssetType.CHARACTER_SPRITE) {
            "Forjando sprite 2D..."
        } else {
            "Compondo cenário parallax..."
        }

        _generationState.value = GenerationUiState.Loading(elapsedSeconds = 0, statusLabel = label)

        activeTimerJob = viewModelScope.launch {
            var seconds = 0
            while (true) {
                delay(1000L)
                seconds++
                val state = _generationState.value
                if (state is GenerationUiState.Loading) {
                    _generationState.value = state.copy(elapsedSeconds = seconds)
                } else {
                    break
                }
            }
        }

        activeGenerationJob = viewModelScope.launch {
            try {
                val targetProjectId = current.selectedProjectId ?: assetRepository.ensureDefaultProject()
                val result = aiRepository.generateAsset(
                    description = desc,
                    assetType = current.assetType,
                    stylePreset = current.selectedStyle,
                    aspectPreset = current.aspectPreset,
                    solidBackdropForCutout = current.solidBackdropForCutout,
                    parallaxLayer = if (current.assetType == AssetType.BACKGROUND_PARALLAX) current.parallaxLayer else null,
                    referenceBitmap = current.referenceBitmap,
                    referenceMode = current.referenceMode,
                    engine = current.engine
                )
                result.onSuccess { generated ->
                    val prefix = if (current.assetType == AssetType.CHARACTER_SPRITE) "sprite" else "parallax"
                    val filePath = storageHelper.savePng(generated.bitmap, prefix = prefix)
                    val title = desc.split(Regex("\\s+")).take(5).joinToString(" ").replaceFirstChar {
                        it.uppercase()
                    }.take(42)

                    val entity = AssetEntity(
                        projectId = targetProjectId,
                        title = title.ifBlank { "Asset 2D" },
                        prompt = desc,
                        finalPromptEn = generated.finalPromptEn,
                        refinedInstruction = if (current.referenceBitmap != null) {
                            "Gerado a partir de imagem importada"
                        } else null,
                        assetType = current.assetType.storageValue,
                        stylePresetId = current.selectedStyleId,
                        aspectPresetId = current.aspectPreset.id,
                        width = generated.bitmap.width,
                        height = generated.bitmap.height,
                        parallaxLayer = if (current.assetType == AssetType.BACKGROUND_PARALLAX) {
                            current.parallaxLayer.storageValue
                        } else null,
                        originalFilePath = filePath
                    )
                    val newId = assetRepository.insertAsset(entity)
                    _generationState.value = GenerationUiState.Success(entity.copy(id = newId))
                }.onFailure { err ->
                    _generationState.value = GenerationUiState.Error(
                        err.localizedMessage ?: "Falha ao gerar o asset."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                activeTimerJob?.cancel()
            }
        }
    }

    fun cancelGeneration() {
        activeTimerJob?.cancel()
        activeGenerationJob?.cancel()
        activeTimerJob = null
        activeGenerationJob = null
        if (_generationState.value is GenerationUiState.Loading) {
            _generationState.value = GenerationUiState.Idle
        }
    }

    fun clearResult() {
        if (_generationState.value !is GenerationUiState.Loading) {
            _generationState.value = GenerationUiState.Idle
        }
    }

    companion object {
        fun provideFactory(
            assetRepository: AssetRepository,
            aiRepository: AssetAiRepository,
            storageHelper: ImageStorageHelper
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                StudioViewModel(assetRepository, aiRepository, storageHelper)
            }
        }
    }
}
