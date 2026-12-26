package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ActivityLogEntity
import com.example.data.local.ChunkEntity
import com.example.data.local.FileEntity
import com.example.data.local.FolderEntity
import com.example.data.preferences.UserSettings
import com.example.data.repository.TelefyRepository
import com.example.data.repository.TransferStatus
import com.example.data.repository.TransferTask
import android.util.Base64
import com.example.data.backup.ZipArchiveManager
import com.example.data.crypto.KeystoreSecretStore
import com.example.data.telegram.TelegramAccountAuthState
import com.example.data.telegram.TelegramConnectionResult
import com.example.data.worker.TelefyWorkScheduler
import com.example.ui.utils.FileCategory
import com.example.ui.utils.Formatters
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.crypto.SecretKey

enum class MainTab(val label: String) {
    HOME("Home"),
    DRIVE("Files"),
    SETTINGS("Cloud"),
    SEARCH("Search"),
    TOOLS("Tools"),
    GALLERY("Photos"),
    VAULT("Vault")
}

enum class SubScreen {
    NONE,
    SETTINGS,
    CONNECT_TELEGRAM,
    DUPLICATES,
    RECYCLE_BIN,
    HIDDEN_FILES,
    APPS
}

data class DuplicateGroup(
    val sha256: String,
    val files: List<DisplayFile>
) {
    val reclaimableBytes: Long
        get() = if (files.size <= 1) 0L else files.drop(1).sumOf { it.entity.sizeBytes }
}

