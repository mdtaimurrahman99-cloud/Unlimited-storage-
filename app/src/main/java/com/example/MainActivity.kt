package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.TelefyDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.repository.TelefyRepository
import com.example.ui.screens.ActivityBottomSheet
import com.example.ui.screens.CollageMakerDialog
import com.example.ui.screens.DriveScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.MediaPreviewModal
import com.example.ui.screens.MemoryStoryModal
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StorageUsageSheet
import com.example.ui.screens.TransferQueueBottomSheet
import com.example.ui.screens.VaultScreen
import java.util.Locale
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.PhotosBlue
import com.example.ui.theme.PhotosGreen
import com.example.ui.theme.PhotosRed
import com.example.ui.theme.PhotosYellow
import com.example.ui.theme.TelefyCloudTheme
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appContext = applicationContext
            val viewModel: TelefyViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        val prefs = AppPreferences(appContext)
                        val roomDb = TelefyDatabase.getInstance(appContext)
                        val repository = TelefyRepository(appContext, roomDb.telefyDao(), prefs)
                        TelefyViewModel(
                            appContext = appContext,
                            repository = repository
                        )
                    }
                }
            )
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val baseContext = LocalContext.current
            val localizedContext = remember(state.settings.appLanguage, baseContext) {
                when (state.settings.appLanguage) {
                    "en", "bn" -> {
                        val locale = Locale.forLanguageTag(state.settings.appLanguage)
                        val config = Configuration(baseContext.resources.configuration)
                        config.setLocale(locale)
                        baseContext.createConfigurationContext(config)
                    }
                    else -> baseContext
                }
            }

            CompositionLocalProvider(LocalContext provides localizedContext) {
                TelefyCloudTheme(darkTheme = state.settings.isDarkTheme) {
                    TelefyRootApp(
                        state = state,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

@Composable
fun TelefyRootApp(
    state: TelefyUiState,
    viewModel: TelefyViewModel
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingExportFile by remember { mutableStateOf<DisplayFile?>(null) }
    var sidebarCollapsed by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Graceful handling: notifications stay optional if denied */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onAppResumed()
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    BackHandler(
        enabled = state.isGalleryMultiSelectActive ||
            state.isMultiSelectActive ||
            (state.currentTab == MainTab.DRIVE && (state.currentFolderId != null || state.driveFilter != com.example.ui.viewmodel.DriveFilter.ALL)) ||
            state.currentTab != MainTab.GALLERY
    ) {
        if (!viewModel.navigateUpOneFolder()) {
            viewModel.selectTab(MainTab.GALLERY)
        }
    }

    val driveUploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) viewModel.uploadFiles(uris, toVault = false)
    }

    val vaultUploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) viewModel.uploadFiles(uris, toVault = true)
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) viewModel.uploadFiles(uris, toVault = false)
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { destUri: Uri? ->
        val file = pendingExportFile
        pendingExportFile = null
        if (destUri != null && file != null) {
            viewModel.exportFileToUri(file, destUri)
        }
    }

    val exportIndexLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { destUri: Uri? ->
        if (destUri != null) viewModel.exportBackupIndexToUri(destUri)
    }

    val importIndexLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { srcUri: Uri? ->
        if (srcUri != null) viewModel.importBackupIndexFromUri(srcUri)
    }

    val exportLogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { destUri: Uri? ->
        if (destUri != null) viewModel.exportActivityLogsToUri(destUri)
    }

    val watchFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.addWatchedFolder(treeUri.toString())
        }
    }

    val launchExportFile: (DisplayFile) -> Unit = { file ->
        pendingExportFile = file
        exportFileLauncher.launch(file.displayName)
    }

    LiquidGlassBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWideScreen) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        header = {
                            IconButton(onClick = { sidebarCollapsed = !sidebarCollapsed }) {
                                Icon(Icons.Rounded.Menu, contentDescription = "Toggle sidebar")
                            }
                        }
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = state.currentTab == tab
                            val labelText = localizedTabLabel(tab)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    TabNavIcon(tab = tab, label = labelText, selected = selected)
                                },
                                label = if (!sidebarCollapsed) {
                                    { Text(labelText, maxLines = 1) }
                                } else null
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        GooglePhotosTopBar(
                            state = state,
                            onAddPhotos = {
                                galleryPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            onOpenActivity = {
                                if (state.activeTransferCount > 0) viewModel.setShowTransferSheet(true)
                                else viewModel.setShowActivitySheet(true)
                            },
                            onToggleTheme = { viewModel.toggleDarkTheme(!state.settings.isDarkTheme) },
                            onOpenConnection = { viewModel.selectTab(MainTab.SETTINGS) }
                        )
                    },
                    bottomBar = {
                        if (!isWideScreen) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                tonalElevation = 0.dp
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = state.currentTab == tab
                                    val labelText = localizedTabLabel(tab)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = {
                                            TabNavIcon(tab = tab, label = labelText, selected = selected)
                                        },
                                        label = {
                                            Text(
                                                text = labelText,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (state.currentTab) {
                            MainTab.GALLERY -> GalleryScreen(
                                state = state,
                                viewModel = viewModel,
                                onPickGalleryMedia = {
                                    galleryPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onExportFile = launchExportFile
                            )
                            MainTab.DRIVE -> DriveScreen(
                                state = state,
                                viewModel = viewModel,
                                onPickUploadFiles = { driveUploadLauncher.launch(arrayOf("*/*")) },
                                onPickUploadPhotos = {
                                    galleryPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onExportFile = launchExportFile
                            )
                            MainTab.SEARCH -> SearchScreen(
                                state = state,
                                viewModel = viewModel
                            )
                            MainTab.VAULT -> VaultScreen(
                                state = state,
                                viewModel = viewModel,
                                onPickVaultFiles = { vaultUploadLauncher.launch(arrayOf("*/*")) },
                                onExportVaultFile = launchExportFile
                            )
                            MainTab.SETTINGS -> SettingsScreen(
                                state = state,
                                viewModel = viewModel,
                                onAddWatchedFolder = { watchFolderLauncher.launch(null) },
                                onPickGalleryMedia = {
                                    galleryPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onExportIndexJson = {
                                    exportIndexLauncher.launch("telefy_backup_index_${System.currentTimeMillis()}.json")
                                },
                                onImportIndexJson = {
                                    importIndexLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                onExportLogs = {
                                    exportLogLauncher.launch("telefy_activity_log_${System.currentTimeMillis()}.txt")
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Sheets & Modals
    if (state.showTransferSheet) {
        TransferQueueBottomSheet(
            state = state,
            viewModel = viewModel,
            onDismiss = { viewModel.setShowTransferSheet(false) }
        )
    }

    if (state.showActivitySheet) {
        ActivityBottomSheet(
            state = state,
            viewModel = viewModel,
            onExportLogs = {
                exportLogLauncher.launch("telefy_activity_log_${System.currentTimeMillis()}.txt")
            },
            onDismiss = { viewModel.setShowActivitySheet(false) }
        )
    }

    if (state.showStorageSheet) {
        StorageUsageSheet(
            state = state,
            onFreeUpConfirmed = viewModel::freeUpVerifiedSpace,
            onDismiss = { viewModel.setShowStorageSheet(false) }
        )
    }

    state.duplicatePrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDuplicatePrompt,
            title = { Text(stringResource(R.string.duplicate_title)) },
            text = {
                Text(stringResource(R.string.duplicate_body, prompt.duplicates.size))
            },
            confirmButton = {
                Button(
                    onClick = viewModel::skipDuplicatesAndUpload,
                    modifier = Modifier.testTag("skip_duplicates_button")
                ) {
                    Text(stringResource(R.string.skip_duplicates))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::uploadAllIncludingDuplicates,
                    modifier = Modifier.testTag("upload_anyway_button")
                ) {
                    Text(stringResource(R.string.upload_anyway))
                }
            }
        )
    }

    if (state.showCollageDialog) {
        CollageMakerDialog(
            availableFiles = state.allDriveFiles,
            onDismiss = { viewModel.setShowCollageDialog(false) },
            onCreateCollage = viewModel::createCollageFromSelected
        )
    }

    state.activeMemory?.let { memory ->
        MemoryStoryModal(
            memory = memory,
            onClose = viewModel::closeMemory,
            onToggleFavorite = viewModel::toggleFileStar,
            onOpenInViewer = { item -> viewModel.openPreview(item, memory.items) }
        )
    }

    MediaPreviewModal(
        previewState = state.previewState,
        onClose = viewModel::closePreview,
        onResolvePageFile = viewModel::resolveLocalPreviewFile,
        onExportFile = launchExportFile,
        onToggleFavorite = viewModel::toggleFileStar,
        onToggleArchive = viewModel::toggleFileArchive,
        onMoveToVault = viewModel::moveFileToVault,
        onTrashFile = viewModel::trashSingleFile,
        onUpdateCaption = viewModel::updateFileCaption,
        onSaveEditedPhoto = viewModel::saveEditedPhoto
    )
}

@Composable
private fun GooglePhotosTopBar(
    state: TelefyUiState,
    onAddPhotos: () -> Unit,
    onOpenActivity: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenConnection: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Brand Header with Google Photos-inspired multi-color pinwheel mark
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            TelefyPinwheelLogo(modifier = Modifier.size(28.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        append("Telefy ")
                    }
                    withStyle(
                        SpanStyle(
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        append("Photos")
                    }
                },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Right Action Icons (Add +, Activity Bell/History, Theme Toggle, Telegram Status Avatar)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onAddPhotos,
                modifier = Modifier.testTag("top_upload_photos_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add photos",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            IconButton(
                onClick = onOpenActivity,
                modifier = Modifier.testTag("transfer_queue_button")
            ) {
                if (state.activeTransferCount > 0) {
                    BadgedBox(badge = { Badge { Text("${state.activeTransferCount}") } }) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Transfers & activity",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "Activity & logs",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.testTag("header_theme_toggle")
            ) {
                Icon(
                    imageVector = if (state.settings.isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle theme",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            IconButton(
                onClick = onOpenConnection,
                modifier = Modifier.testTag("header_profile_button")
            ) {
                val isTgConnected = state.settings.isTelegramConfigured
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(
                            if (isTgConnected) PhotosGreen.copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isTgConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                        contentDescription = if (isTgConnected) "Telegram Connected" else "Telegram Not Connected",
                        tint = if (isTgConnected) PhotosGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TelefyPinwheelLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val petalW = w * 0.44f
        val petalH = h * 0.44f
        val radius = CornerRadius(petalW * 0.45f, petalW * 0.45f)

        val colors = listOf(PhotosRed, PhotosYellow, PhotosGreen, PhotosBlue)
        colors.forEachIndexed { idx, color ->
            rotate(degrees = idx * 90f, pivot = Offset(w / 2f, h / 2f)) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.5f - petalW * 0.5f, h * 0.04f),
                    size = Size(petalW, petalH),
                    cornerRadius = radius
                )
            }
        }
    }
}

@Composable
private fun localizedTabLabel(tab: MainTab): String = when (tab) {
    MainTab.GALLERY -> stringResource(R.string.nav_photos)
    MainTab.DRIVE -> stringResource(R.string.nav_collections)
    MainTab.SEARCH -> stringResource(R.string.nav_search)
    MainTab.VAULT -> stringResource(R.string.nav_locked)
    MainTab.SETTINGS -> stringResource(R.string.nav_backup)
}

@Composable
private fun TabNavIcon(
    tab: MainTab,
    label: String,
    selected: Boolean
) {
    val icon: ImageVector = when (tab) {
        MainTab.GALLERY -> if (selected) Icons.Rounded.PhotoLibrary else Icons.Outlined.PhotoLibrary
        MainTab.DRIVE -> if (selected) Icons.Rounded.FolderCopy else Icons.Outlined.FolderCopy
        MainTab.SEARCH -> if (selected) Icons.Rounded.Search else Icons.Outlined.Search
        MainTab.VAULT -> if (selected) Icons.Rounded.Lock else Icons.Outlined.Lock
        MainTab.SETTINGS -> if (selected) Icons.Rounded.CloudDone else Icons.Outlined.CloudDone
    }
    Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
}
