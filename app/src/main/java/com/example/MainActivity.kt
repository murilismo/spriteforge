package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.CloudflareAiClient
import com.example.data.ai.CloudflareAssetAiRepository
import com.example.data.ai.CloudflareCredentialsStore
import com.example.data.local.AppDatabase
import com.example.data.local.AssetRepository
import com.example.data.media.ImageStorageHelper
import com.example.data.media.MediaExportHelper
import com.example.ui.detail.AssetDetailScreen
import com.example.ui.detail.AssetDetailViewModel
import com.example.ui.projects.ProjectsScreen
import com.example.ui.projects.ProjectsViewModel
import com.example.ui.settings.ApiSettingsDialog
import com.example.ui.studio.StudioScreen
import com.example.ui.studio.StudioViewModel
import com.example.ui.styles.StylesScreen
import com.example.ui.theme.SpriteForgeTheme
import kotlinx.coroutines.launch

private enum class TopTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    STUDIO(
        labelRes = R.string.nav_studio,
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_studio"
    ),
    PROJECTS(
        labelRes = R.string.nav_projects,
        selectedIcon = Icons.Rounded.Folder,
        unselectedIcon = Icons.Outlined.Folder,
        testTag = "nav_projects"
    ),
    STYLES(
        labelRes = R.string.nav_styles,
        selectedIcon = Icons.Rounded.Palette,
        unselectedIcon = Icons.Outlined.Palette,
        testTag = "nav_styles"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val storageHelper = ImageStorageHelper(applicationContext)
        val database = AppDatabase.getInstance(applicationContext)
        val assetRepository = AssetRepository(
            projectDao = database.projectDao(),
            assetDao = database.assetDao(),
            storageHelper = storageHelper
        )
        val credentialsStore = CloudflareCredentialsStore(applicationContext)
        val aiRepository = CloudflareAssetAiRepository(
            client = CloudflareAiClient(credentialsStore = credentialsStore),
            storageHelper = storageHelper
        )

        setContent {
            SpriteForgeTheme {
                SpriteForgeApp(
                    assetRepository = assetRepository,
                    aiRepository = aiRepository,
                    credentialsStore = credentialsStore,
                    storageHelper = storageHelper
                )
            }
        }
    }
}