enum class DriveFilter(val label: String) {
    ALL("All"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCS("Docs"),
    APPS("Apps"),
    ARCHIVES("Archives"),
    SPLIT("Large files"),
    STARRED("Starred"),
    ARCHIVE("Archive"),
    TRASH("Recycle bin")
}

data class DisplayFile(
    val entity: FileEntity,
    val displayName: String,
    val displayMime: String,
    val category: FileCategory
)

data class MemoryHighlight(
    val id: String,
    val title: String,
    val subtitle: String,
    val items: List<DisplayFile>
)

sealed interface PreviewUiState {
    data object Hidden : PreviewUiState
    data class Loading(val file: DisplayFile) : PreviewUiState
    data class Ready(
        val file: DisplayFile,
        val localFile: File,
        val chunks: List<ChunkEntity>,
        val gallerySiblings: List<DisplayFile> = emptyList()
    ) : PreviewUiState
    data class Error(val file: DisplayFile, val message: String) : PreviewUiState
}

data class DuplicatePromptState(
    val allUris: List<Uri>,
    val toVault: Boolean,
    val duplicates: List<TelefyRepository.DuplicateUploadItem>
)

data class TelefyUiState(
    val currentTab: MainTab = MainTab.HOME,
    val currentSubScreen: SubScreen = SubScreen.NONE,
    val isAppUnlocked: Boolean = false,
    val searchPresetChip: String? = null,
    val currentFolderId: String? = null,
    val breadcrumbs: List<FolderEntity> = emptyList(),
    val searchQuery: String = "",
    val driveFilter: DriveFilter = DriveFilter.ALL,
    val visibleFolders: List<FolderEntity> = emptyList(),
    val visibleFiles: List<DisplayFile> = emptyList(),
    val allFolders: List<FolderEntity> = emptyList(),
    val allDriveFiles: List<DisplayFile> = emptyList(),
    val allMediaFiles: List<DisplayFile> = emptyList(),
    val galleryTimeline: Map<String, List<DisplayFile>> = emptyMap(),
    val memories: List<MemoryHighlight> = emptyList(),
    val activeMemory: MemoryHighlight? = null,
    val favoritesCount: Int = 0,
    val archivedCount: Int = 0,
    val trashedCount: Int = 0,
    val vaultCount: Int = 0,
    val photosCount: Int = 0,
    val videosCount: Int = 0,
    val docsCount: Int = 0,
    val appsCount: Int = 0,
    val archivesCount: Int = 0,
    val hiddenFiles: List<DisplayFile> = emptyList(),
    val hiddenFolders: List<FolderEntity> = emptyList(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val duplicateReclaimableBytes: Long = 0L,
    val trashedFiles: List<DisplayFile> = emptyList(),
    val trashedFolders: List<FolderEntity> = emptyList(),
    val previewCacheBytes: Long = 0L,
    val photosBytes: Long = 0L,
    val videosBytes: Long = 0L,
    val docsBytes: Long = 0L,
    val vaultBytes: Long = 0L,
    val folderCoverMap: Map<String, FileEntity> = emptyMap(),
    val folderItemCountMap: Map<String, Int> = emptyMap(),
    val vaultFiles: List<DisplayFile> = emptyList(),
    val isVaultUnlocked: Boolean = false,
    val vaultRemainingSeconds: Int = 0,
    val vaultError: String? = null,
    val selectedFolderIds: Set<String> = emptySet(),
    val selectedFileIds: Set<String> = emptySet(),
    val selectedGalleryIds: Set<String> = emptySet(),
    val transfers: List<TransferTask> = emptyList(),
    val activeTransferCount: Int = 0,
    val activityLogs: List<ActivityLogEntity> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val totalDriveBytes: Long = 0L,
    val totalChunksCount: Int = 0,
    val pendingBackupCount: Int = 0,
    val backedUpCount: Int = 0,
    val isBackingUpAll: Boolean = false,
    val backupAllProgressText: String = "",
    val backupAllFraction: Float = 0f,
    val isSyncingFromTelegram: Boolean = false,
    val syncFromTelegramProgressText: String = "",
    val syncFromTelegramFraction: Float = 0f,
    val isScanningFolders: Boolean = false,
    val folderScanProgressText: String = "",
    val folderScanFraction: Float = 0f,
    val isTestingTelegram: Boolean = false,
    val telegramTestResult: TelegramConnectionResult? = null,
    val accountAuthState: TelegramAccountAuthState = TelegramAccountAuthState.Idle,
    val showTransferSheet: Boolean = false,
    val showActivitySheet: Boolean = false,
    val showStorageSheet: Boolean = false,
    val showCollageDialog: Boolean = false,
    val isRestoringIndex: Boolean = false,
    val isBackingUpIndex: Boolean = false,
    val freeSpaceSummary: TelefyRepository.FreeSpaceSummary = TelefyRepository.FreeSpaceSummary(0, 0L),
    val duplicatePrompt: DuplicatePromptState? = null,
    val thumbnailsBytes: Long = 0L,
    val previewState: PreviewUiState = PreviewUiState.Hidden,
    val snackbarMessage: String? = null
) {
    val isMultiSelectActive: Boolean
        get() = selectedFolderIds.isNotEmpty() || selectedFileIds.isNotEmpty()
    val selectedCount: Int
        get() = selectedFolderIds.size + selectedFileIds.size
    val isGalleryMultiSelectActive: Boolean
        get() = selectedGalleryIds.isNotEmpty()
}

class TelefyViewModel(
    private val appContext: Context,
    val repository: TelefyRepository
) : ViewModel() {

    private val _navState = MutableStateFlow(NavSessionState())
    private val _vaultKey = MutableStateFlow<SecretKey?>(null)
    private val _vaultCountdown = MutableStateFlow(0)
    private val _vaultError = MutableStateFlow<String?>(null)
    private val _previewState = MutableStateFlow<PreviewUiState>(PreviewUiState.Hidden)
    private val _snackbar = MutableStateFlow<String?>(null)
    private val _isTestingTelegram = MutableStateFlow(false)
    private val _telegramTestResult = MutableStateFlow<TelegramConnectionResult?>(null)
    private val _showTransferSheet = MutableStateFlow(false)
    private val _showActivitySheet = MutableStateFlow(false)
    private val _showStorageSheet = MutableStateFlow(false)
    private val _showCollageDialog = MutableStateFlow(false)
    private val _isRestoringIndex = MutableStateFlow(false)
    private val _isBackingUpIndex = MutableStateFlow(false)
    private val _thumbnailsBytes = MutableStateFlow(0L)
    private val _freeSpaceSummary = MutableStateFlow(TelefyRepository.FreeSpaceSummary(0, 0L))
    private val _duplicatePrompt = MutableStateFlow<DuplicatePromptState?>(null)
    private val _activeMemory = MutableStateFlow<MemoryHighlight?>(null)
    private val _backupAllState = MutableStateFlow(BackupAllProgress())
    private val _syncFromTelegramState = MutableStateFlow(BackupAllProgress())
    private val _folderScanState = MutableStateFlow(BackupAllProgress())
    private val _subScreen = MutableStateFlow(SubScreen.NONE)
    private val _isAppUnlocked = MutableStateFlow(false)
    private val _previewCacheBytes = MutableStateFlow(0L)
    private val _searchPresetChip = MutableStateFlow<String?>(null)
    private var lastAutoSyncAtMs = 0L

    private data class BackupAllProgress(
        val isRunning: Boolean = false,
        val text: String = "",
        val fraction: Float = 0f
    )

    private var autoLockJob: Job? = null

    private data class NavSessionState(
        val currentTab: MainTab = MainTab.HOME,
        val currentFolderId: String? = null,
        val searchQuery: String = "",
        val driveFilter: DriveFilter = DriveFilter.ALL,
        val selectedFolderIds: Set<String> = emptySet(),
        val selectedFileIds: Set<String> = emptySet(),
        val selectedGalleryIds: Set<String> = emptySet()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeededWorkspace()
            val settings = repository.settingsFlow.first()
            TelefyWorkScheduler.schedulePeriodicJobs(appContext, settings)
            refreshFreeSpaceSummary()
            refreshPreviewCacheBytes()
            runAutomaticSyncCycle(silent = true)
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.filesFlow
                .map { files -> files.mapNotNull { it.thumbnailLocalPath } }
                .distinctUntilChanged()
                .collect { paths ->
                    val total = paths.sumOf { path ->
                        File(path).takeIf { it.exists() }?.length() ?: 0L
                    }
                    _thumbnailsBytes.value = total
                }
        }
    }

    private var suppressNextStopVaultLock = false

    fun onAppResumed() {
        viewModelScope.launch {
            runAutomaticSyncCycle(silent = true)
        }
    }

    fun suppressNextBackgroundVaultLock() {
        suppressNextStopVaultLock = true
    }

    fun onAppStopped() {
        if (suppressNextStopVaultLock) {
            suppressNextStopVaultLock = false
            return
        }
        if (_vaultKey.value != null) {
            lockVaultNow()
        }
    }

    private suspend fun runAutomaticSyncCycle(silent: Boolean) {
        val now = System.currentTimeMillis()
        if (silent && now - lastAutoSyncAtMs < 45_000L) return
        lastAutoSyncAtMs = now
        val settings = repository.settingsFlow.first()
        if (settings.watchedFolderUris.isNotEmpty() && settings.autoUploadWatchedFolders) {
            scanWatchedFolders(silent = silent)
        }
        if (settings.isBotApiConfigured && settings.autoSyncTelegramOnOpen) {
            syncFromTelegramChannel(silent = silent)
        }
        if (settings.isBotApiConfigured && settings.autoBackupEnabled) {
            val hasPending = uiState.value.pendingBackupCount > 0
            if (hasPending && !_backupAllState.value.isRunning) {
                backupAllPhotos(silent = silent)
            }
        }
    }

    private val baseDataFlow = combine(
        repository.foldersFlow,
        repository.filesFlow,
        repository.chunksFlow,
        repository.activityLogsFlow,
        repository.settingsFlow
    ) { folders, files, chunks, logs, settings ->
        BaseDataBundle(folders, files, chunks, logs, settings)
    }

    private val sessionFlow = combine(
        _navState,
        _vaultKey,
        _vaultCountdown,
        _vaultError,
        repository.transfersFlow
    ) { nav, vaultKey, countdown, vaultError, transfers ->
        SessionBundle(
            nav = nav,
            vaultKey = vaultKey,
            countdown = countdown,
            vaultError = vaultError,
            transfers = transfers
        )
    }

    private val extraPrefsFlow = combine(
        _subScreen,
        _isAppUnlocked,
        _previewCacheBytes,
        _searchPresetChip,
        repository.accountAuthState
    ) { sub, appUnlocked, cacheBytes, presetChip, accountAuth ->
        ExtraPrefsState(sub, appUnlocked, cacheBytes, presetChip, accountAuth)
    }

    private val extraUiFlow = combine(
        _showStorageSheet,
        _isRestoringIndex,
        _isBackingUpIndex,
        _freeSpaceSummary,
        _duplicatePrompt,
        extraPrefsFlow,
        _thumbnailsBytes
    ) { arr ->
        ExtraUiBundle(
            showStorage = arr[0] as Boolean,
            restoringIndex = arr[1] as Boolean,
            backingUpIndex = arr[2] as Boolean,
            freeSpace = arr[3] as TelefyRepository.FreeSpaceSummary,
            duplicatePrompt = arr[4] as DuplicatePromptState?,
            subScreen = (arr[5] as ExtraPrefsState).subScreen,
            isAppUnlocked = (arr[5] as ExtraPrefsState).isAppUnlocked,
            previewCacheBytes = (arr[5] as ExtraPrefsState).previewCacheBytes,
            searchPresetChip = (arr[5] as ExtraPrefsState).searchPresetChip,
            accountAuthState = (arr[5] as ExtraPrefsState).accountAuthState,
            thumbnailsBytes = arr[6] as Long
        )
    }

    private val overlayFlow = combine(
        _previewState,
        _snackbar,
        _isTestingTelegram,
        _telegramTestResult,
        _showTransferSheet,
        _showActivitySheet,
        _showCollageDialog,
        _activeMemory,
        _backupAllState,
        _syncFromTelegramState,
        _folderScanState,
        extraUiFlow
    ) { arr ->
        OverlayBundle(
            preview = arr[0] as PreviewUiState,
            snackbar = arr[1] as String?,
            testingTg = arr[2] as Boolean,
            tgResult = arr[3] as TelegramConnectionResult?,
            showTransfers = arr[4] as Boolean,
            showActivity = arr[5] as Boolean,
            showCollage = arr[6] as Boolean,
            activeMemory = arr[7] as MemoryHighlight?,
            backupAll = arr[8] as BackupAllProgress,
            syncTg = arr[9] as BackupAllProgress,
            folderScan = arr[10] as BackupAllProgress,
            extra = arr[11] as ExtraUiBundle
        )
    }

    // Heavy library sorting, grouping, duplicate detection & vault decryption run on Dispatchers.Default
    // and only recompute when underlying data, navigation, or vault key changes — never on overlay/snackbar ticks.
    private val derivedLibraryFlow = combine(
        baseDataFlow,
        _navState,
        _vaultKey
    ) { base, nav, vaultKey ->
        val settings = base.settings

        val folderMap = base.folders.associateBy { it.id }
        val breadcrumbs = buildBreadcrumbs(nav.currentFolderId, folderMap)

        val isTrashView = nav.driveFilter == DriveFilter.TRASH
        val isArchiveView = nav.driveFilter == DriveFilter.ARCHIVE
        val isSearchOrGlobalFilter = nav.searchQuery.isNotBlank() || nav.driveFilter != DriveFilter.ALL

        val rawDriveFolders = base.folders.filter { !it.isVault }
        val nonHiddenFolders = if (settings.showHiddenFiles) {
            rawDriveFolders
        } else {
            rawDriveFolders.filter { !it.name.startsWith(".") }
        }
        val visibleFolders = when {
            isTrashView -> rawDriveFolders.filter { it.isTrashed }
            nav.driveFilter == DriveFilter.STARRED -> nonHiddenFolders.filter { !it.isTrashed && it.isStarred }
            nav.driveFilter in setOf(
                DriveFilter.IMAGES,
                DriveFilter.VIDEOS,
                DriveFilter.AUDIO,
                DriveFilter.DOCS,
                DriveFilter.APPS,
                DriveFilter.ARCHIVES,
                DriveFilter.SPLIT,
                DriveFilter.ARCHIVE
            ) -> emptyList()
            nav.searchQuery.isNotBlank() ->
                nonHiddenFolders.filter { !it.isTrashed && it.name.contains(nav.searchQuery, ignoreCase = true) }
            else -> nonHiddenFolders.filter { !it.isTrashed && it.parentId == nav.currentFolderId }
        }.sortedWith(folderComparator(settings.sortBy, settings.sortAsc))

        val driveDisplayFiles = base.files
            .filter { !it.isVault }
            .map { entity ->
                DisplayFile(
                    entity = entity,
                    displayName = entity.name,
                    displayMime = entity.mimeType,
                    category = Formatters.classifyMime(entity.mimeType, entity.name)
                )
            }

        val activeDriveFiles = driveDisplayFiles.filter { !it.entity.isTrashed }
        val visibleActiveDriveFiles = if (settings.showHiddenFiles) {
            activeDriveFiles
        } else {
            activeDriveFiles.filter { !it.displayName.startsWith(".") }
        }

        val visibleFiles = driveDisplayFiles.filter { item ->
            val entity = item.entity
            when {
                isTrashView -> entity.isTrashed && matchesQuery(item, nav.searchQuery)
                isArchiveView -> !entity.isTrashed && entity.isArchived && matchesQuery(item, nav.searchQuery)
                entity.isTrashed -> false
                !settings.showHiddenFiles && item.displayName.startsWith(".") -> false
                else -> {
                    val matchesSearch = matchesQuery(item, nav.searchQuery)
                    val matchesFilter = when (nav.driveFilter) {
                        DriveFilter.ALL -> isSearchOrGlobalFilter || (entity.folderId == nav.currentFolderId && !entity.isArchived)
                        DriveFilter.IMAGES -> !entity.isArchived && item.category == FileCategory.IMAGE
                        DriveFilter.VIDEOS -> !entity.isArchived && item.category == FileCategory.VIDEO
                        DriveFilter.AUDIO -> !entity.isArchived && item.category == FileCategory.AUDIO
                        DriveFilter.DOCS -> !entity.isArchived && item.category in setOf(FileCategory.PDF, FileCategory.TEXT)
                        DriveFilter.APPS -> !entity.isArchived && item.category == FileCategory.APP
                        DriveFilter.ARCHIVES -> !entity.isArchived && item.category == FileCategory.ARCHIVE
                        DriveFilter.SPLIT -> entity.isSplit
                        DriveFilter.STARRED -> entity.isStarred
                        DriveFilter.ARCHIVE, DriveFilter.TRASH -> false
                    }
                    matchesSearch && matchesFilter
                }
            }
        }.sortedWith(fileComparator(settings.sortBy, settings.sortAsc))

        val galleryItems = visibleActiveDriveFiles
            .filter { !it.entity.isArchived && (it.category == FileCategory.IMAGE || it.category == FileCategory.VIDEO) }
            .sortedByDescending { it.entity.createdAt }
        val timeline = galleryItems.groupBy { Formatters.timelineGroupLabel(it.entity.createdAt) }
        val memories = buildMemories(galleryItems)

        val folderCoverMap = mutableMapOf<String, FileEntity>()
        val folderItemCountMap = mutableMapOf<String, Int>()
        activeDriveFiles.forEach { df ->
            val fid = df.entity.folderId ?: return@forEach
            folderItemCountMap[fid] = (folderItemCountMap[fid] ?: 0) + 1
            if (df.category == FileCategory.IMAGE && !df.entity.isSplit && !df.entity.isEncrypted && fid !in folderCoverMap) {
                folderCoverMap[fid] = df.entity
            }
        }

        val vaultAllEntities = base.files.filter { it.isVault && !it.isTrashed }
        val vaultFiles = if (vaultKey != null) {
            vaultAllEntities.map { entity ->
                val (decName, decMime) = repository.decryptVaultFileMetadata(entity, vaultKey)
                DisplayFile(
                    entity = entity,
                    displayName = decName,
                    displayMime = decMime,
                    category = Formatters.classifyMime(decMime, decName)
                )
            }.sortedByDescending { it.entity.createdAt }
        } else {
            emptyList()
        }

        val photosList = visibleActiveDriveFiles.filter { it.category == FileCategory.IMAGE }
        val videosList = visibleActiveDriveFiles.filter { it.category == FileCategory.VIDEO }
        val appsList = visibleActiveDriveFiles.filter { it.category == FileCategory.APP }
        val archivesList = visibleActiveDriveFiles.filter { it.category == FileCategory.ARCHIVE }
        val docsList = visibleActiveDriveFiles.filter { it.category in setOf(FileCategory.PDF, FileCategory.TEXT, FileCategory.OTHER) }

        val hiddenFilesList = activeDriveFiles.filter { it.displayName.startsWith(".") }
            .sortedBy { it.displayName.lowercase() }
        val hiddenFoldersList = rawDriveFolders.filter { !it.isTrashed && it.name.startsWith(".") }
            .sortedBy { it.name.lowercase() }

        val duplicateGroupsList = activeDriveFiles
            .filter { it.entity.sha256.isNotBlank() && it.entity.sizeBytes > 0L }
            .groupBy { it.entity.sha256 }
            .values
            .filter { it.size > 1 }
            .map { group ->
                DuplicateGroup(
                    sha256 = group.first().entity.sha256,
                    files = group.sortedBy { it.entity.createdAt }
                )
            }
            .sortedByDescending { it.reclaimableBytes }
        val duplicateReclaimable = duplicateGroupsList.sumOf { it.reclaimableBytes }

        val trashedFilesList = driveDisplayFiles.filter { it.entity.isTrashed }
            .sortedByDescending { it.entity.trashedAt ?: it.entity.updatedAt }
        val trashedFoldersList = rawDriveFolders.filter { it.isTrashed }
            .sortedByDescending { it.updatedAt }

        val pendingBackup = galleryItems.count {
            it.entity.telegramFileId.isNullOrBlank() && it.entity.savedMessageId == null
        }
        val backedUpMedia = galleryItems.count {
            !it.entity.telegramFileId.isNullOrBlank() || it.entity.savedMessageId != null
        }

        DerivedLibraryBundle(
            breadcrumbs = breadcrumbs,
            visibleFolders = visibleFolders,
            visibleFiles = visibleFiles,
            allFolders = nonHiddenFolders.filter { !it.isTrashed },
            allDriveFiles = visibleActiveDriveFiles,
            allMediaFiles = galleryItems,
            galleryTimeline = timeline,
            memories = memories,
            favoritesCount = visibleActiveDriveFiles.count { it.entity.isStarred },
            archivedCount = visibleActiveDriveFiles.count { it.entity.isArchived },
            trashedCount = trashedFilesList.size + trashedFoldersList.size,
            vaultCount = vaultAllEntities.size,
            photosCount = photosList.size,
            videosCount = videosList.size,
            docsCount = docsList.size,
            appsCount = appsList.size,
            archivesCount = archivesList.size,
            hiddenFiles = hiddenFilesList,
            hiddenFolders = hiddenFoldersList,
            duplicateGroups = duplicateGroupsList,
            duplicateReclaimableBytes = duplicateReclaimable,
            trashedFiles = trashedFilesList,
            trashedFolders = trashedFoldersList,
            photosBytes = photosList.sumOf { it.entity.sizeBytes },
            videosBytes = videosList.sumOf { it.entity.sizeBytes },
            docsBytes = docsList.sumOf { it.entity.sizeBytes },
            vaultBytes = vaultAllEntities.sumOf { it.sizeBytes },
            folderCoverMap = folderCoverMap,
            folderItemCountMap = folderItemCountMap,
            vaultFiles = vaultFiles,
            activityLogs = base.logs,
            settings = settings,
            totalDriveBytes = base.files.filter { !it.isTrashed }.sumOf { it.sizeBytes },
            totalChunksCount = base.chunks.size,
            pendingBackupCount = pendingBackup,
            backedUpCount = backedUpMedia
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<TelefyUiState> = combine(
        derivedLibraryFlow,
        sessionFlow,
        overlayFlow
    ) { lib, session, overlay ->
        val nav = session.nav
        val activeTransfers = session.transfers.count {
            it.status == TransferStatus.QUEUED || it.status == TransferStatus.RUNNING
        }

        TelefyUiState(
            currentTab = nav.currentTab,
            currentSubScreen = overlay.extra.subScreen,
            isAppUnlocked = overlay.extra.isAppUnlocked,
            searchPresetChip = overlay.extra.searchPresetChip,
            currentFolderId = nav.currentFolderId,
            breadcrumbs = lib.breadcrumbs,
            searchQuery = nav.searchQuery,
            driveFilter = nav.driveFilter,
            visibleFolders = lib.visibleFolders,
            visibleFiles = lib.visibleFiles,
            allFolders = lib.allFolders,
            allDriveFiles = lib.allDriveFiles,
            allMediaFiles = lib.allMediaFiles,
            galleryTimeline = lib.galleryTimeline,
            memories = lib.memories,
            activeMemory = overlay.activeMemory,
            favoritesCount = lib.favoritesCount,
            archivedCount = lib.archivedCount,
            trashedCount = lib.trashedCount,
            vaultCount = lib.vaultCount,
            photosCount = lib.photosCount,
            videosCount = lib.videosCount,
            docsCount = lib.docsCount,
            appsCount = lib.appsCount,
            archivesCount = lib.archivesCount,
            hiddenFiles = lib.hiddenFiles,
            hiddenFolders = lib.hiddenFolders,
            duplicateGroups = lib.duplicateGroups,
            duplicateReclaimableBytes = lib.duplicateReclaimableBytes,
            trashedFiles = lib.trashedFiles,
            trashedFolders = lib.trashedFolders,
            previewCacheBytes = overlay.extra.previewCacheBytes,
            photosBytes = lib.photosBytes,
            videosBytes = lib.videosBytes,
            docsBytes = lib.docsBytes,
            vaultBytes = lib.vaultBytes,
            folderCoverMap = lib.folderCoverMap,
            folderItemCountMap = lib.folderItemCountMap,
            vaultFiles = lib.vaultFiles,
            isVaultUnlocked = session.vaultKey != null,
            vaultRemainingSeconds = session.countdown,
            vaultError = session.vaultError,
            selectedFolderIds = nav.selectedFolderIds,
            selectedFileIds = nav.selectedFileIds,
            selectedGalleryIds = nav.selectedGalleryIds,
            transfers = session.transfers,
            activeTransferCount = activeTransfers,
            activityLogs = lib.activityLogs,
            settings = lib.settings,
            totalDriveBytes = lib.totalDriveBytes,
            totalChunksCount = lib.totalChunksCount,
            pendingBackupCount = lib.pendingBackupCount,
            backedUpCount = lib.backedUpCount,
            isBackingUpAll = overlay.backupAll.isRunning,
            backupAllProgressText = overlay.backupAll.text,
            backupAllFraction = overlay.backupAll.fraction,
            isSyncingFromTelegram = overlay.syncTg.isRunning,
            syncFromTelegramProgressText = overlay.syncTg.text,
            syncFromTelegramFraction = overlay.syncTg.fraction,
            isScanningFolders = overlay.folderScan.isRunning,
            folderScanProgressText = overlay.folderScan.text,
            folderScanFraction = overlay.folderScan.fraction,
            isTestingTelegram = overlay.testingTg,
            telegramTestResult = overlay.tgResult,
            accountAuthState = overlay.extra.accountAuthState,
            showTransferSheet = overlay.showTransfers,
            showActivitySheet = overlay.showActivity,
            showStorageSheet = overlay.extra.showStorage,
            showCollageDialog = overlay.showCollage,
            isRestoringIndex = overlay.extra.restoringIndex,
            isBackingUpIndex = overlay.extra.backingUpIndex,
            freeSpaceSummary = overlay.extra.freeSpace,
            duplicatePrompt = overlay.extra.duplicatePrompt,
            thumbnailsBytes = overlay.extra.thumbnailsBytes,
            previewState = overlay.preview,
            snackbarMessage = overlay.snackbar
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TelefyUiState()
    )

    private fun matchesQuery(item: DisplayFile, query: String): Boolean {
        if (query.isBlank()) return true
        val q = query.trim()
        return item.displayName.contains(q, ignoreCase = true) ||
            item.entity.caption.contains(q, ignoreCase = true) ||
            Formatters.timelineGroupLabel(item.entity.createdAt).contains(q, ignoreCase = true)
    }

    private fun buildMemories(galleryItems: List<DisplayFile>): List<MemoryHighlight> {
        if (galleryItems.isEmpty()) return emptyList()
        val list = mutableListOf<MemoryHighlight>()
        val photos = galleryItems.filter { it.category == FileCategory.IMAGE && !it.entity.isSplit }
        val videos = galleryItems.filter { it.category == FileCategory.VIDEO }
        val favorites = galleryItems.filter { it.entity.isStarred && !it.entity.isSplit }
        val synced = galleryItems.filter {
            (it.entity.telegramFileId != null || it.entity.savedMessageId != null) && !it.entity.isSplit
        }

        if (photos.isNotEmpty()) {
            list += MemoryHighlight(
                id = "mem_highlights",
                title = "Recent highlights",
                subtitle = "${photos.size} photos",
                items = photos.take(8)
            )
        }
        if (favorites.isNotEmpty()) {
            list += MemoryHighlight(
                id = "mem_favorites",
                title = "Best of favorites",
                subtitle = "${favorites.size} starred",
                items = favorites.take(8)
            )
        }
        if (photos.size >= 2) {
            list += MemoryHighlight(
                id = "mem_golden",
                title = "Golden moments",
                subtitle = "Spotlight reel",
                items = photos.shuffled().take(5)
            )
        }
        if (videos.isNotEmpty()) {
            list += MemoryHighlight(
                id = "mem_videos",
                title = "Motion & videos",
                subtitle = "${videos.size} clips",
                items = videos.take(8)
            )
        }
        if (synced.isNotEmpty()) {
            list += MemoryHighlight(
                id = "mem_synced",
                title = "Backed up to TG",
                subtitle = "${synced.size} cloud items",
                items = synced.take(8)
            )
        }
        return list
    }

    private fun buildBreadcrumbs(currentId: String?, folderMap: Map<String, FolderEntity>): List<FolderEntity> {
        val list = mutableListOf<FolderEntity>()
        var cursor = currentId
        val visited = mutableSetOf<String>()
        while (cursor != null && visited.add(cursor)) {
            val folder = folderMap[cursor] ?: break
            list.add(0, folder)
            cursor = folder.parentId
        }
        return list
    }

    private fun folderComparator(sortBy: String, asc: Boolean): Comparator<FolderEntity> {
        val base = when (sortBy) {
            "DATE" -> compareBy<FolderEntity> { it.updatedAt }
            else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        return if (asc) base else base.reversed()
    }

    private fun fileComparator(sortBy: String, asc: Boolean): Comparator<DisplayFile> {
        val base: Comparator<DisplayFile> = when (sortBy) {
            "NAME" -> compareBy<DisplayFile, String>(String.CASE_INSENSITIVE_ORDER) { it.displayName }
            "SIZE" -> compareBy<DisplayFile> { it.entity.sizeBytes }
            "TYPE" -> compareBy<DisplayFile> { it.category.name }
            else -> compareBy<DisplayFile> { it.entity.createdAt }
        }
        return if (asc) base else base.reversed()
    }

    // Navigation & Filtering
    fun selectTab(tab: MainTab) {
        val prevTab = _navState.value.currentTab
        if (prevTab == MainTab.VAULT && tab != MainTab.VAULT && _vaultKey.value != null) {
            lockVaultNow()
        }
        _navState.update {
            it.copy(
                currentTab = tab,
                selectedFolderIds = emptySet(),
                selectedFileIds = emptySet(),
                selectedGalleryIds = emptySet()
            )
        }
    }

    fun openCollectionFilter(filter: DriveFilter) {
        if (_navState.value.currentTab == MainTab.VAULT && _vaultKey.value != null) {
            lockVaultNow()
        }
        _navState.update {
            it.copy(
                currentTab = MainTab.DRIVE,
                currentFolderId = null,
                driveFilter = filter,
                searchQuery = "",
                selectedFolderIds = emptySet(),
                selectedFileIds = emptySet()
            )
        }
    }

    fun openFolder(folderId: String?) {
        if (_navState.value.currentTab == MainTab.VAULT && _vaultKey.value != null) {
            lockVaultNow()
        }
        _navState.update {
            it.copy(
                currentTab = MainTab.DRIVE,
                currentFolderId = folderId,
                driveFilter = DriveFilter.ALL,
                selectedFolderIds = emptySet(),
                selectedFileIds = emptySet()
            )
        }
    }

    fun navigateUpOneFolder(): Boolean {
        val state = uiState.value
        if (state.isGalleryMultiSelectActive) {
            clearGallerySelection()
            return true
        }
        if (state.isMultiSelectActive) {
            clearSelection()
            return true
        }
        if (state.currentTab == MainTab.DRIVE && state.currentFolderId != null) {
            val parentId = state.breadcrumbs.dropLast(1).lastOrNull()?.id
            openFolder(parentId)
            return true
        }
        if (state.currentTab == MainTab.DRIVE && state.driveFilter != DriveFilter.ALL) {
            setDriveFilter(DriveFilter.ALL)
            return true
        }
        return false
    }

    fun setSearchQuery(query: String) {
        _navState.update { it.copy(searchQuery = query) }
    }

    fun openSubScreen(screen: SubScreen) {
        if (screen != SubScreen.NONE && _navState.value.currentTab == MainTab.VAULT && _vaultKey.value != null) {
            lockVaultNow()
        }
        _subScreen.value = screen
        if (screen == SubScreen.SETTINGS) {
            refreshPreviewCacheBytes()
        }
    }

    fun closeSubScreen() {
        _subScreen.value = SubScreen.NONE
    }

    fun openSearchWithChip(chipName: String) {
        _searchPresetChip.value = chipName
        _subScreen.value = SubScreen.NONE
        selectTab(MainTab.SEARCH)
    }

    fun clearSearchPresetChip() {
        _searchPresetChip.value = null
    }

    fun unlockApp() {
        _isAppUnlocked.value = true
    }

    fun setDriveFilter(filter: DriveFilter) {
        _navState.update {
            it.copy(
                driveFilter = filter,
                selectedFolderIds = emptySet(),
                selectedFileIds = emptySet()
            )
        }
    }

    // Multi-select (Collections / Files)
    fun toggleFolderSelection(folderId: String) {
        _navState.update { state ->
            val next = if (folderId in state.selectedFolderIds) state.selectedFolderIds - folderId else state.selectedFolderIds + folderId
            state.copy(selectedFolderIds = next)
        }
    }

    fun toggleFileSelection(fileId: String) {
        _navState.update { state ->
            val next = if (fileId in state.selectedFileIds) state.selectedFileIds - fileId else state.selectedFileIds + fileId
            state.copy(selectedFileIds = next)
        }
    }

    fun selectAllVisible() {
        val s = uiState.value
        _navState.update {
            it.copy(
                selectedFolderIds = s.visibleFolders.map { f -> f.id }.toSet(),
                selectedFileIds = s.visibleFiles.map { f -> f.entity.id }.toSet()
            )
        }
    }

    fun clearSelection() {
        _navState.update { it.copy(selectedFolderIds = emptySet(), selectedFileIds = emptySet()) }
    }

    // Multi-select (Photos Grid)
    fun toggleGallerySelection(fileId: String) {
        _navState.update { state ->
            val next = if (fileId in state.selectedGalleryIds) state.selectedGalleryIds - fileId else state.selectedGalleryIds + fileId
            state.copy(selectedGalleryIds = next)
        }
    }

    fun clearGallerySelection() {
        _navState.update { it.copy(selectedGalleryIds = emptySet()) }
    }

    fun favoriteSelectedGallery() {
        val state = uiState.value
        val items = state.allMediaFiles.filter { it.entity.id in state.selectedGalleryIds }
        clearGallerySelection()
        viewModelScope.launch {
            items.forEach { if (!it.entity.isStarred) repository.toggleFileStar(it.entity) }
            showMessage("Added ${items.size} item(s) to Favorites")
        }
    }

    fun archiveSelectedGallery() {
        val state = uiState.value
        val items = state.allMediaFiles.filter { it.entity.id in state.selectedGalleryIds }.map { it.entity }
        clearGallerySelection()
        viewModelScope.launch {
            repository.archiveFiles(items, true)
            showMessage("Archived ${items.size} item(s)")
        }
    }

    fun trashSelectedGallery() {
        val state = uiState.value
        val items = state.allMediaFiles.filter { it.entity.id in state.selectedGalleryIds }.map { it.entity }
        clearGallerySelection()
        viewModelScope.launch {
            repository.trashFiles(items)
            showMessage("Moved ${items.size} item(s) to Trash")
        }
    }

    fun moveSelectedGalleryToFolder(targetFolderId: String?) {
        val state = uiState.value
        val items = state.allMediaFiles.filter { it.entity.id in state.selectedGalleryIds }.map { it.entity }
        clearGallerySelection()
        viewModelScope.launch {
            repository.moveFiles(items, targetFolderId)
            showMessage("Added ${items.size} item(s) to album")
        }
    }

    fun createCollageFromSelected(ids: List<String>) {
        val state = uiState.value
        val items = state.allDriveFiles
            .filter { it.entity.id in ids && it.category == FileCategory.IMAGE }
            .map { it.entity }
        _showCollageDialog.value = false
        clearGallerySelection()
        viewModelScope.launch {
            val res = repository.createCollageFromFiles(items)
            res.onSuccess {
                showMessage("Collage saved to Photos!")
            }
            res.onFailure {
                showMessage(it.localizedMessage ?: "Unable to build collage")
            }
        }
    }

    // Folder & File CRUD
    fun createFolder(name: String, colorKey: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createFolder(name, _navState.value.currentFolderId, colorKey)
            showMessage("Album '$name' created")
        }
    }

    fun renameFolder(folder: FolderEntity, newName: String, colorKey: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            repository.renameFolder(folder, newName, colorKey)
            showMessage("Album updated")
        }
    }

    fun toggleFolderStar(folder: FolderEntity) {
        viewModelScope.launch { repository.toggleFolderStar(folder) }
    }

    fun renameFile(file: DisplayFile, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            repository.renameFile(file.entity, newName, _vaultKey.value)
            showMessage("Renamed to $newName")
        }
    }

    fun toggleFileStar(file: DisplayFile) {
        viewModelScope.launch {
            repository.toggleFileStar(file.entity)
            // Keep open preview badge in sync
            val cur = _previewState.value
            if (cur is PreviewUiState.Ready && cur.file.entity.id == file.entity.id) {
                val updated = cur.file.entity.copy(isStarred = !cur.file.entity.isStarred)
                _previewState.value = cur.copy(file = cur.file.copy(entity = updated))
            }
        }
    }

    fun toggleFileArchive(file: DisplayFile) {
        val nextArchived = !file.entity.isArchived
        viewModelScope.launch {
            repository.archiveFiles(listOf(file.entity), nextArchived)
            val cur = _previewState.value
            if (cur is PreviewUiState.Ready && cur.file.entity.id == file.entity.id) {
                val updated = cur.file.entity.copy(isArchived = nextArchived)
                _previewState.value = cur.copy(file = cur.file.copy(entity = updated))
            }
            showMessage(if (nextArchived) "Moved to Archive" else "Restored to Photos timeline")
        }
    }

    fun updateFileCaption(file: DisplayFile, caption: String) {
        viewModelScope.launch {
            repository.updateFileCaption(file.entity, caption)
            val cur = _previewState.value
            if (cur is PreviewUiState.Ready && cur.file.entity.id == file.entity.id) {
                val updated = cur.file.entity.copy(caption = caption.trim())
                _previewState.value = cur.copy(file = cur.file.copy(entity = updated))
            }
            showMessage("Caption saved")
        }
    }

    fun saveEditedPhoto(originalFile: DisplayFile, editedBytes: ByteArray) {
        viewModelScope.launch {
            try {
                val saved = repository.saveEditedPhotoBytes(originalFile.entity, editedBytes)
                val newDisplay = DisplayFile(
                    entity = saved,
                    displayName = saved.name,
                    displayMime = saved.mimeType,
                    category = FileCategory.IMAGE
                )
                showMessage("Edited copy saved to Photos!")
                openPreview(newDisplay)
            } catch (e: Exception) {
                showMessage("Save failed: ${e.localizedMessage}")
            }
        }
    }

    fun trashSelected() {
        val state = uiState.value
        val folders = state.visibleFolders.filter { it.id in state.selectedFolderIds }
        val files = state.visibleFiles.filter { it.entity.id in state.selectedFileIds }.map { it.entity }
        clearSelection()
        viewModelScope.launch {
            if (folders.isNotEmpty()) repository.trashFolders(folders)
            if (files.isNotEmpty()) repository.trashFiles(files)
            showMessage("Moved ${folders.size + files.size} item(s) to Trash")
        }
    }

    fun trashSingleFolder(folder: FolderEntity) {
        viewModelScope.launch {
            repository.trashFolders(listOf(folder))
            showMessage("Moved '${folder.name}' to Trash")
        }
    }

    fun trashSingleFile(file: DisplayFile) {
        viewModelScope.launch {
            repository.trashFiles(listOf(file.entity))
            showMessage("Moved '${file.displayName}' to Trash")
        }
    }

    fun restoreSelected() {
        val state = uiState.value
        val folders = state.visibleFolders.filter { it.id in state.selectedFolderIds }
        val files = state.visibleFiles.filter { it.entity.id in state.selectedFileIds }.map { it.entity }
        clearSelection()
        viewModelScope.launch {
            if (folders.isNotEmpty()) repository.restoreFolders(folders)
            if (files.isNotEmpty()) repository.restoreFiles(files)
            showMessage("Restored ${folders.size + files.size} item(s)")
        }
    }

    fun restoreSingleFolder(folder: FolderEntity) {
        viewModelScope.launch {
            repository.restoreFolders(listOf(folder))
            showMessage("Restored '${folder.name}'")
        }
    }

    fun restoreSingleFile(file: DisplayFile) {
        viewModelScope.launch {
            repository.restoreFiles(listOf(file.entity))
            showMessage("Restored '${file.displayName}'")
        }
    }

    fun deletePermanentlySelected() {
        val state = uiState.value
        val folders = state.visibleFolders.filter { it.id in state.selectedFolderIds }
        val files = state.visibleFiles.filter { it.entity.id in state.selectedFileIds }.map { it.entity }
        clearSelection()
        viewModelScope.launch {
            if (folders.isNotEmpty()) repository.deleteFoldersPermanently(folders)
            files.forEach { repository.deleteFilePermanently(it) }
            showMessage("Permanently deleted ${folders.size + files.size} item(s)")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
            showMessage("Recycle bin emptied")
        }
    }

    fun restoreAllTrash() {
        viewModelScope.launch {
            val count = repository.restoreAllTrash()
            showMessage(if (count > 0) "Restored $count item(s)" else "Recycle bin is empty")
        }
    }

    fun deleteOrTrashFile(file: DisplayFile) {
        viewModelScope.launch {
            if (uiState.value.settings.useRecycleBin) {
                repository.trashFiles(listOf(file.entity))
                showMessage("Moved '${file.displayName}' to Recycle bin")
            } else {
                repository.deleteFilePermanently(file.entity)
                showMessage("Deleted '${file.displayName}'")
            }
        }
    }

    fun deleteOrTrashFolder(folder: FolderEntity) {
        viewModelScope.launch {
            if (uiState.value.settings.useRecycleBin) {
                repository.trashFolders(listOf(folder))
                showMessage("Moved '${folder.name}' to Recycle bin")
            } else {
                repository.deleteFoldersPermanently(listOf(folder))
                showMessage("Deleted '${folder.name}'")
            }
        }
    }

    fun deleteSingleFilePermanently(file: DisplayFile) {
        viewModelScope.launch {
            repository.deleteFilePermanently(file.entity)
            showMessage("Permanently deleted '${file.displayName}'")
        }
    }

    fun deleteSingleFolderPermanently(folder: FolderEntity) {
        viewModelScope.launch {
            repository.deleteFoldersPermanently(listOf(folder))
            showMessage("Permanently deleted '${folder.name}'")
        }
    }

    fun keepOneInDuplicateGroup(group: DuplicateGroup) {
        val extras = group.files.drop(1).map { it.entity }
        if (extras.isEmpty()) return
        viewModelScope.launch {
            if (uiState.value.settings.useRecycleBin) {
                repository.trashFiles(extras)
                showMessage("Moved ${extras.size} duplicate copy(s) to Recycle bin")
            } else {
                extras.forEach { repository.deleteFilePermanently(it) }
                showMessage("Removed ${extras.size} duplicate copy(s)")
            }
        }
    }

    fun removeAllExtraDuplicates() {
        val extras = uiState.value.duplicateGroups.flatMap { it.files.drop(1) }.map { it.entity }
        if (extras.isEmpty()) {
            showMessage("No duplicate files found")
            return
        }
        viewModelScope.launch {
            val saved = extras.sumOf { it.sizeBytes }
            if (uiState.value.settings.useRecycleBin) {
                repository.trashFiles(extras)
                showMessage("Moved ${extras.size} copies (${Formatters.formatBytes(saved)}) to Recycle bin")
            } else {
                extras.forEach { repository.deleteFilePermanently(it) }
                showMessage("Freed ${Formatters.formatBytes(saved)} (${extras.size} copies removed)")
            }
        }
    }

    fun starSelected() {
        val state = uiState.value
        val folders = state.visibleFolders.filter { it.id in state.selectedFolderIds }
        val files = state.visibleFiles.filter { it.entity.id in state.selectedFileIds }.map { it.entity }
        clearSelection()
        viewModelScope.launch {
            folders.forEach { if (!it.isStarred) repository.toggleFolderStar(it) }
            files.forEach { if (!it.isStarred) repository.toggleFileStar(it) }
            showMessage("Added ${folders.size + files.size} item(s) to Favorites")
        }
    }

    fun moveSelectedToFolder(targetFolderId: String?) {
        val state = uiState.value
        val folders = state.visibleFolders.filter { it.id in state.selectedFolderIds }
        val files = state.visibleFiles.filter { it.entity.id in state.selectedFileIds }.map { it.entity }
        clearSelection()
        viewModelScope.launch {
            folders.forEach { repository.moveFolder(it, targetFolderId) }
            if (files.isNotEmpty()) repository.moveFiles(files, targetFolderId)
            showMessage("Moved ${folders.size + files.size} item(s)")
        }
    }

    fun moveSingleFileToFolder(file: DisplayFile, targetFolderId: String?) {
        viewModelScope.launch {
            repository.moveFiles(listOf(file.entity), targetFolderId)
            showMessage("Moved '${file.displayName}'")
        }
    }

    // Uploads & Downloads (with SHA-256 duplicate detection)
    fun uploadFiles(uris: List<Uri>, toVault: Boolean = false) {
        if (uris.isEmpty()) return
        if (toVault && _vaultKey.value == null) {
            showMessage("Unlock Locked Folder first")
            return
        }
        viewModelScope.launch {
            val duplicates = repository.findDuplicateUris(uris)
            if (duplicates.isNotEmpty()) {
                _duplicatePrompt.value = DuplicatePromptState(
                    allUris = uris,
                    toVault = toVault,
                    duplicates = duplicates
                )
            } else {
                proceedUploadUris(uris, toVault)
            }
        }
    }

    fun skipDuplicatesAndUpload() {
        val prompt = _duplicatePrompt.value ?: return
        _duplicatePrompt.value = null
        val dupUris = prompt.duplicates.map { it.uri }.toSet()
        val uniqueUris = prompt.allUris.filter { it !in dupUris }
        if (uniqueUris.isEmpty()) {
            showMessage("Skipped ${prompt.duplicates.size} duplicate file(s)")
            return
        }
        proceedUploadUris(uniqueUris, prompt.toVault)
    }

    fun uploadAllIncludingDuplicates() {
        val prompt = _duplicatePrompt.value ?: return
        _duplicatePrompt.value = null
        proceedUploadUris(prompt.allUris, prompt.toVault)
    }

    fun dismissDuplicatePrompt() {
        _duplicatePrompt.value = null
    }

    private fun proceedUploadUris(uris: List<Uri>, toVault: Boolean) {
        viewModelScope.launch {
            if (toVault) touchVaultSession()
            repository.uploadUris(
                uris = uris,
                targetFolderId = if (toVault) null else _navState.value.currentFolderId,
                isVault = toVault,
                vaultKey = if (toVault) _vaultKey.value else null
            )
            refreshFreeSpaceSummary()
        }
    }

    fun createTextDocument(name: String, content: String, toVault: Boolean = false) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createTextFile(
                fileName = name,
                content = content,
                targetFolderId = if (toVault) null else _navState.value.currentFolderId,
                isVault = toVault,
                vaultKey = if (toVault) _vaultKey.value else null
            )
            showMessage("Saved '$name'")
        }
    }

