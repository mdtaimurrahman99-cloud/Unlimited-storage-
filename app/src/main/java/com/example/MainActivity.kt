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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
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
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MediaPreviewModal
import com.example.ui.screens.MemoryStoryModal
import com.example.ui.screens.PeopleSheet
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StorageUsageSheet
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.TransferQueueBottomSheet
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalLiquidGlass
import com.example.ui.theme.PhotosGreen
import com.example.ui.theme.TelefyCloudTheme
import com.example.ui.theme.TelefyInk
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.ui.text.style.TextAlign
import com.example.ui.screens.CloudHubScreen
import com.example.ui.screens.ConnectTelegramScreen
import com.example.ui.screens.DuplicatesScreen
import com.example.ui.screens.FullSettingsScreen
import com.example.ui.screens.HiddenFilesScreen
import com.example.ui.screens.InstalledAppsScreen
import com.example.ui.screens.RecycleBinScreen
import com.example.ui.theme.LocalAnimationsEnabled
import com.example.ui.viewmodel.SubScreen
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel
import java.util.Locale

private val PRIMARY_NAV_TABS = listOf(
    MainTab.HOME,
    MainTab.DRIVE,
    MainTab.SETTINGS,
    MainTab.SEARCH,
    MainTab.TOOLS
)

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

            val resolvedDark = when (state.settings.themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                "SYSTEM" -> isSystemInDarkTheme()
                else -> state.settings.isDarkTheme
            }

            CompositionLocalProvider(LocalContext provides localizedContext) {
                TelefyCloudTheme(
                    darkTheme = resolvedDark,
                    themeStyle = state.settings.themeStyle,
                    dynamicColors = state.settings.dynamicColors,
                    animationsEnabled = state.settings.animationsEnabled
                ) {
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
    var showPeopleSheet by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Graceful handling: notifications remain optional if denied */ }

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
        enabled = state.currentSubScreen == SubScreen.NONE && (
            state.isGalleryMultiSelectActive ||
                state.isMultiSelectActive ||
                (state.currentTab == MainTab.DRIVE && (state.currentFolderId != null || state.driveFilter != com.example.ui.viewmodel.DriveFilter.ALL)) ||
                state.currentTab != MainTab.HOME
            )
    ) {
        if (!viewModel.navigateUpOneFolder()) {
            viewModel.selectTab(MainTab.HOME)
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

    val compressZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { destUri: Uri? ->
        if (destUri != null) viewModel.compressLibraryFilesToUri(destUri)
    }

    val extractZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { srcUri: Uri? ->
        if (srcUri != null) viewModel.extractZipFromUri(srcUri)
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

    val launchExportLogs: () -> Unit = {
        exportLogLauncher.launch("telefy_activity_log_${System.currentTimeMillis()}.txt")
    }

    val openActivitySheet: () -> Unit = {
        if (state.activeTransferCount > 0) viewModel.setShowTransferSheet(true)
        else viewModel.setShowActivitySheet(true)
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
                        PRIMARY_NAV_TABS.forEach { tab ->
                            val selected = isTabHighlighted(state.currentTab, tab)
                            val labelText = localizedTabLabel(tab)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { TabNavIcon(tab = tab, label = labelText, selected = selected) },
                                label = if (!sidebarCollapsed) {
                                    { Text(labelText, maxLines = 1) }
                                } else null
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(bottom = if (isWideScreen) 16.dp else 94.dp)
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (state.currentTab) {
                            MainTab.HOME -> HomeScreen(
                                state = state,
                                viewModel = viewModel,
                                onOpenActivity = openActivitySheet,
                                onOpenPeople = { showPeopleSheet = true }
                            )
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
                            MainTab.TOOLS -> ToolsScreen(
                                state = state,
                                viewModel = viewModel,
                                onExportLogs = launchExportLogs,
                                onOpenActivity = openActivitySheet,
                                onCompressZip = {
                                    compressZipLauncher.launch("telefy_archive_${System.currentTimeMillis()}.zip")
                                },
                                onExtractZip = {
                                    extractZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                                }
                            )
                            MainTab.VAULT -> VaultScreen(
                                state = state,
                                viewModel = viewModel,
                                onPickVaultFiles = { vaultUploadLauncher.launch(arrayOf("*/*")) },
                                onExportVaultFile = launchExportFile,
                                modifier = Modifier.statusBarsPadding()
                            )
                            MainTab.SETTINGS -> CloudHubScreen(
                                state = state,
                                viewModel = viewModel,
                                onPickGalleryMedia = {
                                    galleryPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                            )
                        }

                        // Floating White Capsule Bottom Navigation Bar matching ALL 7 Telefy Screenshots
                        if (!isWideScreen) {
                            TelefyFloatingBottomDock(
                                currentTab = state.currentTab,
                                isTelegramConnected = state.settings.isTelegramConfigured,
                                hasPendingUploads = state.pendingBackupCount > 0 || state.activeTransferCount > 0,
                                onSelectTab = viewModel::selectTab,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 16.dp)
                                    .navigationBarsPadding()
                                    .padding(bottom = 12.dp)
                            )
                        }
                    }
                }
            }

            // Dedicated full-screen overlays for Settings, Connect Telegram, Duplicates, Recycle bin, Hidden files & Apps
            if (state.currentSubScreen != SubScreen.NONE) {
                LiquidGlassBackdrop {
                    when (state.currentSubScreen) {
                        SubScreen.SETTINGS -> FullSettingsScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = viewModel::closeSubScreen,
                            onAddWatchedFolder = { watchFolderLauncher.launch(null) },
                            onExportIndexJson = {
                                exportIndexLauncher.launch("telefy_backup_index_${System.currentTimeMillis()}.json")
                            },
                            onImportIndexJson = {
                                importIndexLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                            onExportLogs = launchExportLogs
                        )
                        SubScreen.CONNECT_TELEGRAM -> ConnectTelegramScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = viewModel::closeSubScreen
                        )
                        SubScreen.DUPLICATES -> DuplicatesScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = viewModel::closeSubScreen
                        )
                        SubScreen.RECYCLE_BIN -> RecycleBinScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = viewModel::closeSubScreen
                        )
                        SubScreen.HIDDEN_FILES -> HiddenFilesScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = viewModel::closeSubScreen
                        )
                        SubScreen.APPS -> InstalledAppsScreen(
                            onBack = viewModel::closeSubScreen,
                            onShowMessage = viewModel::showMessage
                        )
                        SubScreen.NONE -> Unit
                    }
                }
            }

            // App Lock Biometric Gate
            if (state.settings.appLockEnabled && !state.isAppUnlocked) {
                AppLockOverlay(
                    onUnlocked = viewModel::unlockApp
                )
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
            onExportLogs = launchExportLogs,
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

    if (showPeopleSheet) {
        PeopleSheet(
            allFiles = state.allDriveFiles,
            onOpenPreview = viewModel::openPreview,
            onDismiss = { showPeopleSheet = false }
        )
    }

    state.duplicatePrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDuplicatePrompt,
            title = { Text(stringResource(R.string.duplicate_title)) },
            text = { Text(stringResource(R.string.duplicate_body, prompt.duplicates.size)) },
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

private fun isTabHighlighted(currentTab: MainTab, dockTab: MainTab): Boolean = when {
    currentTab == dockTab -> true
    currentTab == MainTab.GALLERY && dockTab == MainTab.HOME -> true
    currentTab == MainTab.VAULT && dockTab == MainTab.HOME -> true
    else -> false
}

@Composable
private fun TelefyFloatingBottomDock(
    currentTab: MainTab,
    isTelegramConnected: Boolean,
    hasPendingUploads: Boolean,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlass.current
    val dockShape = RoundedCornerShape(36.dp)
    val dockBg = if (glass.isDark) Color(0xFF1B2028) else Color.White
    val activePillBg = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk
    val activePillFg = if (glass.isDark) TelefyInk else Color.White
    val inactiveFg = if (glass.isDark) Color(0xFFB4BCC8) else Color(0xFF1F2937)

    Surface(
        shape = dockShape,
        color = dockBg,
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .shadow(
                elevation = if (glass.isDark) 12.dp else 14.dp,
                shape = dockShape,
                ambientColor = Color.Black.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.12f)
            )
            .testTag("floating_bottom_dock")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PRIMARY_NAV_TABS.forEach { tab ->
                val selected = isTabHighlighted(currentTab, tab)
                val labelText = localizedTabLabel(tab)
                val isCenterCloud = tab == MainTab.SETTINGS
                val interaction = remember { MutableInteractionSource() }

                val bg by animateColorAsState(
                    targetValue = if (selected) activePillBg else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dock_pill_bg"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) activePillFg else inactiveFg,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dock_pill_fg"
                )

                if (isCenterCloud) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = { onSelectTab(tab) }
                            )
                            .testTag("nav_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) Icons.AutoMirrored.Rounded.Send else Icons.AutoMirrored.Outlined.Send,
                            contentDescription = labelText,
                            tint = fg,
                            modifier = Modifier.size(23.dp)
                        )
                        // Subtle status dot matching all 7 screenshots
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-10).dp, y = 10.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isTelegramConnected && !hasPendingUploads -> PhotosGreen
                                        else -> Color(0xFF7B8794)
                                    }
                                )
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .height(52.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = { onSelectTab(tab) }
                            )
                            .padding(horizontal = if (selected) 18.dp else 14.dp)
                            .testTag("nav_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tabIcon(tab, selected),
                                contentDescription = labelText,
                                tint = fg,
                                modifier = Modifier.size(22.dp)
                            )
                            if (selected) {
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = labelText,
                                    color = fg,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean): ImageVector = when (tab) {
    MainTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    MainTab.DRIVE -> if (selected) Icons.Rounded.Folder else Icons.Outlined.Folder
    MainTab.SETTINGS -> if (selected) Icons.AutoMirrored.Rounded.Send else Icons.AutoMirrored.Outlined.Send
    MainTab.SEARCH -> if (selected) Icons.Rounded.Search else Icons.Outlined.Search
    MainTab.TOOLS -> if (selected) Icons.Rounded.GridView else Icons.Outlined.GridView
    MainTab.GALLERY -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    MainTab.VAULT -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
}