@Composable
private fun SpriteForgeApp(
    assetRepository: AssetRepository,
    aiRepository: CloudflareAssetAiRepository,
    credentialsStore: CloudflareCredentialsStore,
    storageHelper: ImageStorageHelper
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val studioViewModel: StudioViewModel = viewModel(
        factory = StudioViewModel.provideFactory(assetRepository, aiRepository, storageHelper)
    )
    val projectsViewModel: ProjectsViewModel = viewModel(
        factory = ProjectsViewModel.provideFactory(assetRepository, storageHelper)
    )

    var currentTab by rememberSaveable { mutableStateOf(TopTab.STUDIO) }
    var selectedDetailAssetId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showApiSettings by rememberSaveable { mutableStateOf(false) }

    val credentialStatus by credentialsStore.status.collectAsStateWithLifecycle()
    val studioForm by studioViewModel.formState.collectAsStateWithLifecycle()
    val studioGenState by studioViewModel.generationState.collectAsStateWithLifecycle()
    val studioProjects by studioViewModel.projects.collectAsStateWithLifecycle()
    val projectsState by projectsViewModel.uiState.collectAsStateWithLifecycle()

    val showMessage: (String, Boolean) -> Unit = { msg, _ ->
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp
        val showNavChrome = selectedDetailAssetId == null

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            bottomBar = {
                if (showNavChrome && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        windowInsets = WindowInsets.navigationBars,
                        tonalElevation = 0.dp
                    ) {
                        TopTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(id = tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(id = tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showNavChrome && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        TopTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(id = tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(id = tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    val detailId = selectedDetailAssetId
                    if (detailId != null) {
                        val detailViewModel: AssetDetailViewModel = viewModel(
                            key = "detail_$detailId",
                            factory = AssetDetailViewModel.provideFactory(
                                assetId = detailId,
                                assetRepository = assetRepository,
                                aiRepository = aiRepository,
                                storageHelper = storageHelper
                            )
                        )
                        val asset by detailViewModel.asset.collectAsStateWithLifecycle()
                        val family by detailViewModel.family.collectAsStateWithLifecycle()
                        val detailProjects by detailViewModel.projects.collectAsStateWithLifecycle()
                        val editorState by detailViewModel.editorState.collectAsStateWithLifecycle()

                        AssetDetailScreen(
                            asset = asset,
                            family = family,
                            projects = detailProjects,
                            editorState = editorState,
                            viewModel = detailViewModel,
                            onBack = { selectedDetailAssetId = null },
                            onShowMessage = showMessage
                        )
                    } else {
                        when (currentTab) {
                            TopTab.STUDIO -> StudioScreen(
                                formState = studioForm,
                                generationState = studioGenState,
                                projects = studioProjects,
                                isAiConfigured = credentialStatus.isConfigured,
                                onSelectProject = studioViewModel::selectProject,
                                onCreateProject = studioViewModel::createQuickProject,
                                onSelectAssetType = studioViewModel::selectAssetType,
                                onUpdateDescription = studioViewModel::updateDescription,
                                onOptimizePrompt = studioViewModel::optimizeDescription,
                                onSelectStyle = studioViewModel::selectStyle,
                                onSelectAspect = studioViewModel::selectAspect,
                                onToggleSolidBackdrop = studioViewModel::setSolidBackdrop,
                                onSelectParallaxLayer = studioViewModel::selectParallaxLayer,
                                onGenerate = studioViewModel::generateAsset,
                                onCancelGeneration = studioViewModel::cancelGeneration,
                                onClearResult = studioViewModel::clearResult,
                                onOpenAssetDetail = { id -> selectedDetailAssetId = id },
                                onExportGeneratedAsset = { asset ->
                                    scope.launch {
                                        val res = MediaExportHelper.exportPngToGallery(
                                            context = context,
                                            sourcePath = asset.activeFilePath,
                                            displayName = asset.title
                                        )
                                        res.onSuccess {
                                            showMessage("PNG salvo em Pictures/SpriteForge.", false)
                                        }.onFailure { err ->
                                            showMessage(err.localizedMessage ?: "Erro ao exportar PNG.", true)
                                        }
                                    }
                                },
                                onAttachReference = { uri ->
                                    studioViewModel.attachReferenceImage(uri) { err ->
                                        showMessage(err, true)
                                    }
                                },
                                onClearReference = studioViewModel::clearReferenceImage,
                                onSelectReferenceMode = studioViewModel::selectReferenceMode,
                                onSelectEngine = studioViewModel::selectEngine,
                                onOpenSettings = { showApiSettings = true }
                            )

                            TopTab.PROJECTS -> ProjectsScreen(
                                uiState = projectsState,
                                onSelectProject = projectsViewModel::selectProject,
                                onSelectFilter = projectsViewModel::selectFilter,
                                onUpdateSearch = projectsViewModel::updateSearch,
                                onCreateProject = projectsViewModel::createProject,
                                onRenameProject = projectsViewModel::renameProject,
                                onDeleteProject = projectsViewModel::deleteProject,
                                onOpenAsset = { id -> selectedDetailAssetId = id },
                                onGoToStudio = { currentTab = TopTab.STUDIO },
                                onImportImage = { uri ->
                                    projectsViewModel.importImageFromUri(uri) { newId, err ->
                                        if (newId != null) {
                                            selectedDetailAssetId = newId
                                            showMessage("Imagem importada para o projeto!", false)
                                        } else {
                                            showMessage(err ?: "Falha ao importar imagem.", true)
                                        }
                                    }
                                }
                            )

                            TopTab.STYLES -> StylesScreen(
                                activeStyleId = studioForm.selectedStyleId,
                                onUseStyle = { styleId ->
                                    studioViewModel.selectStyle(styleId)
                                    currentTab = TopTab.STUDIO
                                    showMessage("Estilo aplicado no Estúdio.", false)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showApiSettings) {
            ApiSettingsDialog(
                status = credentialStatus,
                initialAccountId = credentialsStore.getLocalAccountId(),
                initialToken = credentialsStore.getLocalToken(),
                onSave = { accId, token ->
                    val res = credentialsStore.saveCredentials(accId, token)
                    res.onSuccess {
                        showMessage("Credenciais salvas com segurança no aparelho.", false)
                    }
                    res
                },
                onClearLocal = {
                    credentialsStore.clearLocalCredentials()
                },
                onTestConnection = { accId, token ->
                    aiRepository.verifyConnection(
                        accountIdOverride = accId,
                        apiTokenOverride = token
                    )
                },
                onDismiss = { showApiSettings = false }
            )
        }
    }
}