    fun openPreview(file: DisplayFile, siblings: List<DisplayFile> = emptyList()) {
        _previewState.value = PreviewUiState.Loading(file)
        if (file.entity.isVault) touchVaultSession()
        viewModelScope.launch {
            try {
                val localFile = repository.reassembleFileForPreview(
                    file = file.entity,
                    resolvedName = file.displayName,
                    vaultKey = _vaultKey.value
                )
                val chunks = repository.chunksFlow.first().filter { it.fileId == file.entity.id }
                _previewState.value = PreviewUiState.Ready(
                    file = file,
                    localFile = localFile,
                    chunks = chunks,
                    gallerySiblings = siblings
                )
            } catch (e: Exception) {
                _previewState.value = PreviewUiState.Error(
                    file = file,
                    message = e.localizedMessage ?: "Failed to load preview"
                )
            }
        }
    }

    suspend fun resolveLocalPreviewFile(file: DisplayFile): File? {
        return runCatching {
            repository.reassembleFileForPreview(
                file = file.entity,
                resolvedName = file.displayName,
                vaultKey = _vaultKey.value
            )
        }.getOrNull()
    }

    fun closePreview() {
        _previewState.value = PreviewUiState.Hidden
    }

    fun openMemory(memory: MemoryHighlight) {
        _activeMemory.value = memory
    }