@Composable
private fun localizedTabLabel(tab: MainTab): String = when (tab) {
    MainTab.HOME -> stringResource(R.string.nav_home)
    MainTab.DRIVE -> stringResource(R.string.nav_files)
    MainTab.SETTINGS -> stringResource(R.string.nav_cloud)
    MainTab.SEARCH -> stringResource(R.string.nav_search)
    MainTab.TOOLS -> stringResource(R.string.nav_tools)
    MainTab.GALLERY -> stringResource(R.string.nav_photos)
    MainTab.VAULT -> stringResource(R.string.nav_locked)
}

@Composable
private fun TabNavIcon(
    tab: MainTab,
    label: String,
    selected: Boolean
) {
    Icon(tabIcon(tab, selected), contentDescription = label, modifier = Modifier.size(22.dp))
}

@Composable
private fun AppLockOverlay(
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val triggerPrompt: () -> Unit = remember(context) {
        {
            val activity = context as? FragmentActivity
            if (activity == null) {
                onUnlocked()
            } else {
                val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                val mgr = BiometricManager.from(activity)
                if (mgr.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
                    onUnlocked()
                } else {
                    val prompt = BiometricPrompt(
                        activity,
                        ContextCompat.getMainExecutor(activity),
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                errorMsg = null
                                onUnlocked()
                            }

                            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                errorMsg = errString.toString()
                            }
                        }
                    )
                    val info = BiometricPrompt.PromptInfo.Builder()
                        .setTitle("Unlock Telefy")
                        .setSubtitle("Verify your identity to access your files")
                        .setAllowedAuthenticators(authenticators)
                        .build()
                    prompt.authenticate(info)
                }
            }
        }
    }

    LaunchedEffect(Unit) { triggerPrompt() }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "App locked",
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Text(
                    text = "Telefy is locked",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = errorMsg ?: "Use fingerprint, face, or device PIN to continue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = triggerPrompt,
                    shape = CircleShape,
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("app_lock_unlock_button")
                ) {
                    Text("Unlock")
                }
            }
        }
    }
}
