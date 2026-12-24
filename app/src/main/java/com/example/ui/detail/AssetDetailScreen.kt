package com.example.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AssetEntity
import com.example.data.local.ProjectWithCount
import com.example.data.model.AspectPreset
import com.example.data.model.AssetType
import com.example.data.model.ParallaxLayer
import com.example.data.model.PreviewBackdrop
import com.example.data.model.StyleCatalog
import com.example.ui.components.CheckerboardBackground
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioTag
import com.example.ui.theme.StudioTheme
import java.io.File

@Composable
fun AssetDetailScreen(
    asset: AssetEntity?,
    family: List<AssetEntity>,
    projects: List<ProjectWithCount>,
    editorState: EditorUiState,
    viewModel: AssetDetailViewModel,
    onBack: () -> Unit,
    onShowMessage: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showRenameDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DetailEvent.Message -> onShowMessage(event.text, event.isError)
                is DetailEvent.Share -> {
                    val chooser = android.content.Intent.createChooser(event.intent, "Compartilhar PNG")
                    context.startActivity(chooser)
                }
                is DetailEvent.OpenAsset -> viewModel.switchToAsset(event.assetId)
                DetailEvent.NavigateBack -> onBack()
            }
        }
    }

    if (asset == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    val style = StyleCatalog.byId(asset.stylePresetId)
    val projectName = projects.firstOrNull { it.id == asset.projectId }?.name ?: "Projeto"
    val ratio = (asset.width.toFloat() / asset.height.coerceAtLeast(1)).coerceIn(0.68f, 1.85f)

    var scale by remember(asset.id) { mutableFloatStateOf(1f) }
    var offset by remember(asset.id) { mutableStateOf(Offset.Zero) }

    Column(modifier = modifier.fillMaxSize()) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("detail_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(id = R.string.cd_back)
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { showRenameDialog = true }
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = asset.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$projectName · ${asset.width}×${asset.height}px",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { showRenameDialog = true }) {
                Icon(Icons.Rounded.Edit, contentDescription = "Renomear")
            }
            IconButton(onClick = { showMoveDialog = true }) {
                Icon(
                    Icons.Rounded.DriveFileMove,
                    contentDescription = stringResource(id = R.string.cd_move_project)
                )
            }
            IconButton(onClick = { viewModel.sharePng(context) }) {
                Icon(
                    Icons.Rounded.Share,
                    contentDescription = stringResource(id = R.string.cd_share_png)
                )
            }
            IconButton(onClick = { showDeleteDialog = true }) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = stringResource(id = R.string.cd_delete_asset),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Interactive Zoomable Stage
                item(key = "stage") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, StudioTheme.extras.border)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(ratio)
                                .clip(RoundedCornerShape(22.dp))
                                .pointerInput(asset.id) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                        scale = nextScale
                                        offset = if (nextScale > 1.01f) {
                                            offset + pan
                                        } else {
                                            Offset.Zero
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            CheckerboardBackground(
                                backdrop = editorState.backdrop,
                                cellSize = 12.dp,
                                modifier = Modifier.fillMaxSize()
                            )

                            val previewBmp = editorState.previewBitmap
                            if (editorState.isCutoutPanelOpen && editorState.showCutoutPreview && previewBmp != null) {
                                Image(
                                    bitmap = previewBmp.asImageBitmap(),
                                    contentDescription = stringResource(id = R.string.cd_asset_preview),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            scaleX = scale,
                                            scaleY = scale,
                                            translationX = offset.x,
                                            translationY = offset.y
                                        )
                                )
                            } else {
                                val displayPath = if (editorState.isCutoutPanelOpen && !editorState.showCutoutPreview) {
                                    asset.originalFilePath
                                } else {
                                    asset.activeFilePath
                                }
                                AsyncImage(
                                    model = File(displayPath),
                                    contentDescription = stringResource(id = R.string.cd_asset_preview),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            scaleX = scale,
                                            scaleY = scale,
                                            translationX = offset.x,
                                            translationY = offset.y
                                        )
                                )
                            }

                            // Top overlay badges
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StudioTag(
                                    text = style.chipTag,
                                    accentColor = Color(style.accentHex),
                                    containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.85f)
                                )
                                if (asset.hasTransparentBg) {
                                    StudioTag(
                                        text = "PNG-α",
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.85f)
                                    )
                                }
                                if (asset.parentAssetId != null) {
                                    StudioTag(
                                        text = "VARIAÇÃO",
                                        accentColor = MaterialTheme.colorScheme.secondary,
                                        containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.85f)
                                    )
                                }
                            }

                            if (scale > 1.05f) {
                                Surface(
                                    onClick = {
                                        scale = 1f
                                        offset = Offset.Zero
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.RestartAlt,
                                            contentDescription = "Resetar zoom",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text("${(scale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                // Backdrop Switcher
                item(key = "backdrops") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PreviewBackdrop.entries, key = { it.name }) { mode ->
                            val selected = editorState.backdrop == mode
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.selectBackdrop(mode) },
                                label = { Text(mode.labelPt, style = MaterialTheme.typography.bodySmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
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
                }

                // Primary Actions Row
                item(key = "primary_actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { viewModel.toggleCutoutPanel() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (editorState.isCutoutPanelOpen) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                contentColor = if (editorState.isCutoutPanelOpen) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onPrimary
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("toggle_cutout_button")
                        ) {
                            Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (asset.hasTransparentBg) "Ajustar fundo" else "Remover fundo")
                        }

                        OutlinedButton(
                            onClick = { viewModel.exportPng(context) },
                            enabled = !editorState.isExporting,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("export_png_button")
                        ) {
                            if (editorState.isExporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Exportar PNG")
                            }
                        }
                    }
                }

                // Original vs Transparent switch when cutout already saved
                if (!asset.processedFilePath.isNullOrBlank() && !editorState.isCutoutPanelOpen) {
                    item(key = "orig_toggle") {
                        OutlinedButton(
                            onClick = { viewModel.toggleOriginalVsCutout() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                if (asset.hasTransparentBg) {
                                    "Exibindo versão transparente · Tocar para ver original"
                                } else {
                                    "Exibindo original · Tocar para ativar recorte transparente"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                // Expandable Cutout Editor
                item(key = "cutout_panel") {
                    androidx.compose.animation.AnimatedVisibility(visible = editorState.isCutoutPanelOpen) {
                        CutoutEditorCard(
                            editorState = editorState,
                            onSelectMode = viewModel::selectBgMode,
                            onToleranceChange = viewModel::updateTolerance,
                            onFeatherChange = viewModel::updateFeather,
                            onTogglePreviewOriginal = viewModel::toggleShowCutoutPreview,
                            onSaveCutout = viewModel::saveCutout,
                            onClose = viewModel::toggleCutoutPanel
                        )
                    }
                }

                // Variation / Image-to-Image Card
                item(key = "variation_card") {
                    VariationCard(
                        instruction = editorState.variationInstruction,
                        referenceMode = editorState.variationMode,
                        engine = editorState.variationEngine,
                        aspectPreset = AspectPreset.byId(asset.aspectPresetId),
                        variationState = editorState.variationState,
                        onInstructionChange = viewModel::updateVariationInstruction,
                        onSelectMode = viewModel::selectVariationMode,
                        onSelectEngine = viewModel::selectVariationEngine,
                        onGenerate = viewModel::generateVariation,
                        onCancel = viewModel::cancelVariation
                    )
                }

                // Family Strip (Original + Variations)
                if (family.size > 1) {
                    item(key = "family_strip") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(title = "LINHAGEM E VARIAÇÕES (${family.size})")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(family, key = { it.id }) { member ->
                                    val active = member.id == asset.id
                                    Surface(
                                        onClick = { viewModel.switchToAsset(member.id) },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            width = if (active) 2.dp else 1.dp,
                                            color = if (active) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                StudioTheme.extras.borderSoft
                                            }
                                        ),
                                        modifier = Modifier.size(84.dp)
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            CheckerboardBackground(modifier = Modifier.fillMaxSize(), cellSize = 6.dp)
                                            AsyncImage(
                                                model = File(member.activeFilePath),
                                                contentDescription = member.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            if (member.parentAssetId == null) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.8f),
                                                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "ORIG",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Prompt Metadata Card
                item(key = "meta_card") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, StudioTheme.extras.borderSoft)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SectionHeader(title = "DETALHES TÉCNICOS")
                            val typeLabel = AssetType.fromStorage(asset.assetType).labelPt
                            val layerLabel = asset.parallaxLayer?.let { " · ${ParallaxLayer.fromStorage(it).labelPt}" }.orEmpty()
                            Text(
                                text = "$typeLabel$layerLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Descrição: ${asset.prompt}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!asset.refinedInstruction.isNullOrBlank()) {
                                Text(
                                    text = "Variação: ${asset.refinedInstruction}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Prompt enviado ao FLUX.2: ${asset.finalPromptEn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioTheme.extras.textTertiary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        RenameAssetDialog(
            currentTitle = asset.title,
            onConfirm = {
                viewModel.renameAsset(it)
                showRenameDialog = false
            },
            onDismiss = { showRenameDialog = false }
        )
    }

    if (showMoveDialog) {
        MoveProjectDialog(
            projects = projects,
            currentProjectId = asset.projectId,
            onSelect = { viewModel.moveToProject(it) },
            onDismiss = { showMoveDialog = false }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Excluir asset?") },
            text = {
                Text(
                    "O arquivo PNG local (e eventual versão transparente) será apagado permanentemente.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteCurrentAsset()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Excluir", color = MaterialTheme.colorScheme.onError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancelar") }
            }
        )
    }
}