    fun closeMemory() {
        _activeMemory.value = null
    }

    fun setShowCollageDialog(show: Boolean) {
        _showCollageDialog.value = show
    }

    fun setShowActivitySheet(show: Boolean) {
        _showActivitySheet.value = show
    }

    fun exportFileToUri(file: DisplayFile, destUri: Uri) {
        viewModelScope.launch {
            try {
                repository.exportReassembledFileToUri(file.entity, file.displayName, destUri, _vaultKey.value)
                showMessage("Exported '${file.displayName}'")
            } catch (e: Exception) {
                showMessage("Export failed: ${e.localizedMessage}")
            }
        }
    }

    // Locked Folder / Vault Actions
    fun setupVaultPassphrase(passphrase: String) {
        if (passphrase.length < 4) {
            _vaultError.value = "Use at least 4 characters or digits"
            return
        }
        viewModelScope.launch {
            val key = repository.setupVaultPassphrase(passphrase)
            sealVaultKeyForBiometric(key)
            _vaultKey.value = key
            _vaultError.value = null
            startAutoLockTimer()
            showMessage("Locked Folder activated with AES-256-GCM")
        }
    }

    fun unlockVault(passphrase: String) {
        viewModelScope.launch {
            val key = repository.unlockVault(passphrase)
            if (key != null) {
                sealVaultKeyForBiometric(key)
                _vaultKey.value = key
                _vaultError.value = null
                startAutoLockTimer()
            } else {
                _vaultError.value = "Incorrect PIN or passphrase"
            }
        }
    }

