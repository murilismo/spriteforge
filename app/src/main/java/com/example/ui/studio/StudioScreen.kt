package com.example.ui.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AssetEntity
import com.example.data.local.ProjectWithCount
import com.example.data.model.AspectPreset
import com.example.data.model.AssetType
import com.example.data.model.GenerationEngine
import com.example.data.model.ParallaxLayer
import com.example.data.model.PromptIdeas
import com.example.data.model.ReferenceMode
import com.example.data.model.StyleCatalog
import com.example.data.model.StylePreset
import com.example.ui.components.CheckerboardBackground
import com.example.ui.components.CredentialStatusBanner
import com.example.ui.components.ErrorCallout
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioTag
import com.example.ui.components.SynthesisLoadingCard
import com.example.ui.theme.StudioTheme
import java.io.File

@Composable
fun StudioScreen(
    formState: StudioFormState,
    generationState: GenerationUiState,
    projects: List<ProjectWithCount>,
    isAiConfigured: Boolean,
    onSelectProject: (Long) -> Unit,
    onCreateProject: (String, String) -> Unit,
    onSelectAssetType: (AssetType) -> Unit,
    onUpdateDescription: (String) -> Unit,
    onOptimizePrompt: () -> Unit,
    onSelectStyle: (String) -> Unit,
    onSelectAspect: (AspectPreset) -> Unit,
    onToggleSolidBackdrop: (Boolean) -> Unit,
    onSelectParallaxLayer: (ParallaxLayer) -> Unit,
    onGenerate: () -> Unit,
    onCancelGeneration: () -> Unit,
    onClearResult: () -> Unit,
    onOpenAssetDetail: (Long) -> Unit,
    onExportGeneratedAsset: (AssetEntity) -> Unit,
    onAttachReference: (Uri) -> Unit,
    onClearReference: () -> Unit,
    onSelectReferenceMode: (ReferenceMode) -> Unit = {},
    onSelectEngine: (GenerationEngine) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showProjectPicker by remember { mutableStateOf(false) }
    var showCreateProject by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttachReference(uri)
        }
    }

    val activeProject = projects.firstOrNull { it.id == formState.selectedProjectId }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "hero") {
                StudioHeroCard(
                    activeProjectName = activeProject?.name ?: "Meu Primeiro Jogo",
                    isAiConfigured = isAiConfigured,
                    onProjectClick = { showProjectPicker = true },
                    onSettingsClick = onOpenSettings
                )
            }

            if (!isAiConfigured) {
                item(key = "secrets_banner") {
                    CredentialStatusBanner(onConfigureClick = onOpenSettings)
                }
            }

            item(key = "asset_type") {
                AssetTypeSegmentedControl(
                    selected = formState.assetType,
                    onSelect = onSelectAssetType
                )
            }

            item(key = "prompt_box") {
                val isIdentityEdit = formState.referenceBitmap != null &&
                    formState.referenceMode == ReferenceMode.PRESERVE_IDENTITY
                PromptInputCard(
                    description = formState.description,
                    assetType = formState.assetType,
                    isIdentityEdit = isIdentityEdit,
                    isOptimizing = formState.isOptimizingPrompt,
                    optimizeMessage = formState.optimizeMessage,
                    isOptimizeError = formState.isOptimizeError,
                    onUpdateDescription = onUpdateDescription,
                    onOptimize = onOptimizePrompt
                )
            }

            item(key = "reference_image") {
                ReferenceImageCard(
                    bitmap = formState.referenceBitmap,
                    isLoading = formState.isLoadingReference,
                    referenceMode = formState.referenceMode,
                    onSelectMode = onSelectReferenceMode,
                    onPickImage = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onClear = onClearReference
                )
            }

            item(key = "style_presets") {
                val bypassedByIdentity = formState.referenceBitmap != null &&
                    formState.referenceMode == ReferenceMode.PRESERVE_IDENTITY
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "ESTILO ARTÍSTICO",
                        trailing = {
                            if (bypassedByIdentity) {
                                StudioTag(
                                    text = "IGNORADO · IDENTIDADE",
                                    accentColor = MaterialTheme.colorScheme.secondary
                                )
                            } else {
                                StudioTag(
                                    text = formState.selectedStyle.chipTag,
                                    accentColor = Color(formState.selectedStyle.accentHex)
                                )
                            }
                        }
                    )
                    if (bypassedByIdentity) {
                        Text(
                            text = "Desativado para não alterar cores, rosto ou texturas da referência. Mude para \"Reestilizar\" se quiser aplicar um preset.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(StyleCatalog.presets, key = { it.id }) { preset ->
                            StylePresetChipCard(
                                preset = preset,
                                selected = !bypassedByIdentity && preset.id == formState.selectedStyleId,
                                enabled = !bypassedByIdentity,
                                onClick = { onSelectStyle(preset.id) }
                            )
                        }
                    }
                }
            }

            item(key = "framing_options") {
                FramingOptionsCard(
                    formState = formState,
                    onSelectEngine = onSelectEngine,
                    onSelectAspect = onSelectAspect,
                    onToggleSolidBackdrop = onToggleSolidBackdrop,
                    onSelectParallaxLayer = onSelectParallaxLayer
                )
            }

            item(key = "generate_cta") {
                val isLoading = generationState is GenerationUiState.Loading
                Button(
                    onClick = onGenerate,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("generate_asset_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Sintetizando asset...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        val modelShort = if (formState.engine == GenerationEngine.PRECISION_KLEIN_9B) "9B" else "4B"
                        val ctaText = when {
                            formState.referenceBitmap != null && formState.referenceMode == ReferenceMode.PRESERVE_IDENTITY ->
                                "Editar pose · $modelShort (~${formState.estimatedTotalNeurons}N)"
                            formState.referenceBitmap != null ->
                                "Reestilizar · $modelShort (~${formState.estimatedTotalNeurons}N)"
                            else ->
                                "Gerar Asset · $modelShort (~${formState.estimatedTotalNeurons}N)"
                        }
                        Text(
                            text = ctaText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item(key = "result_area") {
                AnimatedVisibility(
                    visible = generationState !is GenerationUiState.Idle,
                    enter = fadeIn(spring()),
                    exit = fadeOut(spring())
                ) {
                    when (generationState) {
                        is GenerationUiState.Loading -> {
                            SynthesisLoadingCard(
                                elapsedSeconds = generationState.elapsedSeconds,
                                statusLabel = generationState.statusLabel,
                                onCancel = onCancelGeneration
                            )
                        }

                        is GenerationUiState.Error -> {
                            ErrorCallout(
                                message = generationState.message,
                                onRetry = onGenerate
                            )
                        }

                        is GenerationUiState.Success -> {
                            GeneratedResultCard(
                                asset = generationState.asset,
                                onOpenDetail = { onOpenAssetDetail(generationState.asset.id) },
                                onExport = { onExportGeneratedAsset(generationState.asset) },
                                onNew = onClearResult
                            )
                        }

                        GenerationUiState.Idle -> Unit
                    }
                }
            }
        }
    }

    if (showProjectPicker) {
        ProjectPickerDialog(
            projects = projects,
            selectedProjectId = formState.selectedProjectId,
            onSelect = {
                onSelectProject(it)
                showProjectPicker = false
            },
            onCreateNew = {
                showProjectPicker = false
                showCreateProject = true
            },
            onDismiss = { showProjectPicker = false }
        )
    }

    if (showCreateProject) {
        CreateProjectDialog(
            onConfirm = { name, genre ->
                onCreateProject(name, genre)
                showCreateProject = false
            },
            onDismiss = { showCreateProject = false }
        )
    }
}

@Composable
private fun StudioHeroCard(
    activeProjectName: String,
    isAiConfigured: Boolean,
    onProjectClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, StudioTheme.extras.border)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero),
                contentDescription = stringResource(id = R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.app_icon_spriteforge),
                            contentDescription = stringResource(id = R.string.cd_app_logo),
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = "SpriteForge",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = onProjectClick,
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("studio_project_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = activeProjectName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 96.dp)
                                )
                            }
                        }
                        Box(contentAlignment = Alignment.TopEnd) {
                            IconButton(
                                onClick = onSettingsClick,
                                modifier = Modifier.testTag("studio_settings_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Settings,
                                        contentDescription = stringResource(id = R.string.cd_open_settings),
                                        tint = if (isAiConfigured) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (!isAiConfigured) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 8.dp, end = 8.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Estúdio de Assets 2D",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "FLUX.2 Klein 4B · Cota diária grátis Cloudflare",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AssetTypeSegmentedControl(
    selected: AssetType,
    onSelect: (AssetType) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StudioTheme.extras.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AssetType.entries.forEach { type ->
                val isSelected = selected == type
                val icon = if (type == AssetType.CHARACTER_SPRITE) {
                    Icons.Rounded.Person
                } else {
                    Icons.Rounded.Landscape
                }
                Surface(
                    onClick = { onSelect(type) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    border = if (isSelected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    } else null,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("type_${type.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (type == AssetType.CHARACTER_SPRITE) "Sprite 2D" else "Parallax",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PromptInputCard(
    description: String,
    assetType: AssetType,
    isIdentityEdit: Boolean,
    isOptimizing: Boolean,
    optimizeMessage: String?,
    isOptimizeError: Boolean,
    onUpdateDescription: (String) -> Unit,
    onOptimize: () -> Unit
) {
    val suggestions = when {
        isIdentityEdit && assetType == AssetType.CHARACTER_SPRITE -> PromptIdeas.poseSuggestions
        assetType == AssetType.CHARACTER_SPRITE -> PromptIdeas.spriteSuggestions
        else -> PromptIdeas.parallaxSuggestions
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, StudioTheme.extras.border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader(
                title = if (isIdentityEdit) "O QUE ALTERAR NA REFERÊNCIA" else "DESCRIÇÃO DO ASSET",
                trailing = {
                    Surface(
                        onClick = { if (!isOptimizing) onOptimize() },
                        shape = RoundedCornerShape(10.dp),
                        color = StudioTheme.extras.violetSoft,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("optimize_prompt_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isOptimizing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = stringResource(id = R.string.cd_optimize_prompt),
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = "Otimizar EN",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            )

            OutlinedTextField(
                value = description,
                onValueChange = onUpdateDescription,
                placeholder = {
                    Text(
                        text = when {
                            isIdentityEdit -> "Ex.: Agachado em postura furtiva, mantendo o mesmo frasco nas mãos"
                            assetType == AssetType.CHARACTER_SPRITE ->
                                "Ex.: Guerreira elfa com armadura de cristal e espada luminosa"
                            else ->
                                "Ex.: Floresta de ruínas antigas ao pôr do sol com névoa dourada"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioTheme.extras.textTertiary
                    )
                },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = StudioTheme.extras.borderSoft,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prompt_input")
            )

            if (!optimizeMessage.isNullOrBlank()) {
                Text(
                    text = optimizeMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isOptimizeError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.secondary
                    }
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(suggestions) { idea ->
                    Surface(
                        onClick = { onUpdateDescription(idea) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(0.5.dp, StudioTheme.extras.border),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = idea,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 210.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StylePresetChipCard(
    preset: StylePreset,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val accent = Color(preset.accentHex)
    val secondary = Color(preset.secondaryHex)
    val cardAlpha = if (enabled) 1f else 0.48f
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = cardAlpha),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else StudioTheme.extras.borderSoft.copy(alpha = cardAlpha)
        ),
        modifier = Modifier
            .width(142.dp)
            .heightIn(min = 84.dp)
            .testTag("style_card_${preset.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.horizontalGradient(listOf(accent, secondary)))
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
            Text(
                text = preset.namePt,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.subtitlePt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FramingOptionsCard(
    formState: StudioFormState,
    onSelectEngine: (GenerationEngine) -> Unit,
    onSelectAspect: (AspectPreset) -> Unit,
    onToggleSolidBackdrop: (Boolean) -> Unit,
    onSelectParallaxLayer: (ParallaxLayer) -> Unit
) {
    val aspects = remember(formState.assetType) { AspectPreset.forType(formState.assetType) }
    val hasRef = formState.referenceBitmap != null

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, StudioTheme.extras.border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(title = "MOTOR IA E QUALIDADE")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GenerationEngine.entries.forEach { engineOption ->
                    val selected = formState.engine == engineOption
                    val cost = engineOption.estimateNeurons(
                        width = formState.aspectPreset.width,
                        height = formState.aspectPreset.height,
                        hasReference = hasRef
                    )
                    Surface(
                        onClick = { onSelectEngine(engineOption) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else StudioTheme.extras.borderSoft
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .testTag("engine_chip_${engineOption.name}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = engineOption.shortLabelPt,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "~${cost}N nesta saída",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Text(
                text = formState.engine.descriptionPt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionHeader(title = "ENQUADRAMENTO E FORMATO")

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(aspects, key = { it.id }) { preset ->
                    val selected = formState.aspectPreset == preset
                    val cost = formState.engine.estimateNeurons(preset.width, preset.height, hasRef)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectAspect(preset) },
                        label = {
                            Text(
                                text = "${preset.label} · ~${cost}N",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = StudioTheme.extras.borderSoft,
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            if (hasRef && formState.assetType == AssetType.CHARACTER_SPRITE && formState.aspectPreset == AspectPreset.SPRITE_PORTRAIT) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioTheme.extras.amberSoft,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Dica: para poses agachadas ou de ataque, prefira 1:1 para dar espaço horizontal às pernas dobradas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            if (formState.assetType == AssetType.CHARACTER_SPRITE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .clickable { onToggleSolidBackdrop(!formState.solidBackdropForCutout) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fundo sólido para recorte",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Facilita remover o fundo para PNG transparente",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = formState.solidBackdropForCutout,
                        onCheckedChange = onToggleSolidBackdrop,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Camada de parallax",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ParallaxLayer.entries, key = { it.name }) { layer ->
                            val selected = formState.parallaxLayer == layer
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectParallaxLayer(layer) },
                                label = { Text(layer.labelPt, style = MaterialTheme.typography.bodySmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioTheme.extras.amberSoft,
                                    selectedLabelColor = MaterialTheme.colorScheme.tertiary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = StudioTheme.extras.borderSoft,
                                    selectedBorderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneratedResultCard(
    asset: AssetEntity,
    onOpenDetail: () -> Unit,
    onExport: () -> Unit,
    onNew: () -> Unit
) {
    val style = StyleCatalog.byId(asset.stylePresetId)
    val ratio = (asset.width.toFloat() / asset.height.coerceAtLeast(1)).coerceIn(0.65f, 1.85f)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("generated_result_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = asset.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${asset.width}×${asset.height}px · Salvo no projeto",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                StudioTag(text = style.chipTag, accentColor = Color(style.accentHex))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenDetail),
                contentAlignment = Alignment.Center
            ) {
                CheckerboardBackground(modifier = Modifier.fillMaxSize())
                AsyncImage(
                    model = File(asset.activeFilePath),
                    contentDescription = stringResource(id = R.string.cd_asset_preview),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenDetail,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_generated_detail_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCut,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Recortar / Variar")
                }
                OutlinedButton(
                    onClick = onExport,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("quick_export_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = stringResource(id = R.string.cd_export_png),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onNew) {
                    Text("Limpar prévia")
                }
                TextButton(onClick = onOpenDetail) {
                    Text("Abrir detalhes")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectPickerDialog(
    projects: List<ProjectWithCount>,
    selectedProjectId: Long?,
    onSelect: (Long) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Projeto ativo", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                projects.forEach { proj ->
                    val selected = proj.id == selectedProjectId
                    Surface(
                        onClick = { onSelect(proj.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else StudioTheme.extras.borderSoft
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = proj.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${proj.genreTag} · ${proj.assetCount} assets",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onCreateNew) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Novo Projeto")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}

@Composable
fun CreateProjectDialog(
    initialName: String = "",
    initialGenre: String = "RPG / Aventura",
    confirmLabel: String = "Criar",
    title: String = "Novo projeto de jogo",
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var genre by remember { mutableStateOf(initialGenre) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome do jogo / pasta") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_name_input")
                )
                OutlinedTextField(
                    value = genre,
                    onValueChange = { genre = it },
                    label = { Text("Gênero (opcional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, genre) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_project_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun ReferenceImageCard(
    bitmap: android.graphics.Bitmap?,
    isLoading: Boolean,
    referenceMode: ReferenceMode,
    onSelectMode: (ReferenceMode) -> Unit,
    onPickImage: () -> Unit,
    onClear: () -> Unit
) {
    val secondary = MaterialTheme.colorScheme.secondary
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reference_image_card"),
        shape = RoundedCornerShape(18.dp),
        color = if (bitmap != null) {
            StudioTheme.extras.violetSoft.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (bitmap != null) secondary.copy(alpha = 0.6f) else StudioTheme.extras.border
        )
    ) {
        if (bitmap == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isLoading, onClick = onPickImage)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .testTag("pick_reference_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioTheme.extras.violetSoft,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = secondary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = stringResource(id = R.string.cd_import_image),
                                tint = secondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Importar imagem de referência",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Use um sprite para mudar pose ou reestilizar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StudioTag(text = "IMG→IMG", accentColor = secondary)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        CheckerboardBackground(modifier = Modifier.fillMaxSize(), cellSize = 6.dp)
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = stringResource(id = R.string.cd_asset_preview),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StudioTag(text = "IMG→IMG ATIVO", accentColor = secondary)
                        Text(
                            text = "${bitmap.width}×${bitmap.height}px · Referência ativa",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onPickImage,
                        modifier = Modifier.testTag("replace_reference_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = stringResource(id = R.string.cd_replace_reference),
                            tint = secondary
                        )
                    }
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.testTag("remove_reference_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(id = R.string.cd_remove_reference),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReferenceMode.entries.forEach { mode ->
                        val selected = referenceMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectMode(mode) },
                            label = {
                                Text(
                                    text = mode.labelPt,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = StudioTheme.extras.borderSoft,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ref_mode_${mode.name}")
                        )
                    }
                }
                Text(
                    text = referenceMode.helperPt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
