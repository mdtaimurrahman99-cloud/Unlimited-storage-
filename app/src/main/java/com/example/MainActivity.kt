package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.data.cloud.CloudAccountRepository
import com.example.data.local.TelefyDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.UserSettings
import com.example.data.repository.TelefyRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutGoogle
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.DriveScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.MediaPreviewModal
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransferQueueBottomSheet
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.CloudflareOrange
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LocalLiquidGlass
import com.example.ui.theme.TelefyCloudTheme
import com.example.ui.theme.liquidGlass
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.PreviewUiState
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appContext = applicationContext
            val authFlow = remember { Firebase.auth.authStateFlow() }
            val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
            val prefs = remember(appContext) { AppPreferences(appContext) }
            val prefSettings by prefs.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())
            val credentialManager = remember(appContext) { CredentialManager.create(appContext) }
            val scope = rememberCoroutineScope()

            val user = currentUser
            if (user == null) {
                TelefyCloudTheme(darkTheme = prefSettings.isDarkTheme) {
                    AuthScreen(onAuthSuccess = {})
                }
            } else {
                key(user.uid) {
                    val viewModel: TelefyViewModel = viewModel(
                        key = user.uid,
                        factory = viewModelFactory {
                            initializer {
                                val db = FirebaseFirestore.getInstance(
                                    appContext.getString(R.string.firestore_database_id)
                                )
                                val roomDb = TelefyDatabase.getInstance(appContext)
                                val repository = TelefyRepository(appContext, roomDb.telefyDao(), prefs)
                                val cloudRepo = CloudAccountRepository(db)
                                TelefyViewModel(
                                    appContext = appContext,
                                    repository = repository,
                                    cloudRepo = cloudRepo,
                                    currentUserId = user.uid,
                                    userDisplayName = user.displayName?.takeIf { it.isNotBlank() }
                                        ?: user.email?.substringBefore("@")
                                        ?: "Telefy User",
                                    userEmail = user.email.orEmpty(),
                                    userPhotoUrl = user.photoUrl?.toString()
                                )
                            }
                        }
                    )
                    val state by viewModel.uiState.collectAsStateWithLifecycle()

                    TelefyCloudTheme(darkTheme = state.settings.isDarkTheme) {
                        TelefyRootApp(
                            state = state,
                            viewModel = viewModel,
                            onSignOut = {
                                signOutGoogle(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelefyRootApp(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onSignOut: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingExportFile by remember { mutableStateOf<DisplayFile?>(null) }
    var sidebarCollapsed by remember { mutableStateOf(false) }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    BackHandler(
        enabled = state.isMultiSelectActive ||
            (state.currentTab == MainTab.DRIVE && state.currentFolderId != null) ||
            state.currentTab != MainTab.DRIVE
    ) {
        if (!viewModel.navigateUpOneFolder()) {
            viewModel.selectTab(MainTab.DRIVE)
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
                            .navigationBarsPadding()
                            .padding(vertical = 10.dp, horizontal = 8.dp)
                            .liquidGlass(shape = RoundedCornerShape(28.dp), elevated = true),
                        containerColor = Color.Transparent,
                        header = {
                            IconButton(onClick = { sidebarCollapsed = !sidebarCollapsed }) {
                                Icon(Icons.Rounded.Menu, contentDescription = "Toggle sidebar")
                            }
                        }
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = state.currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    TabNavIcon(tab = tab, selected = selected, activeTransfers = state.activeTransferCount)
                                },
                                label = if (!sidebarCollapsed) {
                                    { Text(tab.label) }
                                } else null
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        LiquidGlassTopBar(
                            state = state,
                            isWideScreen = isWideScreen,
                            onOpenTransfers = { viewModel.setShowTransferSheet(true) },
                            onToggleTheme = { viewModel.toggleDarkTheme(!state.settings.isDarkTheme) },
                            onOpenProfile = { viewModel.selectTab(MainTab.SETTINGS) },
                            onUploadPhotos = {
                                galleryPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            }
                        )
                    },
                    floatingActionButton = {
                        AnimatedVisibility(visible = state.currentTab == MainTab.DRIVE && !isWideScreen) {
                            Box(
                                modifier = Modifier
                                    .liquidGlass(
                                        shape = CircleShape,
                                        elevated = true,
                                        isSelected = true,
                                        selectedBorderColor = CloudflareOrange
                                    )
                                    .clickable { driveUploadLauncher.launch(arrayOf("*/*")) }
                                    .padding(horizontal = 18.dp, vertical = 13.dp)
                                    .testTag("drive_upload_fab")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = CloudflareOrange
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Upload",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    },
                    bottomBar = {
                        if (!isWideScreen) {
                            LiquidGlassBottomDock(
                                currentTab = state.currentTab,
                                activeTransfers = state.activeTransferCount,
                                onSelectTab = viewModel::selectTab
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (state.currentTab) {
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
                            MainTab.VAULT -> VaultScreen(
                                state = state,
                                viewModel = viewModel,
                                onPickVaultFiles = { vaultUploadLauncher.launch(arrayOf("*/*")) },
                                onExportVaultFile = launchExportFile
                            )
                            MainTab.ACTIVITY -> ActivityScreen(
                                state = state,
                                viewModel = viewModel
                            )
                            MainTab.SETTINGS -> SettingsScreen(
                                state = state,
                                viewModel = viewModel,
                                onExportIndexJson = {
                                    exportIndexLauncher.launch("telefy_backup_index_${System.currentTimeMillis()}.json")
                                },
                                onImportIndexJson = {
                                    importIndexLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.showTransferSheet) {
        TransferQueueBottomSheet(
            state = state,
            viewModel = viewModel,
            onDismiss = { viewModel.setShowTransferSheet(false) }
        )
    }

    MediaPreviewModal(
        previewState = state.previewState,
        onClose = viewModel::closePreview,
        onNavigateSibling = { nextFile ->
            val currentSiblings = (state.previewState as? PreviewUiState.Ready)?.gallerySiblings
                ?: emptyList()
            viewModel.openPreview(nextFile, currentSiblings)
        },
        onExportFile = launchExportFile
    )
}

@Composable
private fun LiquidGlassTopBar(
    state: TelefyUiState,
    isWideScreen: Boolean,
    onOpenTransfers: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenProfile: () -> Unit,
    onUploadPhotos: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .liquidGlass(shape = RoundedCornerShape(24.dp), elevated = true)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(12.dp),
                            isSelected = true,
                            selectedBorderColor = CloudflareOrange
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = CloudflareOrange,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Telefy Cloud",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitleText = when {
                        state.settings.isTelegramConfigured -> "Telegram API Active"
                        state.settings.telegramSessionConnected -> "TG: ${state.settings.telegramStorageTarget}"
                        else -> "Local Room Storage"
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.settings.isTelegramConfigured || state.settings.telegramSessionConnected) {
                            EmeraldTertiary
                        } else {
                            CloudflareOrange
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidGlass(
                            shape = CircleShape,
                            isSelected = true,
                            selectedBorderColor = CloudflareOrange
                        )
                        .clickable(onClick = onUploadPhotos)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("top_upload_photos_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Upload Photos",
                            modifier = Modifier.size(16.dp),
                            tint = CloudflareOrange
                        )
                        if (isWideScreen) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Upload Photos",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidGlass(
                            shape = CircleShape,
                            isSelected = state.activeTransferCount > 0,
                            selectedBorderColor = MaterialTheme.colorScheme.primary
                        )
                        .clickable(onClick = onOpenTransfers)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("transfer_queue_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = "Transfer Queue",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        if (state.activeTransferCount > 0) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${state.activeTransferCount}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("header_theme_toggle")
                ) {
                    Icon(
                        imageVector = if (state.settings.isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Toggle theme"
                    )
                }

                IconButton(
                    onClick = onOpenProfile,
                    modifier = Modifier.testTag("header_profile_button")
                ) {
                    if (!state.userPhotoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = state.userPhotoUrl,
                            contentDescription = "Account & Connection",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = state.userDisplayName.firstOrNull()?.uppercase() ?: "U",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassBottomDock(
    currentTab: MainTab,
    activeTransfers: Int,
    onSelectTab: (MainTab) -> Unit
) {
    val glass = LocalLiquidGlass.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(shape = RoundedCornerShape(30.dp), elevated = true)
                .background(
                    Brush.verticalGradient(
                        listOf(glass.dockBackgroundTop, glass.dockBackgroundBottom)
                    ),
                    RoundedCornerShape(30.dp)
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = currentTab == tab
                val pillColor by animateColorAsState(
                    targetValue = if (selected) glass.activePillFill else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dock_pill"
                )
                val contentTint by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    label = "dock_tint"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(pillColor, RoundedCornerShape(24.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectTab(tab) }
                        .padding(vertical = 8.dp)
                        .testTag("nav_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        TabNavIcon(
                            tab = tab,
                            selected = selected,
                            activeTransfers = activeTransfers,
                            tint = contentTint
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = contentTint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabNavIcon(
    tab: MainTab,
    selected: Boolean,
    activeTransfers: Int,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val icon: ImageVector = when (tab) {
        MainTab.DRIVE -> if (selected) Icons.Rounded.CloudQueue else Icons.Outlined.CloudQueue
        MainTab.GALLERY -> if (selected) Icons.Rounded.PhotoLibrary else Icons.Outlined.PhotoLibrary
        MainTab.VAULT -> if (selected) Icons.Rounded.Lock else Icons.Outlined.Lock
        MainTab.ACTIVITY -> if (selected) Icons.Rounded.History else Icons.Outlined.History
        MainTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
    }

    if (tab == MainTab.ACTIVITY && activeTransfers > 0) {
        BadgedBox(
            badge = {
                Badge { Text("$activeTransfers") }
            }
        ) {
            Icon(icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(21.dp))
        }
    } else {
        Icon(icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(21.dp))
    }
}