    fun unlockVaultWithBiometric(): Boolean {
        val key = unsealVaultKeyForBiometric() ?: return false
        _vaultKey.value = key
        _vaultError.value = null
        startAutoLockTimer()
        viewModelScope.launch {
            repository.log("Vault Biometric Unlock", "AES-256 key unwrapped via BiometricPrompt.", "INFO")
        }
        return true
    }

    fun hasBiometricVaultKey(): Boolean =
        appContext.getSharedPreferences("telefy_bio_sealed", Context.MODE_PRIVATE)
            .getString("sealed_key", null)
            .isNullOrBlank().not()

    private fun sealVaultKeyForBiometric(key: SecretKey) {
        val b64 = Base64.encodeToString(key.encoded, Base64.NO_WRAP)
        val sealed = KeystoreSecretStore.encrypt(b64)
        if (sealed.isNotEmpty()) {
            appContext.getSharedPreferences("telefy_bio_sealed", Context.MODE_PRIVATE)
                .edit()
                .putString("sealed_key", sealed)
                .apply()
        }
    }

    private fun unsealVaultKeyForBiometric(): SecretKey? {
        val sealed = appContext.getSharedPreferences("telefy_bio_sealed", Context.MODE_PRIVATE)
            .getString("sealed_key", null) ?: return null
        val b64 = KeystoreSecretStore.decrypt(sealed)
        if (b64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(b64, Base64.NO_WRAP)
            SecretKeySpec(bytes, "AES")
        }.getOrNull()
    }

    fun lockVaultNow() {
        autoLockJob?.cancel()
        _vaultKey.value = null
        _vaultCountdown.value = 0
        _vaultError.value = null
        val currentPreview = _previewState.value
        if (currentPreview is PreviewUiState.Ready && currentPreview.file.entity.isVault) {
            _previewState.value = PreviewUiState.Hidden
        }
    }

    fun touchVaultSession() {
        // Timer-free mode: Private Vault stays open while actively viewed and auto-locks immediately when closed.
        _vaultCountdown.value = 0
    }

    private fun startAutoLockTimer() {
        autoLockJob?.cancel()
        _vaultCountdown.value = 0
    }

    fun moveFileToVault(file: DisplayFile) {
        val key = _vaultKey.value
        if (key == null) {
            showMessage("Unlock Locked Folder tab first")
            return
        }
        viewModelScope.launch {
            try {
                repository.moveFileToVault(file.entity, key)
                closePreview()
                showMessage("Moved '${file.displayName}' to Locked Folder")
            } catch (e: Exception) {
                showMessage("Encryption failed: ${e.localizedMessage}")
            }
        }
    }

    fun removeFileFromVault(file: DisplayFile) {
        val key = _vaultKey.value ?: return
        viewModelScope.launch {
            try {
                repository.removeFileFromVault(file.entity, file.displayName, file.displayMime, key)
                showMessage("Restored '${file.displayName}' to Photos")
            } catch (e: Exception) {
                showMessage("Decryption failed: ${e.localizedMessage}")
            }
        }
    }

    fun deleteVaultFile(file: DisplayFile) {
        viewModelScope.launch {
            repository.deleteFilePermanently(file.entity)
            showMessage("Deleted '${file.displayName}' from Locked Folder")
        }
    }

    // Settings, Telegram & Backup
    fun toggleDarkTheme(enabled: Boolean) {
        viewModelScope.launch { repository.setDarkTheme(enabled) }
    }

    fun setThemeStyle(style: String) {
        viewModelScope.launch { repository.setThemeStyle(style) }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setDynamicColors(enabled: Boolean) {
        viewModelScope.launch { repository.setDynamicColors(enabled) }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setAnimationsEnabled(enabled) }
    }

    fun setShowFoldersFirst(enabled: Boolean) {
        viewModelScope.launch { repository.setShowFoldersFirst(enabled) }
    }

    fun setShowHiddenFiles(enabled: Boolean) {
        viewModelScope.launch { repository.setShowHiddenFiles(enabled) }
    }

    fun setShowFileExtensions(enabled: Boolean) {
        viewModelScope.launch { repository.setShowFileExtensions(enabled) }
    }

    fun setUseRecycleBin(enabled: Boolean) {
        viewModelScope.launch { repository.setUseRecycleBin(enabled) }
    }

    fun setConfirmBeforeDelete(enabled: Boolean) {
        viewModelScope.launch { repository.setConfirmBeforeDelete(enabled) }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAppLockEnabled(enabled)
            if (enabled) _isAppUnlocked.value = true
            showMessage(if (enabled) "App lock enabled" else "App lock turned off")
        }
    }

    fun refreshPreviewCacheBytes() {
        viewModelScope.launch {
            _previewCacheBytes.value = repository.computePreviewCacheBytes()
        }
    }

    fun clearDownloadCache() {
        viewModelScope.launch {
            val cleared = repository.clearPreviewCache()
            _previewCacheBytes.value = repository.computePreviewCacheBytes()
            showMessage(
                if (cleared > 0L) "Cleared ${Formatters.formatBytes(cleared)} from download cache"
                else "Download cache is already empty"
            )
        }
    }

    fun rebuildFileIndex() {
        viewModelScope.launch {
            refreshFreeSpaceSummary()
            refreshPreviewCacheBytes()
            val files = uiState.value.allDriveFiles.size
            val folders = uiState.value.allFolders.size
            repository.log("Index Rebuilt", "Verified $folders folder(s) and $files file(s) in Room index.", "SUCCESS")
            showMessage("Index rebuilt: $folders folders, $files files")
        }
    }

    fun setChunkSizeMb(mb: Int) {
        viewModelScope.launch {
            repository.setChunkSizeMb(mb)
            showMessage("Chunk threshold set to $mb MB")
        }
    }

    fun setViewMode(mode: String) {
        viewModelScope.launch { repository.setViewMode(mode) }
    }

    fun setGalleryColumns(columns: Int) {
        viewModelScope.launch { repository.setGalleryColumns(columns) }
    }

    fun setSort(sortBy: String, sortAsc: Boolean) {
        viewModelScope.launch { repository.setSort(sortBy, sortAsc) }
    }

    fun setVaultAutoLockSeconds(seconds: Int) {
        viewModelScope.launch {
            repository.setVaultAutoLockSeconds(seconds)
            if (_vaultKey.value != null) startAutoLockTimer()
        }
    }

    fun saveTelegramCredentials(token: String, chatId: String, customBaseUrl: String = "") {
        viewModelScope.launch {
            repository.setTelegramCredentials(token, chatId, customBaseUrl)
            val configured = token.isNotBlank() && chatId.isNotBlank()
            if (configured) {
                repository.setCloudBackendMode(UserSettings.MODE_BOT_API)
            }
            val updated = repository.settingsFlow.first()
            TelefyWorkScheduler.schedulePeriodicJobs(appContext, updated)
            showMessage(
                if (configured) "Telegram Bot connected (encrypted) — checking channel..."
                else "Switched to Local Room Storage"
            )
            if (configured) {
                syncFromTelegramChannel(silent = false)
            }
        }
    }

    fun testTelegramConnection(token: String, chatId: String, customBaseUrl: String = "") {
        viewModelScope.launch {
            _isTestingTelegram.value = true
            _telegramTestResult.value = null
            val res = repository.testTelegramConnection(token, chatId, customBaseUrl)
            _telegramTestResult.value = res
            _isTestingTelegram.value = false
        }
    }

    fun setWifiOnlyUpload(enabled: Boolean) {
        viewModelScope.launch {
            repository.setWifiOnlyUpload(enabled)
            val s = repository.settingsFlow.first()
            TelefyWorkScheduler.schedulePeriodicJobs(appContext, s)
            showMessage(if (enabled) "Uploads restricted to Wi-Fi only" else "Uploads allowed on mobile data")
        }
    }

    fun setChargingOnlyUpload(enabled: Boolean) {
        viewModelScope.launch {
            repository.setChargingOnlyUpload(enabled)
            val s = repository.settingsFlow.first()
            TelefyWorkScheduler.schedulePeriodicJobs(appContext, s)
            showMessage(if (enabled) "Background sync restricted to charging" else "Background sync allowed on battery")
        }
    }

    fun setMobileDataLimitMb(limitMb: Int) {
        viewModelScope.launch {
            repository.setMobileDataLimitMb(limitMb)
            showMessage(if (limitMb <= 0) "Daily mobile data limit removed" else "Daily mobile data limit: $limitMb MB")
        }
    }

    fun setEncryptAllFiles(enabled: Boolean) {
        viewModelScope.launch {
            repository.setEncryptAllFiles(enabled)
            showMessage(if (enabled) "Encrypt-all mode ON (AES-256-GCM)" else "Encrypt-all mode OFF")
        }
    }

    fun setAppLanguage(langCode: String) {
        viewModelScope.launch {
            repository.setAppLanguage(langCode)
        }
    }

    fun scheduleBackgroundSyncNow() {
        viewModelScope.launch {
            val s = repository.settingsFlow.first()
            TelefyWorkScheduler.enqueueImmediateSync(appContext, s)
            showMessage("Background upload & folder sync scheduled")
        }
    }

    fun setShowStorageSheet(visible: Boolean) {
        _showStorageSheet.value = visible
        if (visible) refreshFreeSpaceSummary()
    }

    fun refreshFreeSpaceSummary() {
        viewModelScope.launch {
            _freeSpaceSummary.value = repository.getFreeSpaceSummary()
        }
    }

    fun freeUpVerifiedSpace() {
        viewModelScope.launch {
            val res = repository.freeUpVerifiedLocalCopies()
            _freeSpaceSummary.value = repository.getFreeSpaceSummary()
            if (res.fileCount > 0) {
                showMessage("Freed ${Formatters.formatBytes(res.reclaimableBytes)} from ${res.fileCount} verified file(s)")
            } else {
                showMessage("No verified local copies to delete")
            }
        }
    }

    fun restoreFromPinnedIndex() {
        if (_isRestoringIndex.value) return
        viewModelScope.launch {
            _isRestoringIndex.value = true
            try {
                val res = repository.restoreFromPinnedTelegramIndex()
                res.onSuccess {
                    showMessage("Restored ${it.foldersImported} albums, ${it.filesImported} files & thumbnails!")
                }
                res.onFailure {
                    showMessage(it.localizedMessage ?: "Restore failed")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                showMessage(e.localizedMessage ?: "Restore failed safely")
            } finally {
                _isRestoringIndex.value = false
            }
        }
    }

    fun exportActivityLogsToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val text = repository.exportActivityLogsToText()
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(text.toByteArray(Charsets.UTF_8))
                }
                showMessage("Activity log exported")
            } catch (e: Exception) {
                showMessage("Log export failed: ${e.localizedMessage}")
            }
        }
    }

    fun setCompressPhotosOnUpload(enabled: Boolean) {
        viewModelScope.launch {
            repository.setCompressPhotosOnUpload(enabled)
            showMessage("Original quality backup enabled")
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoBackupEnabled(enabled)
            if (enabled) {
                if (uiState.value.settings.isTelegramConfigured) {
                    showMessage("Auto-backup ON — backing up pending photos now...")
                    backupAllPhotos(silent = false)
                } else {
                    showMessage("Auto-backup enabled (connect Telegram Bot to start uploads)")
                }
            } else {
                showMessage("Auto-backup paused")
            }
        }
    }

    fun addWatchedFolder(uriString: String) {
        viewModelScope.launch {
            repository.addWatchedFolderUri(uriString)
            showMessage("Folder access added — scanning for new photos...")
            scanWatchedFolders(silent = false)
        }
    }

    fun removeWatchedFolder(uriString: String) {
        viewModelScope.launch {
            repository.removeWatchedFolderUri(uriString)
            showMessage("Stopped watching folder")
        }
    }

    fun setAutoUploadWatchedFolders(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoUploadWatchedFolders(enabled)
            if (enabled) {
                showMessage("Auto-upload for watched folders enabled")
                scanWatchedFolders(silent = false)
            } else {
                showMessage("Watched folder auto-upload paused")
            }
        }
    }

    fun scanWatchedFolders(silent: Boolean = false) {
        if (_folderScanState.value.isRunning) return
        viewModelScope.launch {
            val settings = repository.settingsFlow.first()
            if (settings.watchedFolderUris.isEmpty()) {
                if (!silent) {
                    showMessage("Add a Camera or Pictures folder first to auto-upload new photos.")
                }
                return@launch
            }
            _folderScanState.value = BackupAllProgress(
                isRunning = true,
                text = "Scanning device folders...",
                fraction = 0f
            )
            val res = repository.scanAndAutoUploadWatchedFolders { done, total, currentName ->
                val frac = if (total > 0) done.toFloat() / total.toFloat() else 1f
                _folderScanState.value = BackupAllProgress(
                    isRunning = done < total,
                    text = if (currentName.isNotBlank()) {
                        "Auto-uploading ${done + 1}/$total • $currentName"
                    } else {
                        "Finishing scan..."
                    },
                    fraction = frac.coerceIn(0f, 1f)
                )
            }
            _folderScanState.value = BackupAllProgress()
            res.onSuccess { summary ->
                if (!silent || summary.newImportedCount > 0) {
                    val msg = buildString {
                        when {
                            summary.newImportedCount > 0 && summary.uploadedToTelegramCount > 0 ->
                                append("Imported ${summary.newImportedCount} new photo(s) & uploaded ${summary.uploadedToTelegramCount} to Telegram!")
                            summary.newImportedCount > 0 ->
                                append("Imported ${summary.newImportedCount} new photo(s) from watched folder(s).")
                            else ->
                                append("All folder photos are already up to date.")
                        }
                        if (summary.failedCount > 0) append(" (${summary.failedCount} failed)")
                    }
                    showMessage(msg)
                }
            }
            res.onFailure {
                if (!silent) {
                    showMessage(it.localizedMessage ?: "Folder scan failed")
                }
            }
        }
    }

    fun setAutoSyncTelegramOnOpen(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoSyncTelegramOnOpen(enabled)
            showMessage(
                if (enabled) "Auto-sync from Telegram channel enabled"
                else "Auto-sync on app open paused"
            )
        }
    }

    fun startTelegramAccountLogin() {
        viewModelScope.launch {
            val res = repository.startTelegramAccountLogin()
            res.onFailure { showMessage(it.localizedMessage ?: "Failed to start Telegram login") }
        }
    }

    fun startTelegramAccountLogin(apiIdText: String, apiHash: String) {
        val apiId = apiIdText.trim().toIntOrNull() ?: 0
        if (apiId <= 0 || apiHash.trim().length < 8) {
            showMessage("Telegram app keys are not configured. Set TELEGRAM_API_ID and TELEGRAM_API_HASH in AI Studio Secrets.")
            return
        }
        viewModelScope.launch {
            val res = repository.startTelegramAccountLogin(apiId, apiHash.trim())
            res.onFailure { showMessage(it.localizedMessage ?: "Failed to start Telegram login") }
        }
    }

    fun submitTelegramPhone(phone: String) {
        viewModelScope.launch {
            val res = repository.submitTelegramPhone(phone)
            res.onFailure { showMessage(it.localizedMessage ?: "Could not send code") }
        }
    }

    fun submitTelegramCode(code: String) {
        viewModelScope.launch {
            val res = repository.submitTelegramCode(code)
            res.onFailure { showMessage(it.localizedMessage ?: "Invalid verification code") }
        }
    }

    fun submitTelegramPassword(password: String) {
        viewModelScope.launch {
            val res = repository.submitTelegramPassword(password)
            res.onFailure { showMessage(it.localizedMessage ?: "Incorrect 2FA password") }
        }
    }

    fun resendTelegramCode() {
        viewModelScope.launch {
            val res = repository.resendTelegramCode()
            res.onSuccess { showMessage("Verification code resent") }
            res.onFailure { showMessage(it.localizedMessage ?: "Could not resend code") }
        }
    }

    fun logoutTelegramAccount() {
        viewModelScope.launch {
            repository.logoutTelegramAccount()
            showMessage("Signed out of Telegram account")
        }
    }

    fun setCloudBackendMode(mode: String) {
        viewModelScope.launch {
            repository.setCloudBackendMode(mode)
            val label = when (mode) {
                UserSettings.MODE_ACCOUNT_SAVED -> "Saved Messages"
                UserSettings.MODE_BOTH -> "Both (Bot API + Saved Messages)"
                else -> "Bot API + Channel"
            }
            showMessage("Upload target set to $label")
        }
    }

    fun syncFromSavedMessages(silent: Boolean = false) {
        if (_syncFromTelegramState.value.isRunning) return
        viewModelScope.launch {
            val settings = repository.settingsFlow.first()
            if (!settings.isAccountConfigured && !repository.accountClient.isReady) {
                if (!silent) {
                    showMessage("Log into your Telegram account first to sync Saved Messages.")
                    openSubScreen(SubScreen.CONNECT_TELEGRAM)
                }
                return@launch
            }
            _syncFromTelegramState.value = BackupAllProgress(
                isRunning = true,
                text = "Reading Saved Messages...",
                fraction = 0f
            )
            val res = repository.syncMediaFromSavedMessages { done, total, currentName ->
                val frac = if (total > 0) done.toFloat() / total.toFloat() else 1f
                _syncFromTelegramState.value = BackupAllProgress(
                    isRunning = done < total,
                    text = if (currentName.isNotBlank()) "Syncing ${done + 1}/$total • $currentName" else "Finishing sync...",
                    fraction = frac.coerceIn(0f, 1f)
                )
            }
            _syncFromTelegramState.value = BackupAllProgress()
            res.onSuccess { summary ->
                if (!silent || summary.importedCount > 0) {
                    val msg = when {
                        summary.importedCount > 0 -> "Synced ${summary.importedCount} file(s) from Saved Messages!"
                        summary.totalFoundCount == 0 -> "No files found in Saved Messages yet."
                        else -> "All Saved Messages files are already in your app."
                    }
                    showMessage(msg)
                }
            }
            res.onFailure {
                if (!silent) {
                    showMessage(it.localizedMessage ?: "Saved Messages sync failed")
                }
            }
        }
    }

    fun syncFromTelegramChannel(silent: Boolean = false) {
        if (_syncFromTelegramState.value.isRunning) return
        viewModelScope.launch {
            val settings = repository.settingsFlow.first()
            if (!settings.isBotApiConfigured) {
                if (!silent) {
                    showMessage("Connect Telegram Bot Token & Channel ID in Cloud tab first.")
                    openSubScreen(SubScreen.CONNECT_TELEGRAM)
                }
                return@launch
            }
            _syncFromTelegramState.value = BackupAllProgress(
                isRunning = true,
                text = "Checking Telegram channel...",
                fraction = 0f
            )
            val res = repository.syncMediaFromTelegramChannel { done, total, currentName ->
                val frac = if (total > 0) done.toFloat() / total.toFloat() else 1f
                _syncFromTelegramState.value = BackupAllProgress(
                    isRunning = done < total,
                    text = if (currentName.isNotBlank()) {
                        "Importing ${done + 1}/$total • $currentName"
                    } else {
                        "Finishing sync..."
                    },
                    fraction = frac.coerceIn(0f, 1f)
                )
            }
            _syncFromTelegramState.value = BackupAllProgress()
            res.onSuccess { summary ->
                if (!silent || summary.importedCount > 0) {
                    val msg = buildString {
                        when {
                            summary.importedCount > 0 -> append("Synced ${summary.importedCount} new photo(s)/file(s) from Telegram!")
                            summary.totalFoundCount == 0 -> append("No new photos found in recent Telegram updates.")
                            else -> append("All channel photos are already in your app.")
                        }
                        if (summary.skippedTooLargeCount > 0) {
                            append(" (${summary.skippedTooLargeCount} >20MB skipped)")
                        }
                        if (summary.failedCount > 0) {
                            append(" (${summary.failedCount} failed)")
                        }
                    }
                    showMessage(msg)
                }
            }
            res.onFailure {
                if (!silent) {
                    showMessage(it.localizedMessage ?: "Telegram channel sync failed")
                }
            }
        }
    }

    fun backupAllPhotos(silent: Boolean = false) {
        if (_backupAllState.value.isRunning) return
        if (!uiState.value.settings.isTelegramConfigured) {
            if (!silent) {
                showMessage("Connect Telegram Bot Token & Channel ID in Backup tab to back up all photos.")
                selectTab(MainTab.SETTINGS)
            }
            return
        }
        viewModelScope.launch {
            _backupAllState.value = BackupAllProgress(
                isRunning = true,
                text = "Preparing backup...",
                fraction = 0f
            )
            val res = repository.backupAllPendingPhotos { done, total, currentName ->
                val frac = if (total > 0) done.toFloat() / total.toFloat() else 1f
                _backupAllState.value = BackupAllProgress(
                    isRunning = done < total,
                    text = if (currentName.isNotBlank()) "Backing up ${done + 1}/$total • $currentName" else "Finishing...",
                    fraction = frac.coerceIn(0f, 1f)
                )
            }
            _backupAllState.value = BackupAllProgress()
            res.onSuccess { (ok, fail) ->
                if (!silent || ok > 0 || fail > 0) {
                    when {
                        ok == 0 && fail == 0 -> showMessage("All photos are already backed up!")
                        fail == 0 -> showMessage("Backed up all $ok photo(s) to Telegram!")
                        else -> showMessage("Backed up $ok, failed $fail photo(s). Check Activity log for details.")
                    }
                }
            }
            res.onFailure {
                if (!silent) {
                    showMessage(it.localizedMessage ?: "Backup failed")
                }
            }
        }
    }


    fun exportBackupIndexToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = repository.exportBackupIndexJson()
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                showMessage("Backup index JSON exported")
            } catch (e: Exception) {
                showMessage("Export failed: ${e.localizedMessage}")
            }
        }
    }

    fun sendBackupIndexToTelegram() {
        if (_isBackingUpIndex.value) return
        viewModelScope.launch {
            _isBackingUpIndex.value = true
            try {
                showMessage("Backing up & pinning index to Telegram...")
                val res = repository.sendBackupIndexToTelegram()
                res.onSuccess { showMessage(it) }
                res.onFailure { showMessage(it.localizedMessage ?: "Failed to backup & pin index") }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                showMessage(e.localizedMessage ?: "Backup & pin failed safely")
            } finally {
                _isBackingUpIndex.value = false
            }
        }
    }

    fun importBackupIndexFromUri(uri: Uri) {
        viewModelScope.launch {
            val res = repository.importBackupIndexFromUri(uri)
            res.onSuccess {
                showMessage("Restored ${it.foldersImported} albums & ${it.filesImported} files")
            }
            res.onFailure {
                showMessage("Import failed: ${it.localizedMessage}")
            }
        }
    }

    fun compressLibraryFilesToUri(destUri: Uri) {
        val candidates = uiState.value.allDriveFiles
            .filter { !it.entity.isTrashed && !it.entity.isEncrypted }
            .take(50)
        if (candidates.isEmpty()) {
            showMessage("No files available to compress.")
            return
        }
        viewModelScope.launch {
            showMessage("Creating ZIP archive...")
            try {
                val count = withContext(Dispatchers.IO) {
                    val resolved = candidates.mapNotNull { file ->
                        val local = runCatching {
                            repository.reassembleFileForPreview(
                                file = file.entity,
                                resolvedName = file.displayName,
                                vaultKey = null
                            )
                        }.getOrNull()
                        if (local != null && local.exists() && local.length() > 0L) {
                            file.displayName to local
                        } else null
                    }
                    if (resolved.isEmpty()) return@withContext 0
                    appContext.contentResolver.openOutputStream(destUri)?.use { out ->
                        ZipArchiveManager.compressFilesToZip(resolved, out)
                    } ?: 0
                }
                if (count > 0) {
                    showMessage("Compressed $count file(s) into ZIP!")
                } else {
                    showMessage("No local files could be archived.")
                }
            } catch (e: Exception) {
                showMessage("Compress failed: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun extractZipFromUri(srcUri: Uri) {
        viewModelScope.launch {
            showMessage("Extracting ZIP archive...")
            val tempDir = File(appContext.cacheDir, "zip_extract_${System.currentTimeMillis()}")
            try {
                val extractResult = withContext(Dispatchers.IO) {
                    val input = appContext.contentResolver.openInputStream(srcUri)
                        ?: throw IllegalStateException("Cannot open selected ZIP file.")
                    input.use { stream ->
                        ZipArchiveManager.extractZipToDirectory(stream, tempDir)
                    }
                }
                val uris = extractResult.extractedFiles.map { Uri.fromFile(it) }
                if (uris.isEmpty()) {
                    showMessage("No files found inside ZIP archive.")
                } else {
                    repository.uploadUris(
                        uris = uris,
                        targetFolderId = _navState.value.currentFolderId,
                        isVault = false,
                        vaultKey = null
                    )
                    refreshFreeSpaceSummary()
                    showMessage("Extracted & imported ${uris.size} file(s)!")
                }
            } catch (e: SecurityException) {
                showMessage("Blocked unsafe ZIP: ${e.localizedMessage}")
            } catch (e: Exception) {
                showMessage("Extract failed: ${e.localizedMessage ?: "Invalid archive"}")
            } finally {
                withContext(Dispatchers.IO) { tempDir.deleteRecursively() }
            }
        }
    }

    fun setShowTransferSheet(visible: Boolean) {
        _showTransferSheet.value = visible
    }

    fun cancelTransfer(taskId: String) {
        repository.cancelTransfer(taskId)
    }

    fun clearCompletedTransfers() {
        repository.clearCompletedTransfers()
    }

    fun clearActivityLogs() {
        viewModelScope.launch {
            repository.clearActivityLogs()
            showMessage("Activity log cleared")
        }
    }

    fun showMessage(msg: String) {
        _snackbar.value = msg
    }

    fun clearSnackbar() {
        _snackbar.value = null
    }

    private data class BaseDataBundle(
        val folders: List<FolderEntity>,
        val files: List<FileEntity>,
        val chunks: List<ChunkEntity>,
        val logs: List<ActivityLogEntity>,
        val settings: UserSettings
    )

    private data class ExtraPrefsState(
        val subScreen: SubScreen,
        val isAppUnlocked: Boolean,
        val previewCacheBytes: Long,
        val searchPresetChip: String?,
        val accountAuthState: TelegramAccountAuthState
    )

    private data class DerivedLibraryBundle(
        val breadcrumbs: List<FolderEntity>,
        val visibleFolders: List<FolderEntity>,
        val visibleFiles: List<DisplayFile>,
        val allFolders: List<FolderEntity>,
        val allDriveFiles: List<DisplayFile>,
        val allMediaFiles: List<DisplayFile>,
        val galleryTimeline: Map<String, List<DisplayFile>>,
        val memories: List<MemoryHighlight>,
        val favoritesCount: Int,
        val archivedCount: Int,
        val trashedCount: Int,
        val vaultCount: Int,
        val photosCount: Int,
        val videosCount: Int,
        val docsCount: Int,
        val appsCount: Int,
        val archivesCount: Int,
        val hiddenFiles: List<DisplayFile>,
        val hiddenFolders: List<FolderEntity>,
        val duplicateGroups: List<DuplicateGroup>,
        val duplicateReclaimableBytes: Long,
        val trashedFiles: List<DisplayFile>,
        val trashedFolders: List<FolderEntity>,
        val photosBytes: Long,
        val videosBytes: Long,
        val docsBytes: Long,
        val vaultBytes: Long,
        val folderCoverMap: Map<String, FileEntity>,
        val folderItemCountMap: Map<String, Int>,
        val vaultFiles: List<DisplayFile>,
        val activityLogs: List<ActivityLogEntity>,
        val settings: UserSettings,
        val totalDriveBytes: Long,
        val totalChunksCount: Int,
        val pendingBackupCount: Int,
        val backedUpCount: Int
    )

    private data class ExtraUiBundle(
        val showStorage: Boolean,
        val restoringIndex: Boolean,
        val backingUpIndex: Boolean,
        val freeSpace: TelefyRepository.FreeSpaceSummary,
        val duplicatePrompt: DuplicatePromptState?,
        val subScreen: SubScreen = SubScreen.NONE,
        val isAppUnlocked: Boolean = false,
        val previewCacheBytes: Long = 0L,
        val searchPresetChip: String? = null,
        val accountAuthState: TelegramAccountAuthState = TelegramAccountAuthState.Idle,
        val thumbnailsBytes: Long = 0L
    )

    private data class SessionBundle(
        val nav: NavSessionState,
        val vaultKey: SecretKey?,
        val countdown: Int,
        val vaultError: String?,
        val transfers: List<TransferTask>
    )

    private data class OverlayBundle(
        val preview: PreviewUiState,
        val snackbar: String?,
        val testingTg: Boolean,
        val tgResult: TelegramConnectionResult?,
        val showTransfers: Boolean,
        val showActivity: Boolean,
        val showCollage: Boolean,
        val activeMemory: MemoryHighlight?,
        val backupAll: BackupAllProgress,
        val syncTg: BackupAllProgress,
        val folderScan: BackupAllProgress,
        val extra: ExtraUiBundle
    )
}
